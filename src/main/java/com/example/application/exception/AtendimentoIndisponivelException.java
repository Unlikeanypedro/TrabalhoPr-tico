package com.example.application.exception;

public class AtendimentoIndisponivelException extends ConflitoException {
    public AtendimentoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
