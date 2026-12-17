package com.koulwakel.restaurant.dto.stats;

import java.math.BigDecimal;

/** Plat classé par quantité vendue (le CA est hors frais de livraison). */
public record TopDishResponse(int rank, Long dishId, String name, String imageUrl, String categoryName,
                              long quantitySold, BigDecimal revenue) {
}
