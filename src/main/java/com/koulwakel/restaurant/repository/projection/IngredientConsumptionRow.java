package com.koulwakel.restaurant.repository.projection;

import com.koulwakel.restaurant.entity.enums.MeasurementUnit;

import java.math.BigDecimal;

/** Consommation nette d'un ingrédient par les commandes (sorties - réintégrations) et son coût. */
public record IngredientConsumptionRow(Long ingredientId, String name, MeasurementUnit unit,
                                       BigDecimal quantity, BigDecimal cost) {
}
