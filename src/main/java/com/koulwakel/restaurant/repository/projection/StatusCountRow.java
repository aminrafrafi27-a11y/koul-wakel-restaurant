package com.koulwakel.restaurant.repository.projection;

import com.koulwakel.restaurant.entity.enums.OrderStatus;

/** Nombre de commandes par statut. */
public record StatusCountRow(OrderStatus status, Long count) {
}
