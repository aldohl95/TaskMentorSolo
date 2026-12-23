package com.taskmentor.taskmentor.exception;

/** Maps to HTTP 429, the caller has done this too often and can try again later. */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
