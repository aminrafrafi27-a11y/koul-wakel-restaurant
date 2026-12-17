package com.koulwakel.restaurant.dto.user;

import com.koulwakel.restaurant.dto.validation.ValidPassword;

/** Réinitialisation du mot de passe d'un compte par l'administrateur. */
public record PasswordResetRequest(
        @ValidPassword
        String newPassword) {
}
