package com.example.application.dto;

import com.example.application.model.SituacaoCirurgia;

/** Corpo do PATCH /cirurgias/{id}/situacao. */
public record CirurgiaSituacaoRequest(SituacaoCirurgia situacao) {
    public void validar() {
        if (situacao == null) throw new IllegalArgumentException("Informe a situação da cirurgia.");
    }
}
