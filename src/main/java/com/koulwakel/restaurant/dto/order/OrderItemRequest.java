package com.koulwakel.restaurant.dto.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderItemRequest(
        @NotNull(message = "Le plat est obligatoire")
        Long dishId,

        @NotNull(message = "La quantité est obligatoire")
        @Min(value = 1, message = "La quantité doit être d'au moins 1")
        @Max(value = 50, message = "50 portions maximum par ligne")
        Integer quantity) {
}
