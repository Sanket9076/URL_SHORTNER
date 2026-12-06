package com.urlshortener.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception representing a 409 Conflict error.
 */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}
