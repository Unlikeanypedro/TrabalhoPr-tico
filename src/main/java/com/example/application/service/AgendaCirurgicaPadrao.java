package com.example.application.service;

import com.example.application.repository.CirurgiaRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

/**
 * Implementação do contrato AgendaCirurgica usada pela agenda de consultas.
 * Lê as reservas do mesmo banco e da mesma transação das consultas.
 */
@Component
public class AgendaCirurgicaPadrao implements AgendaCirurgica {
    private final CirurgiaRepository cirurgias;

    public AgendaCirurgicaPadrao(CirurgiaRepository cirurgias) {
        this.cirurgias = cirurgias;
    }

    @Override
    public boolean possuiConflito(long pacienteId, long profissionalId, LocalDateTime horario) {
        return cirurgias.existeReservaNoHorario(pacienteId, profissionalId, horario);
    }
}
