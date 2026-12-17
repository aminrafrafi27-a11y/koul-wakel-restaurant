package com.koulwakel.restaurant.dto.common;

import org.springframework.data.domain.Page;

import java.util.List;

/** Page de résultats sérialisée de façon stable (indépendante de l'implémentation Spring Data). */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.isFirst(), page.isLast());
    }
}
