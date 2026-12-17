package com.koulwakel.restaurant.dto.menu;

import com.koulwakel.restaurant.entity.Category;

/** Catégorie avec le nombre de plats associés (calculé par une requête JPQL GROUP BY). */
public record CategoryResponse(
        Long id,
        String name,
        String description,
        String imageUrl,
        Integer displayOrder,
        Long dishCount) {

    public static CategoryResponse from(Category category, long dishCount) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription(),
                category.getImageUrl(), category.getDisplayOrder(), dishCount);
    }
}
