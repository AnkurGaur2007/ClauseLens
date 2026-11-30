package com.clauselens.dto;

/**
 * Pagination metadata. Pages are 1-based, matching the public contract; {@code totalPages} is
 * derived from {@code totalElements}.
 */
public record PageMetaDto(int page, int size, long totalElements, int totalPages) {

    public static PageMetaDto of(org.springframework.data.domain.Page<?> springPage) {
        return new PageMetaDto(
                springPage.getNumber() + 1,
                springPage.getSize(),
                springPage.getTotalElements(),
                springPage.getTotalPages());
    }
}
