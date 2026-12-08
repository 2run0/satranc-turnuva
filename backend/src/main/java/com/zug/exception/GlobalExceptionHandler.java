package com.zug.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnauthorized(
            UnauthorizedException ex,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.UNAUTHORIZED, ex.getMessage(), request, null);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request, null);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(
            BusinessRuleException ex,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), request, null);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleConflict(
            ConflictException ex,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage(), request, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Istek verileri dogrulama kurallarina uymuyor.",
                request,
                fieldErrors
        );
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(violation ->
                fieldErrors.put(violation.getPropertyPath().toString(), violation.getMessage())
        );
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Istek parametreleri dogrulama kurallarina uymuyor.",
                request,
                fieldErrors
        );
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiErrorResponse> handleBadRequest(
            Exception ex,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Gecersiz istek formati veya parametre tipi.",
                request,
                null
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(
            DataIntegrityViolationException ex,
            HttpServletRequest request
    ) {
        SQLException sqlEx = findSqlException(ex);
        if (sqlEx != null && sqlEx.getSQLState() != null) {
            String sqlState = sqlEx.getSQLState();
            if ("23505".equals(sqlState)) {
                return buildResponse(
                        HttpStatus.CONFLICT,
                        "Benzersizlik (unique) kisiti ihlali: bu kayit zaten mevcut.",
                        request,
                        null
                );
            }
            if ("23514".equals(sqlState) || "23502".equals(sqlState) || "23503".equals(sqlState)) {
                return buildResponse(
                        HttpStatus.BAD_REQUEST,
                        "Veritabani kisit ihlali: " + extractCleanSqlMessage(sqlEx),
                        request,
                        null
                );
            }
        }
        return buildResponse(
                HttpStatus.CONFLICT,
                "Veritabani butunluk hatasi olustu.",
                request,
                null
        );
    }

    @ExceptionHandler(JpaSystemException.class)
    public ResponseEntity<ApiErrorResponse> handleJpaSystem(
            JpaSystemException ex,
            HttpServletRequest request
    ) {
        SQLException sqlEx = findSqlException(ex);
        if (sqlEx != null && "P0001".equals(sqlEx.getSQLState())) {
            return buildResponse(
                    HttpStatus.BAD_REQUEST,
                    extractCleanSqlMessage(sqlEx),
                    request,
                    null
            );
        }
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Veritabani is kurali hatasi olustu.",
                request,
                null
        );
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
            HttpStatus status,
            String message,
            HttpServletRequest request,
            Map<String, String> fieldErrors
    ) {
        ApiErrorResponse body = ApiErrorResponse.of(
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(status).body(body);
    }

    private SQLException findSqlException(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SQLException sqlException) {
                return sqlException;
            }
            current = current.getCause();
        }
        return null;
    }

    private String extractCleanSqlMessage(SQLException sqlEx) {
        String msg = sqlEx.getMessage();
        if (msg == null || msg.isBlank()) {
            return "Veritabani kural ihlali.";
        }
        int newlineIndex = msg.indexOf('\n');
        return newlineIndex > 0 ? msg.substring(0, newlineIndex).trim() : msg.trim();
    }
}
