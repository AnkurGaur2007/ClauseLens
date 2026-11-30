package com.clauselens.document;

import java.text.Normalizer;

/**
 * Normalises extracted text without destroying paragraph structure.
 *
 * <p>Canonical NFC keeps characters comparable; line endings become {@code \n}; tabs and runs of
 * spaces collapse to one space; zero-width and soft-hyphen characters are removed; runs of three
 * or more newlines collapse to one blank line. Single newlines (paragraph separators emitted by the
 * extractors) are preserved. All offsets are computed against the output of this class.
 */
public final class TextNormalizer {

    private TextNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String text = Normalizer.normalize(raw, Normalizer.Form.NFC);
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        text = text.replace('\u00A0', ' ')
                .replace('\u2007', ' ')
                .replace('\u202F', ' ')
                .replace("\u00AD", "")
                .replace("\u200B", "")
                .replace("\u200C", "")
                .replace("\u200D", "")
                .replace("\uFEFF", "");
        text = text.replaceAll("[\\t\\u000B\\f]+", " ");
        text = text.replaceAll(" {2,}", " ");
        text = text.replaceAll(" *\\n *", "\n");
        text = text.replaceAll("\\n{3,}", "\n\n");
        return text.strip();
    }

    public static int wordCount(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }
}
