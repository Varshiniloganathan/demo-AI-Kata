package com.insurance.compliance.service;

/**
 * Thrown when an uploaded batch CSV file is missing, empty, unreadable, or lacks required headers.
 */
public class InvalidBatchFileException extends RuntimeException {

    public InvalidBatchFileException(String message) {
        super(message);
    }

    public InvalidBatchFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
