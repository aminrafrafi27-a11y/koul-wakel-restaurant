package com.koulwakel.restaurant.dto.menu;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Une ligne de recette : ingrédient et quantité nécessaire par portion. */
public record RecipeLineRequest(
        @NotNull(message = "L'ingrédient est obligatoire")
        Long ingredientId,

        @NotNull(message = "La quantité est obligatoire")
        @DecimalMin(value = "0.001", message = "La quantité doit être supérieure à 0")
        BigDecimal quantity) {
}
