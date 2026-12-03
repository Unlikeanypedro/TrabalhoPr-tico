package com.example.application.exception;

public class ProfissionalIncompativelException extends IllegalArgumentException {
    public ProfissionalIncompativelException(String mensagem) {
        super(mensagem);
    }
}
