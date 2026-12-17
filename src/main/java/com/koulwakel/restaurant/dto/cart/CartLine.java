package com.koulwakel.restaurant.dto.cart;

import java.math.BigDecimal;

/** Ligne du panier calculée à partir des données actuelles du plat. */
public record CartLine(
        Long dishId,
        String name,
        String imageUrl,
        String categoryName,
        int preparationTime,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal,
        boolean available) {
}
