package com.koulwakel.restaurant.dto.user;

import com.koulwakel.restaurant.entity.enums.RoleName;
import jakarta.validation.constraints.*;

import java.util.Set;

/** Modification d'un compte par l'administrateur (l'identifiant ne change pas, le mot de passe a sa propre route). */
public record UserUpdateRequest(
        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Adresse email invalide")
        @Size(max = 120)
        String email,

        @NotBlank(message = "Le nom complet est obligatoire")
        @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
        String fullName,

        @NotEmpty(message = "Au moins un rôle est obligatoire")
        Set<RoleName> roles,

        @NotNull(message = "L'état du compte (enabled) est obligatoire")
        Boolean enabled,

        Long customerId,

        Long deliveryPersonId) {
}
