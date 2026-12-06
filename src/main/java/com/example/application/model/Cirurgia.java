package com.example.application.model;

import com.example.application.exception.ConflitoException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Reserva cirúrgica. Ocupa o intervalo [inicio, fim) do paciente, do profissional e da sala
 * enquanto estiver agendada ou em andamento. O paciente não muda depois do agendamento.
 */
public class Cirurgia {
    private final long id;
    private final long pacienteId;
    private long profissionalId;
    private long salaId;
    private LocalDateTime inicio;
    private LocalDateTime fim;
    private String areaCirurgica;
    private String descricao;
    private SituacaoCirurgia situacao = SituacaoCirurgia.AGENDADA;

    public Cirurgia(long id, long pacienteId, long profissionalId, long salaId,
            LocalDateTime inicio, LocalDateTime fim, String areaCirurgica, String descricao) {
        if (id <= 0) throw new IllegalArgumentException("ID da cirurgia deve ser positivo.");
        validarIds(pacienteId, profissionalId, salaId);
        this.id = id;
        this.pacienteId = pacienteId;
        definirDados(profissionalId, salaId, inicio, fim, areaCirurgica, descricao);
    }

    public static Cirurgia restaurar(long id, long pacienteId, long profissionalId, long salaId,
            LocalDateTime inicio, LocalDateTime fim, String areaCirurgica, String descricao,
            SituacaoCirurgia situacao) {
        Cirurgia cirurgia = new Cirurgia(id, pacienteId, profissionalId, salaId, inicio, fim, areaCirurgica, descricao);
        cirurgia.situacao = situacao;
        return cirurgia;
    }

    public Cirurgia copia() {
        return restaurar(id, pacienteId, profissionalId, salaId, inicio, fim, areaCirurgica, descricao, situacao);
    }

    /** Reagenda ou corrige a cirurgia. Só é permitido enquanto ela está apenas agendada. */
    public void reagendar(long profissionalId, long salaId, LocalDateTime inicio, LocalDateTime fim,
            String areaCirurgica, String descricao) {
        if (situacao != SituacaoCirurgia.AGENDADA)
            throw new ConflitoException("Só é possível editar cirurgias agendadas.");
        validarIds(pacienteId, profissionalId, salaId);
        definirDados(profissionalId, salaId, inicio, fim, areaCirurgica, descricao);
    }

    public void alterarSituacao(SituacaoCirurgia destino) {
        if (destino == null) throw new IllegalArgumentException("Informe a situação da cirurgia.");
        if (!situacao.permiteTransicaoPara(destino))
            throw new ConflitoException("Não é permitido alterar a cirurgia de " + situacao.getDescricao()
                + " para " + destino.getDescricao() + ".");
        situacao = destino;
    }

    public boolean ocupaAgenda() {
        return situacao.ocupaAgenda();
    }

    /** Sobreposição de intervalos com fim exclusivo: terminar às 10h e começar às 10h não conflita. */
    public boolean sobrepoe(LocalDateTime outroInicio, LocalDateTime outroFim) {
        return inicio.isBefore(outroFim) && outroInicio.isBefore(fim);
    }

    private void definirDados(long profissionalId, long salaId, LocalDateTime inicio, LocalDateTime fim,
            String areaCirurgica, String descricao) {
        if (inicio == null || fim == null) throw new IllegalArgumentException("Informe o início e o fim da cirurgia.");
        LocalDateTime novoInicio = inicio.truncatedTo(ChronoUnit.MICROS);
        LocalDateTime novoFim = fim.truncatedTo(ChronoUnit.MICROS);
        if (!novoFim.isAfter(novoInicio))
            throw new IllegalArgumentException("O fim da cirurgia deve ser posterior ao início.");
        String area = Profissional.texto(areaCirurgica, "Área cirúrgica");
        String texto = Profissional.texto(descricao, "Descrição da cirurgia");
        this.profissionalId = profissionalId;
        this.salaId = salaId;
        this.inicio = novoInicio;
        this.fim = novoFim;
        this.areaCirurgica = area;
        this.descricao = texto;
    }

    private static void validarIds(long pacienteId, long profissionalId, long salaId) {
        if (pacienteId <= 0) throw new IllegalArgumentException("ID do paciente deve ser positivo.");
        if (profissionalId <= 0) throw new IllegalArgumentException("ID do profissional deve ser positivo.");
        if (salaId <= 0) throw new IllegalArgumentException("ID da sala deve ser positivo.");
    }

    public long getId() { return id; }
    public long getPacienteId() { return pacienteId; }
    public long getProfissionalId() { return profissionalId; }
    public long getSalaId() { return salaId; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getFim() { return fim; }
    public String getAreaCirurgica() { return areaCirurgica; }
    public String getDescricao() { return descricao; }
    public SituacaoCirurgia getSituacao() { return situacao; }
}
