package com.subba.videoagent.support;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Test-only stand-in for the error mapping a production deployment would
 * add (the app itself ships without a global @RestControllerAdvice, so
 * service exceptions would surface as HTTP 500 there). Registering this
 * advice in standalone MockMvc lets the controller tests assert the
 * intended contract: bad input -> 400, wrong state -> 409.
 */
@RestControllerAdvice
public class TestExceptionAdvice {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", String.valueOf(e.getMessage())));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> conflict(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", String.valueOf(e.getMessage())));
    }
}
