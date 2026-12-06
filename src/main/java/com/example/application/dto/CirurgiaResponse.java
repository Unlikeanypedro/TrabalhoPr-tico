package com.example.application.dto;

import com.example.application.model.Cirurgia;
import com.example.application.model.SituacaoCirurgia;
import java.time.LocalDateTime;

public record CirurgiaResponse(
    long id,
    long pacienteId,
    long profissionalId,
    long salaId,
    LocalDateTime inicio,
    LocalDateTime fim,
    String areaCirurgica,
    String descricao,
    SituacaoCirurgia situacao
) {
    public static CirurgiaResponse de(Cirurgia cirurgia) {
        return new CirurgiaResponse(cirurgia.getId(), cirurgia.getPacienteId(),
            cirurgia.getProfissionalId(), cirurgia.getSalaId(), cirurgia.getInicio(),
            cirurgia.getFim(), cirurgia.getAreaCirurgica(), cirurgia.getDescricao(),
            cirurgia.getSituacao());
    }
}
