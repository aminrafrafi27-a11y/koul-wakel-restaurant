package com.koulwakel.restaurant.dto.user;

import com.koulwakel.restaurant.dto.validation.ValidPassword;
import com.koulwakel.restaurant.entity.enums.RoleName;
import jakarta.validation.constraints.*;

import java.util.Set;

/**
 * Création d'un compte par l'administrateur. Un compte CUSTOMER doit être rattaché à une fiche client
 * ({@code customerId}) et un compte DELIVERY_PERSON à une fiche livreur ({@code deliveryPersonId}).
 */
public record UserCreateRequest(
        @NotBlank(message = "L'identifiant est obligatoire")
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
                message = "Identifiant : 3 à 50 caractères (lettres sans accent, chiffres, point, tiret ou souligné)")
        String username,

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Adresse email invalide")
        @Size(max = 120)
        String email,

        @NotBlank(message = "Le nom complet est obligatoire")
        @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
        String fullName,

        @ValidPassword
        String password,

        @NotEmpty(message = "Au moins un rôle est obligatoire")
        Set<RoleName> roles,

        Boolean enabled,

        Long customerId,

        Long deliveryPersonId) {
}
