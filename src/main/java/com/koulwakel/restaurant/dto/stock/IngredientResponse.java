package com.koulwakel.restaurant.dto.stock;

import com.koulwakel.restaurant.entity.Ingredient;
import com.koulwakel.restaurant.entity.enums.MeasurementUnit;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record IngredientResponse(
        Long id,
        String name,
        BigDecimal quantityInStock,
        MeasurementUnit unit,
        String unitLabel,
        BigDecimal minimumThreshold,
        BigDecimal unitPrice,
        String supplier,
        boolean lowStock,
        BigDecimal stockValue) {

    public static IngredientResponse from(Ingredient i) {
        return new IngredientResponse(i.getId(), i.getName(), i.getQuantityInStock(), i.getUnit(), i.getUnit().getLabel(),
                i.getMinimumThreshold(), i.getUnitPrice(), i.getSupplier(), i.isLowStock(),
                i.getQuantityInStock().multiply(i.getUnitPrice()).setScale(3, RoundingMode.HALF_UP));
    }
}
