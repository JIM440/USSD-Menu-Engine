package com.takem.ussd.controller;

import java.util.Map;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handle(Exception error, HttpServletRequest request) {
        int status=500; String code="INTERNAL_ERROR", message="Unable to process the request. Please retry.";
        if(error instanceof ConstraintViolationException || error instanceof HandlerMethodValidationException
                || error instanceof MissingServletRequestParameterException || error instanceof MethodArgumentTypeMismatchException
                || error instanceof IllegalArgumentException) {
            status=400;code="INVALID_REQUEST";message="Invalid or missing request fields.";
        } else if(error instanceof DataAccessException || error instanceof TransactionException) {
            status=503;code="SERVICE_UNAVAILABLE";message="Service temporarily unavailable. Retry the same session and input.";
        } else if(error instanceof ResponseStatusException response) {
            status=response.getStatusCode().value();code=status==404?"NOT_FOUND":"REQUEST_REJECTED";message=status==404?"Record not found.":"Request rejected.";
        } else if(error instanceof org.springframework.web.HttpMediaTypeNotSupportedException) {
            status=415;code="UNSUPPORTED_MEDIA_TYPE";message="Use application/x-www-form-urlencoded.";
        } else if(error instanceof org.springframework.web.HttpRequestMethodNotSupportedException) {
            status=405;code="METHOD_NOT_ALLOWED";message="HTTP method not supported.";
        } else if(error instanceof org.springframework.web.servlet.resource.NoResourceFoundException) {
            status=404;code="NOT_FOUND";message="Record not found.";
        }
        if(status>=500) LoggerFactory.getLogger(getClass()).error("Request failed: {}",code,error);
        if(request.getRequestURI().startsWith("/api/ussd"))
            return ResponseEntity.status(status).contentType(MediaType.TEXT_PLAIN).header("Cache-Control","no-store").body("END "+message);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).header("Cache-Control","no-store").body(Map.of("code",code,"message",message));
    }
}
