package com.koulwakel.restaurant.exception;

/** Paramètres incohérents (période inversée, limite hors bornes...) : traduite en HTTP 400. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
