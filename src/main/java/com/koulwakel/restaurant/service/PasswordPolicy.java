package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.exception.InvalidRequestException;

import java.nio.charset.StandardCharsets;

/**
 * Vérification complémentaire de la contrainte {@code @ValidPassword} : BCrypt ne prend en compte que
 * 72 octets, et un caractère accentué en occupe deux en UTF-8. Au-delà, le mot de passe est refusé
 * plutôt que tronqué silencieusement.
 */
final class PasswordPolicy {

    static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    static void check(String rawPassword) {
        if (rawPassword == null || rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidRequestException("Mot de passe trop long : 72 octets maximum "
                    + "(les caractères accentués comptent double).");
        }
    }
}
