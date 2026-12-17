package com.koulwakel.restaurant.exception;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Format uniforme des erreurs renvoyées par l'API REST.
 *
 * @param fieldErrors erreurs de validation par champ (null si non applicable)
 */
public record ApiError(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors) {
}
