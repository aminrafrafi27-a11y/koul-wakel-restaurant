package com.koulwakel.restaurant.dto.menu;

import com.koulwakel.restaurant.entity.DishIngredient;

import java.math.BigDecimal;

public record RecipeLineResponse(
        Long ingredientId,
        String ingredientName,
        BigDecimal quantity,
        String unit) {

    public static RecipeLineResponse from(DishIngredient line) {
        return new RecipeLineResponse(line.getIngredient().getId(), line.getIngredient().getName(),
                line.getQuantityRequired(), line.getIngredient().getUnit().getLabel());
    }
}
