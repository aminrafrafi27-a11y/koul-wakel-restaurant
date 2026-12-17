package com.koulwakel.restaurant.dto.order;

import com.koulwakel.restaurant.dto.customer.CustomerRequest;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.entity.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Création ou modification d'une commande.
 * <ul>
 *   <li>client : {@code customerId} d'un client existant OU {@code customer} (retrouvé par email/téléphone ou créé) ;</li>
 *   <li>SUR_PLACE : {@code tableId} obligatoire ;</li>
 *   <li>LIVRAISON : {@code delivery} obligatoire ;</li>
 *   <li>paiement simulé : à la livraison (LIVRAISON) ou sur place (autres types) si non précisé.</li>
 * </ul>
 */
public record OrderRequest(
        @NotNull(message = "Le type de commande est obligatoire")
        OrderType type,

        Long customerId,

        @Valid
        CustomerRequest customer,

        @NotEmpty(message = "La commande doit contenir au moins un plat")
        @Size(max = 30, message = "30 lignes maximum par commande")
        List<@Valid OrderItemRequest> items,

        Long tableId,

        @Valid
        DeliveryInfoRequest delivery,

        PaymentMethod paymentMethod,

        @Size(max = 500, message = "Les remarques ne doivent pas dépasser 500 caractères")
        String notes) {
}
