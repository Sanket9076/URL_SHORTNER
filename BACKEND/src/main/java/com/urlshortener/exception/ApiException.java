package com.urlshortener.exception;

import org.springframework.http.HttpStatus;

/**
 * Base runtime exception carrying an HTTP status code for API error responses.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
