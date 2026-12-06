package com.urlshortener.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception representing a 404 Not Found error.
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND);
    }
}
