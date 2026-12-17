package com.koulwakel.restaurant.dto.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Informations de livraison saisies par le client. */
public record DeliveryInfoRequest(
        @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
        String contactName,
        @NotBlank(message = "L'adresse de livraison est obligatoire")
        @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
        String address,

        @NotBlank(message = "Le téléphone de contact est obligatoire")
        @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide")
        String contactPhone,

        @Size(max = 500, message = "Les instructions ne doivent pas dépasser 500 caractères")
        String instructions) {
}
