package com.lavven777.officesupplies.global.handler;

import com.lavven777.officesupplies.global.exception.BusinessException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.context.request.WebRequest;

@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    public record Error(String code, String message) {}

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Error> business(BusinessException exception) {
        var code = exception.getErrorCode();
        return ResponseEntity.status(code.getStatus()).body(new Error(code.name(), code.getMessage()));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<Error> conflict() {
        return ResponseEntity.status(409).body(new Error("CONCURRENT_UPDATE", "다른 사용자가 먼저 처리했습니다."));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Error> invalidParameter() {
        return ResponseEntity.badRequest().body(new Error("INVALID_REQUEST", "요청 파라미터 형식을 확인해 주세요."));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(java.util.stream.Collectors.joining(", "));
        return ResponseEntity.badRequest().body(new Error("INVALID_REQUEST", message));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return new ResponseEntity<>(new Error("HTTP_" + status.value(),
                status.is5xxServerError() ? "서버 오류가 발생했습니다." : "요청 형식과 경로를 확인해 주세요."), headers, status);
    }
}
