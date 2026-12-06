package com.example.application.dto;

import java.time.LocalDateTime;

/** Corpo do POST /cirurgias. */
public record CirurgiaRequest(Long pacienteId, Long profissionalId, Long salaId,
        LocalDateTime inicio, LocalDateTime fim, String areaCirurgica, String descricao) {
    public void validar() {
        if (pacienteId == null) throw new IllegalArgumentException("Informe o paciente.");
        if (profissionalId == null) throw new IllegalArgumentException("Informe o profissional.");
        if (salaId == null) throw new IllegalArgumentException("Informe a sala cirúrgica.");
        if (inicio == null || fim == null) throw new IllegalArgumentException("Informe o início e o fim da cirurgia.");
    }
}
