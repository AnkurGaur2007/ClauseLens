package com.clauselens.service;

import com.clauselens.analysis.LegalTermMatcher;
import com.clauselens.dto.PageMetaDto;
import com.clauselens.dto.TermDto;
import com.clauselens.dto.TermRequest;
import com.clauselens.entity.LegalTerm;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.repository.LegalTermRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class LegalTermService {

    public record TermPage(List<TermDto> items, PageMetaDto page) {
    }

    private final LegalTermRepository terms;

    public LegalTermService(LegalTermRepository terms) {
        this.terms = terms;
    }

    @Transactional(readOnly = true)
    public TermPage list(int page, int size, String search, String category) {
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.ASC, "term"));
        String searchParam = search == null || search.isBlank() ? null : search.strip();
        String categoryParam = category == null || category.isBlank() ? null : category.strip();
        Page<LegalTerm> result = terms.search(searchParam, categoryParam, pageable);
        return new TermPage(result.getContent().stream().map(LegalTermService::toDto).toList(),
                PageMetaDto.of(result));
    }

    @Transactional(readOnly = true)
    public TermDto get(UUID id) {
        return toDto(require(id));
    }

    /** Entries for the deterministic matcher; definitions are general meanings only. */
    @Transactional(readOnly = true)
    public List<LegalTermMatcher.Entry> matcherEntries() {
        return terms.findAll(Sort.by("term")).stream()
                .map(term -> new LegalTermMatcher.Entry(term.getTerm(),
                        term.getAliases() == null ? List.of() : List.copyOf(term.getAliases()),
                        term.getCategory()))
                .toList();
    }

    @Transactional
    public TermDto create(TermRequest request) {
        String term = request.term().strip();
        if (terms.findByTermIgnoreCase(term).isPresent()) {
            throw new ApiException(ErrorCode.TERM_ALREADY_EXISTS,
                    "A dictionary entry for that term already exists.");
        }
        LegalTerm saved = terms.save(new LegalTerm(term, request.plainMeaning().strip(),
                trimToNull(request.exampleUsage()), normalizeCategory(request.category()), cleanAliases(request.aliases())));
        return toDto(saved);
    }

    @Transactional
    public TermDto update(UUID id, TermRequest request) {
        LegalTerm existing = require(id);
        String term = request.term().strip();
        terms.findByTermIgnoreCase(term)
                .filter(found -> !found.getId().equals(id))
                .ifPresent(found -> {
                    throw new ApiException(ErrorCode.TERM_ALREADY_EXISTS,
                            "A dictionary entry for that term already exists.");
                });
        existing.update(term, request.plainMeaning().strip(), trimToNull(request.exampleUsage()),
                normalizeCategory(request.category()), cleanAliases(request.aliases()));
        return toDto(existing);
    }

    @Transactional
    public void delete(UUID id) {
        terms.delete(require(id));
    }

    private LegalTerm require(UUID id) {
        return terms.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Term not found."));
    }

    private static TermDto toDto(LegalTerm term) {
        return new TermDto(term.getId(), term.getTerm(), term.getPlainMeaning(), term.getExampleUsage(),
                term.getCategory(), term.getAliases() == null ? List.of() : List.copyOf(term.getAliases()));
    }

    private static String normalizeCategory(String category) {
        return category.strip().toUpperCase(Locale.ROOT).replace(' ', '_');
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static List<String> cleanAliases(List<String> aliases) {
        if (aliases == null) {
            return List.of();
        }
        return aliases.stream().filter(value -> value != null && !value.isBlank()).map(String::strip).distinct().toList();
    }
}
