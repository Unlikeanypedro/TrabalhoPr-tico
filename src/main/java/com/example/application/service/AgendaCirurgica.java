package com.example.application.service;

import java.time.LocalDateTime;

public interface AgendaCirurgica {
    /** Busca reservas ativas do paciente ou do profissional que contenham o horário, com fim exclusivo. */
    boolean possuiConflito(long pacienteId, long profissionalId, LocalDateTime horario);
}
