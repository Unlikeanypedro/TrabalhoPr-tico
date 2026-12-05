package com.example.application.model;

import com.example.application.exception.ConflitoException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Cirurgia agendada para um paciente, realizada por um cirurgião em uma sala,
 * no intervalo [início, fim).
 *
 * Regras:
 * - paciente, profissional, sala e procedimento são obrigatórios;
 * - o fim precisa ser posterior ao início;
 * - só cirurgia AGENDADA pode ser editada, realizada ou cancelada.
 */
public class Cirurgia {
    private final long id;
    private long pacienteId;
    private long profissionalId;
    private String sala;
    private LocalDateTime inicio;
    private LocalDateTime fim;
    private String procedimento;
    private String observacoes;
    private SituacaoCirurgia situacao = SituacaoCirurgia.AGENDADA;

    public Cirurgia(long id, long pacienteId, long profissionalId, String sala,
            LocalDateTime inicio, LocalDateTime fim, String procedimento, String observacoes) {
        if (id <= 0) throw new IllegalArgumentException("ID da cirurgia deve ser positivo.");
        validarDados(pacienteId, profissionalId, sala, inicio, fim, procedimento);
        this.id = id;
        this.pacienteId = pacienteId;
        this.profissionalId = profissionalId;
        this.sala = sala.strip();
        this.inicio = inicio.truncatedTo(ChronoUnit.MICROS);
        this.fim = fim.truncatedTo(ChronoUnit.MICROS);
        this.procedimento = procedimento.strip();
        this.observacoes = normalizarObservacoes(observacoes);
    }

    private Cirurgia(Cirurgia origem) {
        this.id = origem.id;
        this.pacienteId = origem.pacienteId;
        this.profissionalId = origem.profissionalId;
        this.sala = origem.sala;
        this.inicio = origem.inicio;
        this.fim = origem.fim;
        this.procedimento = origem.procedimento;
        this.observacoes = origem.observacoes;
        this.situacao = origem.situacao;
    }

    public static Cirurgia restaurar(long id, long pacienteId, long profissionalId, String sala,
            LocalDateTime inicio, LocalDateTime fim, String procedimento, String observacoes,
            SituacaoCirurgia situacao) {
        Cirurgia cirurgia = new Cirurgia(id, pacienteId, profissionalId, sala, inicio, fim,
            procedimento, observacoes);
        cirurgia.situacao = situacao == null ? SituacaoCirurgia.AGENDADA : situacao;
        return cirurgia;
    }

    public Cirurgia copia() { return new Cirurgia(this); }

    public void atualizar(long pacienteId, long profissionalId, String sala,
            LocalDateTime inicio, LocalDateTime fim, String procedimento, String observacoes) {
        exigirAgendada("editar");
        validarDados(pacienteId, profissionalId, sala, inicio, fim, procedimento);
        this.pacienteId = pacienteId;
        this.profissionalId = profissionalId;
        this.sala = sala.strip();
        this.inicio = inicio.truncatedTo(ChronoUnit.MICROS);
        this.fim = fim.truncatedTo(ChronoUnit.MICROS);
        this.procedimento = procedimento.strip();
        this.observacoes = normalizarObservacoes(observacoes);
    }

    public void cancelar() {
        alterarSituacao(SituacaoCirurgia.CANCELADA);
    }

    public void realizar() {
        alterarSituacao(SituacaoCirurgia.REALIZADA);
    }

    private void alterarSituacao(SituacaoCirurgia destino) {
        if (!situacao.permiteTransicaoPara(destino)) {
            throw new ConflitoException("Não é possível alterar uma cirurgia " +
                situacao.getDescricao().toLowerCase() + ".");
        }
        this.situacao = destino;
    }

    private void exigirAgendada(String acao) {
        if (situacao != SituacaoCirurgia.AGENDADA) {
            throw new ConflitoException("Não é possível " + acao + " uma cirurgia "
                + situacao.getDescricao().toLowerCase() + ".");
        }
    }

    private static void validarDados(long pacienteId, long profissionalId, String sala,
            LocalDateTime inicio, LocalDateTime fim, String procedimento) {
        if (pacienteId <= 0) throw new IllegalArgumentException("ID do paciente deve ser positivo.");
        if (profissionalId <= 0) throw new IllegalArgumentException("ID do cirurgião deve ser positivo.");
        textoObrigatorio(sala, "Sala");
        textoObrigatorio(procedimento, "Procedimento");
        if (inicio == null) throw new IllegalArgumentException("Informe a data e o horário de início.");
        if (fim == null) throw new IllegalArgumentException("Informe a data e o horário de término.");
        if (!fim.isAfter(inicio)) {
            throw new IllegalArgumentException("O término da cirurgia deve ser posterior ao início.");
        }
    }

    private static String textoObrigatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " deve ser informado.");
        }
        return valor.strip();
    }

    private static String normalizarObservacoes(String observacoes) {
        return observacoes == null ? "" : observacoes.strip();
    }

    public long getId() { return id; }
    public long getPacienteId() { return pacienteId; }
    public long getProfissionalId() { return profissionalId; }
    public String getSala() { return sala; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getFim() { return fim; }
    public String getProcedimento() { return procedimento; }
    public String getObservacoes() { return observacoes; }
    public SituacaoCirurgia getSituacao() { return situacao; }
}
