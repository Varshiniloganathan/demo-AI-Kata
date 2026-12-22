package com.insurance.compliance.controller;

import com.insurance.compliance.dto.ApiErrorResponse;
import com.insurance.compliance.service.InvalidBatchFileException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.time.Instant;

/**
 * Translates malformed transport/file errors into structured HTTP 400 responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidBatchFileException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidBatchFile(InvalidBatchFileException ex) {
        return badRequest(ex.getMessage());
    }

    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<ApiErrorResponse> handleMissingMultipartFile(Exception ex) {
        return badRequest("Uploaded CSV file is missing or malformed.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableJson(HttpMessageNotReadableException ex) {
        return badRequest("Malformed JSON request body.");
    }

    private ResponseEntity<ApiErrorResponse> badRequest(String message) {
        ApiErrorResponse body = new ApiErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                message,
                Instant.now()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }
}
