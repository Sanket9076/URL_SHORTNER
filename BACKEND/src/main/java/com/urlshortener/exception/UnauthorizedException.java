package com.urlshortener.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception representing a 401 Unauthorized error.
 */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(String message) {
        super(message, HttpStatus.UNAUTHORIZED);
    }
}
