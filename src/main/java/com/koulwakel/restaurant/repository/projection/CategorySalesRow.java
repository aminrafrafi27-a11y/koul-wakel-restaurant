package com.koulwakel.restaurant.repository.projection;

import java.math.BigDecimal;

/** Ventes agrégées par catégorie. */
public record CategorySalesRow(Long categoryId, String name, Long quantitySold, BigDecimal revenue) {
}
