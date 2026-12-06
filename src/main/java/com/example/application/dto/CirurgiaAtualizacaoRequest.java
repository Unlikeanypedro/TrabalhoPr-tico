package com.example.application.dto;

import java.time.LocalDateTime;

/** Corpo do PUT /cirurgias/{id}. O paciente não muda depois do agendamento. */
public record CirurgiaAtualizacaoRequest(Long profissionalId, Long salaId,
        LocalDateTime inicio, LocalDateTime fim, String areaCirurgica, String descricao) {
    public void validar() {
        if (profissionalId == null) throw new IllegalArgumentException("Informe o profissional.");
        if (salaId == null) throw new IllegalArgumentException("Informe a sala cirúrgica.");
        if (inicio == null || fim == null) throw new IllegalArgumentException("Informe o início e o fim da cirurgia.");
    }
}
