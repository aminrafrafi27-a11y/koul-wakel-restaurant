package com.koulwakel.restaurant.dto.order;

import com.koulwakel.restaurant.entity.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusRequest(
        @NotNull(message = "Le nouveau statut est obligatoire")
        OrderStatus status) {
}
