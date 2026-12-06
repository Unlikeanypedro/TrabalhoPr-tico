package com.example.application.exception;

public class InternacaoSimultaneaException extends ConflitoException {
    public InternacaoSimultaneaException() {
        super("O paciente já possui uma internação ativa.");
    }
}
