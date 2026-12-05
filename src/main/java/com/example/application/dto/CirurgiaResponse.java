package com.example.application.dto;

import com.example.application.model.Cirurgia;
import com.example.application.model.SituacaoCirurgia;
import java.time.LocalDateTime;

public record CirurgiaResponse(
    long id,
    long pacienteId,
    long profissionalId,
    String sala,
    LocalDateTime inicio,
    LocalDateTime fim,
    String procedimento,
    String observacoes,
    SituacaoCirurgia situacao
) {
    public static CirurgiaResponse de(Cirurgia cirurgia) {
        return new CirurgiaResponse(cirurgia.getId(), cirurgia.getPacienteId(),
            cirurgia.getProfissionalId(), cirurgia.getSala(), cirurgia.getInicio(),
            cirurgia.getFim(), cirurgia.getProcedimento(), cirurgia.getObservacoes(),
            cirurgia.getSituacao());
    }
}
