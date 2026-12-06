package com.urlshortener.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception representing a 403 Forbidden error.
 */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(message, HttpStatus.FORBIDDEN);
    }
}
