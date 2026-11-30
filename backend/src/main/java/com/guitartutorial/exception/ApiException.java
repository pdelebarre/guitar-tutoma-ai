package com.guitartutorial.exception;

import org.springframework.http.HttpStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base class for errors that map to a specific HTTP status. The message is sent to
 * the client as the problem "detail", so it must not contain internal details.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, Object> properties = new LinkedHashMap<>();

    protected ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    protected ApiException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    /** Extra fields added to the problem response body. */
    public Map<String, Object> getProperties() {
        return properties;
    }

    protected ApiException with(String key, Object value) {
        properties.put(key, value);
        return this;
    }
}
