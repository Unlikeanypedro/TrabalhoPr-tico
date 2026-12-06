package com.example.application.exception;

/** A sala cirúrgica já está reservada no período solicitado. */
public class SalaIndisponivelException extends ConflitoException {
    public SalaIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
