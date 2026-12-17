package com.koulwakel.restaurant.exception;

/** Violation d'unicité (nom de catégorie, numéro de table, email...) : traduite en HTTP 409. */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
