package com.koulwakel.restaurant.dto.delivery;

import jakarta.validation.constraints.NotNull;

public record AssignDeliveryRequest(
        @NotNull(message = "Le livreur est obligatoire")
        Long deliveryPersonId) {
}
