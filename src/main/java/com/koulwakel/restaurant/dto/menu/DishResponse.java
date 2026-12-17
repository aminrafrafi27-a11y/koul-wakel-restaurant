package com.koulwakel.restaurant.dto.menu;

import com.koulwakel.restaurant.entity.Dish;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DishResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        String imageUrl,
        boolean available,
        boolean featured,
        int preparationTime,
        Long categoryId,
        String categoryName,
        LocalDateTime createdAt) {

    public static DishResponse from(Dish dish) {
        return new DishResponse(dish.getId(), dish.getName(), dish.getDescription(), dish.getPrice(),
                dish.getImageUrl(), dish.isAvailable(), dish.isFeatured(), dish.getPreparationTime(),
                dish.getCategory().getId(), dish.getCategory().getName(), dish.getCreatedAt());
    }
}
