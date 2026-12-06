package com.urlshortener.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception representing a 400 Bad Request error.
 */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}
