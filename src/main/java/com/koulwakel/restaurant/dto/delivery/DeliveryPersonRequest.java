package com.koulwakel.restaurant.dto.delivery;

import com.koulwakel.restaurant.entity.enums.DeliveryPersonStatus;
import jakarta.validation.constraints.*;

public record DeliveryPersonRequest(
        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
        String lastName,

        @NotBlank(message = "Le téléphone est obligatoire")
        @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide")
        String phone,

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Adresse email invalide")
        @Size(max = 120)
        String email,

        @NotNull(message = "La disponibilité est obligatoire")
        Boolean available,

        /** Facultatif : ACTIF par défaut. */
        DeliveryPersonStatus status) {
}
