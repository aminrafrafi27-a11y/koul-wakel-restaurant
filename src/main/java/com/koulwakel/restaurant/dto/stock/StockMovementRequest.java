package com.koulwakel.restaurant.dto.stock;

import com.koulwakel.restaurant.entity.enums.MovementType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Entrée (réception fournisseur) ou sortie manuelle (perte, casse...) de stock. */
public record StockMovementRequest(
        @NotNull(message = "L'ingrédient est obligatoire")
        Long ingredientId,

        @NotNull(message = "Le type de mouvement est obligatoire (ENTREE ou SORTIE)")
        MovementType type,

        @NotNull(message = "La quantité est obligatoire")
        @DecimalMin(value = "0.001", message = "La quantité doit être supérieure à 0")
        @Digits(integer = 9, fraction = 3, message = "3 décimales maximum")
        BigDecimal quantity,

        @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères")
        String reason) {
}
