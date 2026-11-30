package com.guitartutorial.exception;

import org.springframework.http.HttpStatus;

/** The caller is signed in but may not act on this resource (e.g. someone else's comment). */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
