package com.koulwakel.restaurant.dto.menu;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record DishRequest(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
        String name,

        @Size(max = 1000, message = "La description ne doit pas dépasser 1000 caractères")
        String description,

        @NotNull(message = "Le prix est obligatoire")
        @DecimalMin(value = "0.01", message = "Le prix doit être supérieur à 0")
        @Digits(integer = 8, fraction = 2, message = "Le prix doit avoir au plus 2 décimales")
        BigDecimal price,

        @Size(max = 500, message = "L'URL de l'image ne doit pas dépasser 500 caractères")
        String imageUrl,

        @NotNull(message = "La disponibilité est obligatoire")
        Boolean available,

        Boolean featured,

        @NotNull(message = "Le temps de préparation est obligatoire")
        @Min(value = 1, message = "Le temps de préparation doit être d'au moins 1 minute")
        @Max(value = 240, message = "Le temps de préparation ne doit pas dépasser 240 minutes")
        Integer preparationTime,

        @NotNull(message = "La catégorie est obligatoire")
        Long categoryId) {
}
