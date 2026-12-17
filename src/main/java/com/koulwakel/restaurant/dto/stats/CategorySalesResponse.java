package com.koulwakel.restaurant.dto.stats;

import java.math.BigDecimal;

/** Popularité d'une catégorie : quantités, CA et part du CA total des plats. */
public record CategorySalesResponse(Long categoryId, String name, long quantitySold, BigDecimal revenue,
                                    double sharePercent) {
}
