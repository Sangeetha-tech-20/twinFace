package com.twinspace.exception;

import org.springframework.http.HttpStatus;

public class FaceServiceException extends RuntimeException {
    private final HttpStatus status;

    public FaceServiceException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public FaceServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
