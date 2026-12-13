package com.sk.taskforge.common.exception;

import com.sk.taskforge.common.error.ErrorResponse;
import com.sk.taskforge.organisation.exception.InvalidOrgNameException;
import com.sk.taskforge.user.exception.UserAlreadyExistsException;
import com.sk.taskforge.user.exception.UserNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.List;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ErrorResponse> handleInvalidDto(MethodArgumentNotValidException exception,
                                                              HttpServletRequest request){
            log.warn("Invalid data received: {}",exception.getMessage());
            List<String> errors = exception.getBindingResult()
                    .getFieldErrors()
                    .stream()
                    .map(fieldError -> fieldError.getField()+": "+fieldError.getDefaultMessage())
                    .toList();

            ErrorResponse errorResponse = ErrorResponse.of(
                    HttpStatus.BAD_REQUEST,
                    "Invalid input",
                    request.getRequestURI(),
                    errors
            );
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
        }

        @ExceptionHandler(EmptyDataException.class)
        public ResponseEntity<ErrorResponse> handleInvalidUsersDto(EmptyDataException exception,
                                                              HttpServletRequest request){
            log.warn("Empty data recieved: {}",exception.getMessage());
            ErrorResponse errorResponse = ErrorResponse.of(HttpStatus.BAD_REQUEST,exception.getMessage(),request.getRequestURI());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
        }

        @ExceptionHandler({UserNotFoundException.class, ResourceNotFoundException.class})
        public ResponseEntity<ErrorResponse> handleUserNotFoundException(HttpServletRequest request,
                                                                     RuntimeException ex){
            log.warn(ex.getMessage());
            ErrorResponse errorResponse = ErrorResponse.of(
                    HttpStatus.NOT_FOUND,
                    ex.getMessage(),
                    request.getRequestURI()
            );
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }

        @ExceptionHandler({UserAlreadyExistsException.class, DataIntegrityViolationException.class})
        public ResponseEntity<ErrorResponse> handleConflict(RuntimeException ex, HttpServletRequest request) {
            log.warn("Data conflict: {}", ex.getMessage());
            ErrorResponse errorResponse = ErrorResponse.of(
                    HttpStatus.CONFLICT,
                    conflictMessage(ex),
                    request.getRequestURI()
            );
            return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
        }

        @ExceptionHandler(InvalidOrgNameException.class)
        public ResponseEntity<ErrorResponse> handleInvalidOrgNameException(InvalidOrgNameException ex, HttpServletRequest request) {
            log.warn("Invalid organisation name: {}", ex.getMessage());
            ErrorResponse errorResponse = ErrorResponse.of(
                    HttpStatus.BAD_REQUEST,
                    ex.getMessage(),
                    request.getRequestURI()
            );
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
        }

        private String conflictMessage(RuntimeException ex) {
            if (ex instanceof UserAlreadyExistsException) {
                return ex.getMessage();
            }
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                        && violation.getConstraintName() != null) {
                    return switch (violation.getConstraintName()) {
                        case "uq_users_email" -> "Email is already in use";
                        case "fk_project_org" -> "Operation conflicts with the project–organisation relationship";
                        case "fk_task_project" -> "Operation conflicts with the task–project relationship";
                        default -> "Operation conflicts with existing data";
                    };
                }
            }
            return "Operation conflicts with existing data";
        }
}
