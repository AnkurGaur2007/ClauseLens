package com.clauselens.document;

import com.clauselens.entity.ClauseType;
import com.clauselens.nlp.SentenceSplitter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, rule-based segmentation of normalised agreement text.
 *
 * <p>Every non-whitespace character belongs to exactly one clause; whitespace between clauses is
 * the recorded gap. Offsets are UTF-16 into the supplied text, so the invariant
 * "concatenate clause texts with the gaps between offsets" reconstructs the document exactly.
 * Nothing is discarded: unclassifiable text becomes an {@link ClauseType#UNCLASSIFIED} clause.
 */
public class ClauseSegmenter {

    private static final Pattern ARTICLE = Pattern.compile(
            "^(ARTICLE|SECTION|PART)\\s+(\\d+|[IVXLC]+)\\b\\s*[-–—:.]?\\s*(.*)$");
    private static final Pattern PARENTHESISED = Pattern.compile("^\\(([A-Za-z]{1,4})\\)\\s+(.+)$");
    private static final Pattern DECIMAL = Pattern.compile("^(\\d+(?:\\.\\d+){0,3})\\.?\\s+(.+)$");
    private static final Pattern NUMBER_PAREN = Pattern.compile("^(\\d+)\\)\\s+(.+)$");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private static final Set<String> TITLE_SMALL_WORDS = Set.of(
            "of", "and", "the", "to", "for", "on", "in", "a", "an", "at", "by", "with");
    private static final int PAGE_EDGE_MARGIN = 40;

    public record SegmentedClause(
            int index,
            Integer parentIndex,
            String clauseNumber,
            String heading,
            String text,
            int startOffset,
            int endOffset,
            ClauseType clauseType,
            int depth,
            Integer pageNumber,
            List<String> flags) {
    }

    private final SentenceSplitter sentenceSplitter;
    private final int longClauseWords;

    public ClauseSegmenter(SentenceSplitter sentenceSplitter) {
        this(sentenceSplitter, 80);
    }

    public ClauseSegmenter(SentenceSplitter sentenceSplitter, int longClauseWords) {
        this.sentenceSplitter = sentenceSplitter;
        this.longClauseWords = longClauseWords;
    }

    public List<SegmentedClause> segment(String text, List<PageRange> pages) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<Line> lines = lines(text);
        boolean hasNumbering = lines.stream().anyMatch(line -> !line.trimmed.isEmpty() && parse(line.trimmed) != null);
        boolean almostPlain = lines.stream().filter(line -> !line.trimmed.isEmpty()).noneMatch(line -> isHeading(line.trimmed));

        List<Builder> builders = new ArrayList<>();
        if (hasNumbering) {
            segmentStructured(text, lines, pages, builders);
        } else {
            List<int[]> blocks = blocks(lines);
            boolean singleBlock = blocks.size() <= 1;
            for (int[] block : blocks) {
                if (singleBlock) {
                    addSentences(text, block[0], block[1], builders);
                } else {
                    add(text, block[0], block[1], ClauseType.PARAGRAPH, 0, null, null, null, null, builders);
                }
            }
        }
        if (builders.isEmpty()) {
            add(text, 0, text.length(), ClauseType.UNCLASSIFIED, 0, null, null, null, null, builders);
        }
        applyFlags(builders, pages);
        List<SegmentedClause> result = new ArrayList<>(builders.size());
        for (Builder builder : builders) {
            result.add(builder.build());
        }
        return result;
    }

    private void segmentStructured(String text, List<Line> lines, List<PageRange> pages, List<Builder> builders) {
        Deque<int[]> stack = new ArrayDeque<>(); // {depth, clauseIndex}
        int index = 0;
        while (index < lines.size()) {
            Line line = lines.get(index);
            if (line.trimmed.isEmpty()) {
                index++;
                continue;
            }
            Parsed parsed = parse(line.trimmed);
            if (parsed != null) {
                int depth = parsed.depth > 0
                        ? parsed.depth
                        : Math.max(1, stack.isEmpty() ? 0 : stack.peek()[0] + (parsed.parenthesised ? 1 : 0));
                if (!parsed.parenthesised) {
                    depth = parsed.depth;
                }
                while (!stack.isEmpty() && stack.peek()[0] >= depth) {
                    stack.pop();
                }
                Integer parent = stack.isEmpty() ? null : stack.peek()[1];
                ClauseType type = parsed.headingOnly ? ClauseType.HEADING : ClauseType.NUMBERED;
                int clauseIndex = add(text, line.start, line.end, type, depth, parent,
                        parsed.number, parsed.headingOnly ? line.trimmed : null, line.trimmed, builders);
                // Section/ARTICLE headings are real parents for the numbered clauses beneath them.
                stack.push(new int[]{depth, clauseIndex});
                index++;
                continue;
            }
            if (isHeading(line.trimmed)) {
                add(text, line.start, line.end, ClauseType.HEADING, 0, null, null, line.trimmed, line.trimmed, builders);
                index++;
                continue;
            }
            int endLine = index;
            while (endLine < lines.size()) {
                Line candidate = lines.get(endLine);
                if (candidate.trimmed.isEmpty()) {
                    break;
                }
                if (endLine > index && (parse(candidate.trimmed) != null || isHeading(candidate.trimmed))) {
                    break;
                }
                endLine++;
            }
            add(text, line.start, lines.get(endLine - 1).end, ClauseType.PARAGRAPH, 0, null,
                    null, null, null, builders);
            index = endLine;
        }
    }

    private int add(String text, int start, int end, ClauseType type, int depth, Integer parent,
                    String clauseNumber, String heading, String ignored, List<Builder> builders) {
        int safeEnd = Math.max(start, Math.min(end, text.length()));
        String value = text.substring(start, safeEnd);
        Builder builder = new Builder(builders.size(), parent, clauseNumber, heading, value,
                start, safeEnd, type, depth);
        builders.add(builder);
        return builder.index;
    }

    private void addSentences(String text, int blockStart, int blockEnd, List<Builder> builders) {
        String block = text.substring(blockStart, blockEnd);
        int cursor = 0;
        for (String sentence : sentenceSplitter.split(block)) {
            int found = block.indexOf(sentence, cursor);
            if (found < 0) {
                continue;
            }
            add(text, blockStart + found, blockStart + found + sentence.length(),
                    ClauseType.SENTENCE, 0, null, null, null, null, builders);
            cursor = found + sentence.length();
        }
        if (cursor < block.length() && !block.substring(cursor).isBlank()) {
            int start = cursor + leadingWhitespace(block.substring(cursor));
            add(text, blockStart + start, blockEnd, ClauseType.UNCLASSIFIED, 0, null, null, null, null, builders);
        }
    }

    private void applyFlags(List<Builder> builders, List<PageRange> pages) {
        Map<String, List<Builder>> byText = new LinkedHashMap<>();
        Map<String, Set<Integer>> pageEdgeTexts = new LinkedHashMap<>();
        for (Builder builder : builders) {
            builder.pageNumber = pageFor(builder.startOffset, pages);
            String normalized = normalize(builder.text);
            if (!normalized.isEmpty()) {
                byText.computeIfAbsent(normalized, key -> new ArrayList<>()).add(builder);
                if (builder.pageNumber != null && isPageEdge(builder, pages)) {
                    pageEdgeTexts.computeIfAbsent(normalized, key -> new HashSet<>()).add(builder.pageNumber);
                }
            }
        }
        for (List<Builder> group : byText.values()) {
            if (group.size() >= 3) {
                group.forEach(builder -> builder.flags.add("REPEATED_HEADER_FOOTER"));
            }
        }
        for (Map.Entry<String, Set<Integer>> entry : pageEdgeTexts.entrySet()) {
            if (entry.getValue().size() >= 2) {
                byText.get(entry.getKey()).forEach(builder -> builder.flags.add("REPEATED_HEADER_FOOTER"));
            }
        }
        for (Builder builder : builders) {
            if (builder.text.split("\\s+").length > longClauseWords) {
                builder.flags.add("LONG_CLAUSE");
            }
        }
    }

    private boolean isPageEdge(Builder builder, List<PageRange> pages) {
        for (PageRange page : pages) {
            if (page.pageNumber() == builder.pageNumber) {
                return builder.startOffset - page.startOffset() <= PAGE_EDGE_MARGIN
                        || page.endOffset() - builder.endOffset <= PAGE_EDGE_MARGIN;
            }
        }
        return false;
    }

    private Integer pageFor(int offset, List<PageRange> pages) {
        for (PageRange page : pages) {
            if (offset >= page.startOffset() && offset < page.endOffset()) {
                return page.pageNumber();
            }
        }
        return pages.isEmpty() ? null : pages.get(pages.size() - 1).pageNumber();
    }

    private List<Line> lines(String text) {
        List<Line> lines = new ArrayList<>();
        int offset = 0;
        for (String raw : text.split("\n", -1)) {
            int start = offset;
            int end = offset + raw.length();
            offset = end + 1;
            String trimmed = raw.strip();
            if (!trimmed.isEmpty()) {
                int leading = raw.indexOf(trimmed);
                start = start + Math.max(0, leading);
                end = start + trimmed.length();
            } else {
                start = end;
            }
            lines.add(new Line(start, end, trimmed));
        }
        return lines;
    }

    private List<int[]> blocks(List<Line> lines) {
        List<int[]> blocks = new ArrayList<>();
        int index = 0;
        while (index < lines.size()) {
            if (lines.get(index).trimmed.isEmpty()) {
                index++;
                continue;
            }
            int start = index;
            while (index < lines.size() && !lines.get(index).trimmed.isEmpty()) {
                index++;
            }
            blocks.add(new int[]{lines.get(start).start, lines.get(index - 1).end});
        }
        return blocks;
    }

    private Parsed parse(String line) {
        Matcher article = ARTICLE.matcher(line);
        if (article.matches()) {
            String rest = article.group(3).strip();
            String number = article.group(1) + " " + article.group(2);
            boolean headingOnly = rest.isEmpty() || isAllCaps(rest);
            return new Parsed(number, 1, false, headingOnly, rest);
        }
        Matcher parenthesised = PARENTHESISED.matcher(line);
        if (parenthesised.matches()) {
            return new Parsed("(" + parenthesised.group(1).toLowerCase(Locale.ROOT) + ")", 0, true, false, "");
        }
        Matcher decimal = DECIMAL.matcher(line);
        if (decimal.matches()) {
            String number = decimal.group(1);
            int depth = (int) number.chars().filter(ch -> ch == '.').count() + 1;
            return new Parsed(number, depth, false, false, "");
        }
        Matcher numberParen = NUMBER_PAREN.matcher(line);
        if (numberParen.matches()) {
            return new Parsed(numberParen.group(1) + ")", 0, true, false, "");
        }
        return null;
    }

    private boolean isHeading(String line) {
        String value = line.strip();
        if (value.length() > 120 || value.endsWith(".") || value.endsWith(";") || value.endsWith(":")) {
            return false;
        }
        if (isAllCaps(value)) {
            return true;
        }
        String[] words = WHITESPACE.split(value);
        if (words.length < 2 || words.length > 6) {
            return false;
        }
        boolean allowedChars = value.chars().allMatch(c -> Character.isLetter(c) || c == ' ' || c == '\'' || c == '-');
        if (!allowedChars) {
            return false;
        }
        for (String word : words) {
            String lower = word.toLowerCase(Locale.ROOT);
            if (TITLE_SMALL_WORDS.contains(lower)) {
                continue;
            }
            if (word.isEmpty() || !Character.isUpperCase(word.charAt(0))) {
                return false;
            }
        }
        return true;
    }

    private boolean isAllCaps(String value) {
        long letters = value.chars().filter(Character::isLetter).count();
        if (letters < 3) {
            return false;
        }
        long uppercase = value.chars().filter(Character::isLetter).filter(Character::isUpperCase).count();
        return uppercase == letters;
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    private static int leadingWhitespace(String value) {
        int index = 0;
        while (index < value.length() && Character.isWhitespace(value.charAt(index))) {
            index++;
        }
        return index;
    }

    private record Line(int start, int end, String trimmed) {
    }

    private record Parsed(String number, int depth, boolean parenthesised, boolean headingOnly, String heading) {
    }

    private static final class Builder {
        private final int index;
        private final Integer parentIndex;
        private final String clauseNumber;
        private final String heading;
        private final String text;
        private final int startOffset;
        private final int endOffset;
        private final ClauseType clauseType;
        private final int depth;
        private final List<String> flags = new ArrayList<>();
        private Integer pageNumber;

        private Builder(int index, Integer parentIndex, String clauseNumber, String heading, String text,
                        int startOffset, int endOffset, ClauseType clauseType, int depth) {
            this.index = index;
            this.parentIndex = parentIndex;
            this.clauseNumber = clauseNumber;
            this.heading = heading;
            this.text = text;
            this.startOffset = startOffset;
            this.endOffset = endOffset;
            this.clauseType = clauseType;
            this.depth = depth;
        }

        private SegmentedClause build() {
            return new SegmentedClause(index, parentIndex, clauseNumber, heading, text, startOffset,
                    endOffset, clauseType, depth, pageNumber, List.copyOf(flags));
        }
    }
}
