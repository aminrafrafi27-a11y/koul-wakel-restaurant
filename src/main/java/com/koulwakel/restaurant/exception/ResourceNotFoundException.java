package com.koulwakel.restaurant.exception;

/** Ressource introuvable : traduite en HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String resource, Object id) {
        super(resource + " introuvable (id = " + id + ")");
    }
}
