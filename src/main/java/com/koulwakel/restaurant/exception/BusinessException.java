package com.koulwakel.restaurant.exception;

/**
 * Règle métier non respectée (table déjà réservée, stock insuffisant, transition de statut interdite...).
 * Traduite en HTTP 409.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
