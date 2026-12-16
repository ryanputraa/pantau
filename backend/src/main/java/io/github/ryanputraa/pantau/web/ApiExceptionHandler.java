package io.github.ryanputraa.pantau.web;

import io.github.ryanputraa.pantau.monitor.CheckAlreadyRunningException;
import io.github.ryanputraa.pantau.monitor.InvalidMonitorException;
import io.github.ryanputraa.pantau.monitor.MonitorNotFoundException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MonitorNotFoundException.class)
    ResponseEntity<Map<String, Object>> notFound(MonitorNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(CheckAlreadyRunningException.class)
    ResponseEntity<Map<String, Object>> busy(CheckAlreadyRunningException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(InvalidMonitorException.class)
    ResponseEntity<Map<String, Object>> invalid(InvalidMonitorException e) {
        return ResponseEntity.badRequest().body(Map.of("error", "invalid monitor", "fields", e.fields()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException e) {
        Map<String, String> fields = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Map.of("error", "invalid monitor", "fields", fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(Map.of("error", "request body is not valid JSON for this endpoint"));
    }
}
