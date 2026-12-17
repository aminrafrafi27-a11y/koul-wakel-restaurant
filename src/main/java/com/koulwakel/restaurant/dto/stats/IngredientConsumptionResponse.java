package com.koulwakel.restaurant.dto.stats;

import java.math.BigDecimal;

/** Consommation d'un ingrédient par les commandes de la période et coût correspondant. */
public record IngredientConsumptionResponse(Long ingredientId, String name, String unit, BigDecimal quantity,
                                            BigDecimal cost) {
}
