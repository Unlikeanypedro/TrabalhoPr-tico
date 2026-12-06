package com.example.application.controller;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = IndicadorController.class)
public class IndicadorExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalido(IllegalArgumentException e) {
        return erro(e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> formato(MethodArgumentTypeMismatchException e) {
        return erro("Informe as datas no formato AAAA-MM-DD.");
    }

    private ResponseEntity<Map<String, String>> erro(String mensagem) {
        return ResponseEntity.status(400).body(Map.of("mensagem", mensagem));
    }
}
