package com.koulwakel.restaurant.dto.order;

import com.koulwakel.restaurant.entity.enums.OrderType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Commande passée par un client connecté : le client est celui du compte (jamais choisi dans la requête),
 * le mode de paiement (simulé) découle du type de commande.
 */
public record CustomerOrderRequest(
        @NotNull(message = "Le type de commande est obligatoire")
        OrderType type,

        @NotEmpty(message = "La commande doit contenir au moins un plat")
        @Size(max = 30, message = "30 lignes maximum par commande")
        List<@Valid OrderItemRequest> items,

        Long tableId,

        @Valid
        DeliveryInfoRequest delivery,

        @Size(max = 500, message = "Les remarques ne doivent pas dépasser 500 caractères")
        String notes) {
}
