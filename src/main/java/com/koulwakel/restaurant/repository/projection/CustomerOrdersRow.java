package com.koulwakel.restaurant.repository.projection;

import java.math.BigDecimal;

/** Nombre de commandes et montant dépensé par client. */
public record CustomerOrdersRow(Long customerId, String firstName, String lastName,
                                Long orderCount, BigDecimal totalSpent) {
}
