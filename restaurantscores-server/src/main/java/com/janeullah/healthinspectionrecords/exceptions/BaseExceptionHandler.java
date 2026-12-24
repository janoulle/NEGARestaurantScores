package com.janeullah.healthinspectionrecords.exceptions;

import com.janeullah.healthinspectionrecords.exceptions.notifications.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@ControllerAdvice
public class BaseExceptionHandler extends ResponseEntityExceptionHandler {
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Preserve framework status and protocol headers, not request/provider details.
        HttpStatus knownStatus = HttpStatus.resolve(status.value());
        ErrorResponse safeBody = new ErrorResponse(
                knownStatus == null ? "HTTP_ERROR" : knownStatus.name(),
                knownStatus == null ? "Request could not be completed" : knownStatus.getReasonPhrase());
        return new ResponseEntity<>(safeBody, headers, status);
    }

    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(Exception.class)
    @ResponseBody
    public ErrorResponse handleUnexpectedException(final Exception ex) {
        log.error("Unhandled exception type {}", ex.getClass().getSimpleName());
        return new ErrorResponse("INTERNAL_SERVER_ERROR", "Request could not be completed");
    }
}
