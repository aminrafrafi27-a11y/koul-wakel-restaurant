package com.koulwakel.restaurant.dto.stock;

import com.koulwakel.restaurant.entity.enums.MeasurementUnit;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Création / modification d'un ingrédient.
 * La quantité en stock n'est jamais modifiée directement : {@code initialQuantity} n'est utilisée qu'à la
 * création (elle génère un mouvement d'entrée « Stock initial ») ; ensuite, on passe par les mouvements de stock.
 */
public record IngredientRequest(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String name,

        @NotNull(message = "L'unité de mesure est obligatoire")
        MeasurementUnit unit,

        @NotNull(message = "Le seuil minimal est obligatoire")
        @DecimalMin(value = "0", message = "Le seuil minimal doit être positif")
        @Digits(integer = 9, fraction = 3, message = "3 décimales maximum")
        BigDecimal minimumThreshold,

        @NotNull(message = "Le prix unitaire est obligatoire")
        @DecimalMin(value = "0", message = "Le prix unitaire doit être positif")
        @Digits(integer = 7, fraction = 3, message = "3 décimales maximum")
        BigDecimal unitPrice,

        @Size(max = 120, message = "Le fournisseur ne doit pas dépasser 120 caractères")
        String supplier,

        @DecimalMin(value = "0", message = "La quantité initiale doit être positive")
        @Digits(integer = 9, fraction = 3, message = "3 décimales maximum")
        BigDecimal initialQuantity) {
}
