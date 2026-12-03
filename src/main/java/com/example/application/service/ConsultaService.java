package com.example.application.service;

import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.*;
import com.example.application.repository.ConsultaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;

@Service
public class ConsultaService {
    private static final Comparator<Consulta> ORDEM_CRONOLOGICA =
        Comparator.comparing(Consulta::getDataHora).thenComparingLong(Consulta::getId);
    private static final Comparator<Consulta> ORDEM_POR_PRIORIDADE = Comparator.comparing(
        (Consulta consulta) -> consulta instanceof AtendimentoEmergencia emergencia ? emergencia.getPrioridade() : null,
        Comparator.nullsLast(Comparator.reverseOrder())
    ).thenComparing(ORDEM_CRONOLOGICA);
    private static final Comparator<Consulta> POR_PROFISSIONAL = Comparator.comparingLong(consulta -> consulta.getMedico().id());
    private static final Comparator<Consulta> POR_TIPO = Comparator.comparing(consulta -> consulta.getTipo().getDescricao());
    private static final Map<String, Comparator<Consulta>> ORDENACOES = Map.of(
        "data-asc", ORDEM_CRONOLOGICA,
        "data-desc", Comparator.comparing(Consulta::getDataHora).reversed().thenComparingLong(Consulta::getId),
        "profissional-asc", POR_PROFISSIONAL.thenComparingLong(Consulta::getId),
        "profissional-desc", POR_PROFISSIONAL.reversed().thenComparingLong(Consulta::getId),
        "tipo-asc", POR_TIPO.thenComparingLong(Consulta::getId),
        "tipo-desc", POR_TIPO.reversed().thenComparingLong(Consulta::getId),
        "prioridade-desc", ORDEM_POR_PRIORIDADE
    );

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
        return listar(data, null, medicoId, tipo, situacao, "data-asc");
    }

    public List<Consulta> listar(
        LocalDate data,
        Long pacienteId,
        Long medicoId,
        TipoConsulta tipo,
        SituacaoConsulta situacao,
        String ordem
    ) {
        if (pacienteId != null) validarId(pacienteId, "paciente");
        if (medicoId != null) validarId(medicoId, "médico");
        Predicate<Consulta> filtro = consulta -> (data == null || consulta.getDataHora().toLocalDate().equals(data))
            && (pacienteId == null || consulta.getPacienteId() == pacienteId)
            && (medicoId == null || consulta.getMedico().id() == medicoId)
            && (tipo == null || consulta.getTipo() == tipo)
            && (situacao == null || consulta.getSituacao() == situacao);
        if (!aceitaOrdenacao(ordem)) throw new IllegalArgumentException("Informe uma ordenação válida para as consultas.");
        Comparator<Consulta> comparador = ORDENACOES.get(ordem);
        return consultar(filtro, comparador);
    }

    public static boolean aceitaOrdenacao(String ordem) {
        return ordem != null && ORDENACOES.containsKey(ordem);
    }

    private List<Consulta> consultar(Predicate<Consulta> filtro, Comparator<Consulta> ordem) {
        return repository.listar().stream().filter(filtro).sorted(ordem).toList();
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
