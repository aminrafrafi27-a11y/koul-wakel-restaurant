package com.koulwakel.restaurant.repository.projection;

import com.koulwakel.restaurant.entity.enums.OrderType;

import java.math.BigDecimal;

/** Ventes par type de commande (sur place, à emporter, livraison). */
public record TypeSalesRow(OrderType type, Long orderCount, BigDecimal revenue) {
}
