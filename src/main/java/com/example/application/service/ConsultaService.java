package com.example.application.service;

import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.*;
import com.example.application.repository.ConsultaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ConsultaService {

    private final ConsultaRepository repository;
    private final ReferenciasConsulta referencias;
    private final AgendaService agenda;

    public ConsultaService(
        ConsultaRepository repository,
        ReferenciasConsulta referencias,
        AgendaService agenda
    ) {
        this.repository = repository;
        this.referencias = referencias;
        this.agenda = agenda;
    }

    public ConsultaRotina agendarRotina(
        LocalDateTime dataHora,
        long pacienteId,
        long medicoId,
        String motivo
    ) {
        MedicoConsulta medico = validarVinculos(pacienteId, medicoId);
        var consulta = new ConsultaRotina(
            repository.proximoId(),
            dataHora,
            pacienteId,
            medico,
            motivo
        );
        return agendar(consulta);
    }

    public ConsultaEspecializada agendarEspecializada(
        LocalDateTime dataHora,
        long pacienteId,
        long medicoId,
        String motivo,
        String especialidade
    ) {
        MedicoConsulta medico = validarVinculos(pacienteId, medicoId);
        var consulta = new ConsultaEspecializada(
            repository.proximoId(),
            dataHora,
            pacienteId,
            medico,
            motivo,
            especialidade
        );
        return agendar(consulta);
    }

    public AtendimentoEmergencia registrarEmergencia(
        LocalDateTime dataHora,
        long pacienteId,
        long medicoId,
        String motivo,
        PrioridadeAtendimento prioridade
    ) {
        MedicoConsulta medico = validarVinculos(pacienteId, medicoId);
        var consulta = new AtendimentoEmergencia(
            repository.proximoId(),
            dataHora,
            pacienteId,
            medico,
            motivo,
            prioridade
        );
        return agendar(consulta);
    }

    private <T extends Consulta> T agendar(T consulta) {
        return agenda.alterar(() -> {
            agenda.validarConsulta(consulta);
            repository.salvar(consulta);
            return consulta;
        });
    }

    public Consulta buscar(long id) {
        validarId(id, "consulta");
        return repository
            .buscarPorId(id)
            .orElseThrow(() ->
                new NaoEncontradoException("Consulta não encontrada.")
            );
    }

    public List<Consulta> listar(
        LocalDate data,
        Long medicoId,
        TipoConsulta tipo,
        SituacaoConsulta situacao
    ) {
        if (medicoId != null) validarId(medicoId, "médico");
        return repository
            .listar()
            .stream()
            .filter(
                c -> data == null || c.getDataHora().toLocalDate().equals(data)
            )
            .filter(c -> medicoId == null || c.getMedico().id() == medicoId)
            .filter(c -> tipo == null || c.getTipo() == tipo)
            .filter(c -> situacao == null || c.getSituacao() == situacao)
            .sorted(
                Comparator.comparing(Consulta::getDataHora).thenComparingLong(
                    Consulta::getId
                )
            )
            .toList();
    }

    public Consulta atualizar(
        long id,
        LocalDateTime dataHora,
        long pacienteId,
        long medicoId,
        String motivo
    ) {
        return agenda.alterar(() -> {
            Consulta consulta = buscar(id);
            MedicoConsulta medico = validarVinculos(pacienteId, medicoId);
            consulta.atualizarAgendamento(dataHora, pacienteId, medico, motivo);
            agenda.validarConsulta(consulta);
            repository.salvar(consulta);
            return consulta;
        });
    }

    public Consulta alterarSituacao(
        long id,
        SituacaoConsulta situacao
    ) {
        return agenda.alterar(() -> {
            Consulta consulta = buscar(id);
            if (situacao == SituacaoConsulta.EM_ATENDIMENTO) {
                MedicoConsulta medico = validarVinculos(
                    consulta.getPacienteId(),
                    consulta.getMedico().id()
                );
                consulta.atualizarAgendamento(
                    consulta.getDataHora(),
                    consulta.getPacienteId(),
                    medico,
                    consulta.getMotivo()
                );
            }
            consulta.alterarSituacao(situacao);
            repository.salvar(consulta);
            return consulta;
        });
    }

    public Consulta registrarObservacoes(
        long id,
        String observacoes
    ) {
        return agenda.alterar(() -> {
            Consulta consulta = buscar(id);
            consulta.registrarObservacoes(observacoes);
            repository.salvar(consulta);
            return consulta;
        });
    }

    public void excluir(long id) {
        agenda.alterar(() -> {
            Consulta consulta = buscar(id);
            if (
                consulta.getSituacao() == SituacaoConsulta.EM_ATENDIMENTO ||
                consulta.getSituacao() == SituacaoConsulta.CONCLUIDA
            ) throw new ConflitoException(
                "Não é possível excluir consultas em atendimento ou concluídas."
            );
            repository.excluir(id);
            return null;
        });
    }

    private MedicoConsulta validarVinculos(long pacienteId, long medicoId) {
        validarId(pacienteId, "paciente");
        validarId(medicoId, "médico");
        if (
            !referencias.pacienteExiste(pacienteId)
        ) throw new NaoEncontradoException("Paciente não encontrado.");
        return referencias
            .buscarMedico(medicoId)
            .orElseThrow(() ->
                new NaoEncontradoException("Médico não encontrado.")
            );
    }

    private static void validarId(long id, String entidade) {
        if (id <= 0) throw new IllegalArgumentException(
            "ID de " + entidade + " deve ser positivo."
        );
    }
}
