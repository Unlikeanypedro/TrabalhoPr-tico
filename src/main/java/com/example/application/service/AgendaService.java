package com.example.application.service;

import com.example.application.exception.AtendimentoIndisponivelException;
import com.example.application.model.Consulta;
import com.example.application.repository.ConsultaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

@Service
public class AgendaService {
    private final ConsultaRepository consultas;
    private final List<AgendaCirurgica> agendasCirurgicas;

    public AgendaService(ConsultaRepository consultas, List<AgendaCirurgica> agendasCirurgicas) {
        this.consultas = consultas;
        this.agendasCirurgicas = List.copyOf(agendasCirurgicas);
    }

    public <T> T alterar(Supplier<T> operacao) {
        return consultas.comAgendaBloqueada(operacao);
    }

    void validarConsulta(Consulta consulta) {
        long pacienteId = consulta.getPacienteId();
        long profissionalId = consulta.getMedico().id();
        var horario = consulta.getDataHora();
        boolean conflito = consultas.listarNoHorario(horario, null).stream()
            .filter(outra -> outra.getId() != consulta.getId())
            .anyMatch(outra -> ocupaAgenda(outra, pacienteId, profissionalId));
        if (conflito || agendasCirurgicas.stream().anyMatch(agenda -> agenda.possuiConflito(pacienteId, profissionalId, horario))) {
            throw new AtendimentoIndisponivelException("O paciente ou o profissional já possui atendimento nesse horário.");
        }
    }

    public <T> T reservarCirurgia(long pacienteId, long profissionalId, LocalDateTime inicio,
            LocalDateTime fim, Supplier<T> salvarReserva) {
        if (inicio == null || fim == null || !fim.isAfter(inicio)) {
            throw new IllegalArgumentException("Informe um intervalo válido para a cirurgia.");
        }
        return alterar(() -> {
            if (consultas.listarNoHorario(inicio, fim).stream()
                    .anyMatch(consulta -> ocupaAgenda(consulta, pacienteId, profissionalId))) {
                throw new AtendimentoIndisponivelException("O paciente ou o profissional já possui consulta no período da cirurgia.");
            }
            return salvarReserva.get();
        });
    }

    private static boolean ocupaAgenda(Consulta consulta, long pacienteId, long profissionalId) {
        return consulta.getSituacao().ocupaAgenda()
            && (consulta.getPacienteId() == pacienteId || consulta.getMedico().id() == profissionalId);
    }
}
