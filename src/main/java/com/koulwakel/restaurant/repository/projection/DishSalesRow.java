package com.koulwakel.restaurant.repository.projection;

import java.math.BigDecimal;

/** Quantité vendue et chiffre d'affaires d'un plat (jointures OrderItem - Order - Dish - Category). */
public record DishSalesRow(Long dishId, String name, String imageUrl, String categoryName,
                           Long quantitySold, BigDecimal revenue) {
}
