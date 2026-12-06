package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.model.Cirurgiao;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.PrioridadeAtendimento;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.SituacaoQuarto;
import com.example.application.repository.CirurgiaRepositoryEmMemoria;
import com.example.application.repository.ConsultaRepositoryEmMemoria;
import com.example.application.repository.ProfissionalRepositoryEmMemoria;
import com.example.application.repository.QuartoRepositoryEmMemoria;
import com.example.application.repository.ReferenciasConsultaEmMemoria;
import com.example.application.repository.SalaCirurgicaRepositoryEmMemoria;
import com.example.application.service.AgendaCirurgicaPadrao;
import com.example.application.service.AgendaService;
import com.example.application.service.CirurgiaService;
import com.example.application.service.ConsultaService;
import com.example.application.service.IndicadorService;
import com.example.application.service.QuartoService;
import com.example.application.service.SalaCirurgicaService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IndicadorServiceTest {

    private static final LocalDate NOVEMBRO = LocalDate.of(2026, 11, 1);

    private ConsultaService consultas;
    private CirurgiaService cirurgias;
    private SalaCirurgicaService salas;
    private QuartoService quartos;
    private IndicadorService service;
    private long sala1;
    private long sala2;

    @BeforeEach
    void preparar() {
        var profissionais = new ProfissionalRepositoryEmMemoria();
        var referencias = new ReferenciasConsultaEmMemoria(profissionais);
        referencias.registrarPaciente(10);
        referencias.registrarPaciente(20);
        referencias.registrarMedico(new MedicoConsulta(1, null));
        referencias.registrarMedico(new MedicoConsulta(2, "Cardiologia"));

        profissionais.salvar(new Cirurgiao(30, "Dr. Sérgio", "CRM-30", "31999999999",
            "sergio@exemplo.com", "Cirurgia Geral", "Abdominal"));

        var repositorioConsultas = new ConsultaRepositoryEmMemoria();
        var repositorioCirurgias = new CirurgiaRepositoryEmMemoria();
        var repositorioSalas = new SalaCirurgicaRepositoryEmMemoria();
        var agenda = new AgendaService(repositorioConsultas,
            List.of(new AgendaCirurgicaPadrao(repositorioCirurgias)));
        consultas = new ConsultaService(repositorioConsultas, referencias, agenda);
        cirurgias = new CirurgiaService(repositorioCirurgias, repositorioSalas, profissionais, referencias, agenda);
        salas = new SalaCirurgicaService(repositorioSalas, repositorioCirurgias, agenda);
        sala1 = salas.criar("Sala 1").getId();
        sala2 = salas.criar("Sala 2").getId();
        quartos = new QuartoService(new QuartoRepositoryEmMemoria());
        service = new IndicadorService(consultas, cirurgias, quartos);
    }

    private static LocalDateTime dia(int dia) {
        return NOVEMBRO.withDayOfMonth(dia).atTime(10, 0);
    }

    private void concluir(long consultaId) {
        consultas.alterarSituacao(consultaId, SituacaoConsulta.EM_ATENDIMENTO);
        consultas.alterarSituacao(consultaId, SituacaoConsulta.CONCLUIDA);
    }

    private void cadastrarAtendimentos() {
        concluir(consultas.agendarRotina(dia(2), 10, 1, "Avaliação geral").getId());
        concluir(consultas.agendarEspecializada(dia(5), 20, 2, "Retorno", "Cardiologia").getId());
        consultas.registrarEmergencia(dia(10), 10, 1, "Dor", PrioridadeAtendimento.ALTA);
        var cancelada = consultas.agendarRotina(dia(12), 20, 1, "Avaliação");
        consultas.alterarSituacao(cancelada.getId(), SituacaoConsulta.CANCELADA);
        var realizada = cirurgias.agendar(10, 30, sala1, dia(15), dia(15).plusHours(2),
            "Abdominal", "Apendicectomia");
        cirurgias.alterarSituacao(realizada.getId(), SituacaoCirurgia.EM_ANDAMENTO);
        cirurgias.alterarSituacao(realizada.getId(), SituacaoCirurgia.CONCLUIDA);
        var cirurgiaCancelada = cirurgias.agendar(20, 30, sala2, dia(20), dia(20).plusHours(2),
            "Abdominal", "Hérnia");
        cirurgias.alterarSituacao(cirurgiaCancelada.getId(), SituacaoCirurgia.CANCELADA);
    }

    @Test
    void contaConsultasRealizadasNoPeriodo() {
        cadastrarAtendimentos();
        assertEquals(2, service.consultasRealizadas(null, null));
        assertEquals(1, service.consultasRealizadas(NOVEMBRO.withDayOfMonth(3), null));
        assertEquals(1, service.consultasRealizadas(NOVEMBRO.withDayOfMonth(2), NOVEMBRO.withDayOfMonth(2)));
        assertEquals(0, service.consultasRealizadas(NOVEMBRO.withDayOfMonth(6), NOVEMBRO.withDayOfMonth(30)));
    }

    @Test
    void contaAtendimentosPorModalidadeSemCanceladosEComTodasAsModalidades() {
        cadastrarAtendimentos();
        assertEquals(Map.of("Rotina", 1L, "Especializada", 1L, "Emergência", 1L, "Cirurgia", 1L),
            service.atendimentosPorModalidade(null, null));
        assertEquals(IndicadorService.MODALIDADES,
            List.copyOf(service.atendimentosPorModalidade(null, null).keySet()));
        assertEquals(Map.of("Rotina", 0L, "Especializada", 0L, "Emergência", 1L, "Cirurgia", 1L),
            service.atendimentosPorModalidade(NOVEMBRO.withDayOfMonth(6), NOVEMBRO.withDayOfMonth(30)));
    }

    @Test
    void contaAtendimentosPorProfissionalDoMaiorParaOMenor() {
        cadastrarAtendimentos();
        var porProfissional = service.atendimentosPorProfissional(null, null);
        assertEquals(Map.of(1L, 2L, 2L, 1L, 30L, 1L), porProfissional);
        assertEquals(List.of(1L, 2L, 30L), List.copyOf(porProfissional.keySet()));
        assertEquals(Map.of(1L, 1L, 30L, 1L),
            service.atendimentosPorProfissional(NOVEMBRO.withDayOfMonth(10), NOVEMBRO.withDayOfMonth(15)));
    }

    @Test
    void contaQuartosDisponiveisEOcupados() {
        assertEquals(Map.of(SituacaoQuarto.DISPONIVEL, 0L, SituacaoQuarto.OCUPADO, 0L),
            service.quartosPorSituacao());
        var individual = quartos.criar(101, 1, 1);
        var duplo = quartos.criar(102, 1, 2);
        quartos.criar(103, 1, 2);
        quartos.registrarEntrada(individual.getId(), 1);
        quartos.registrarEntrada(duplo.getId(), 2);
        assertEquals(Map.of(SituacaoQuarto.DISPONIVEL, 2L, SituacaoQuarto.OCUPADO, 1L),
            service.quartosPorSituacao());
        quartos.registrarAlta(individual.getId(), 1);
        assertEquals(Map.of(SituacaoQuarto.DISPONIVEL, 3L, SituacaoQuarto.OCUPADO, 0L),
            service.quartosPorSituacao());
    }

    @Test
    void semAtendimentosTodasAsModalidadesFicamZeradas() {
        assertEquals(0, service.consultasRealizadas(null, null));
        assertEquals(Map.of("Rotina", 0L, "Especializada", 0L, "Emergência", 0L, "Cirurgia", 0L),
            service.atendimentosPorModalidade(null, null));
        assertTrue(service.atendimentosPorProfissional(null, null).isEmpty());
    }

    @Test
    void periodoInvalidoERecusado() {
        LocalDate inicio = NOVEMBRO.withDayOfMonth(10);
        LocalDate fim = NOVEMBRO.withDayOfMonth(9);
        assertThrows(IllegalArgumentException.class, () -> service.consultasRealizadas(inicio, fim));
        assertThrows(IllegalArgumentException.class, () -> service.atendimentosPorModalidade(inicio, fim));
        assertThrows(IllegalArgumentException.class, () -> service.atendimentosPorProfissional(inicio, fim));
    }

    @Test
    void contarRecebeFiltroEAgrupamentoComoInterfacesFuncionais() {
        List<String> palavras = List.of("sala", "leito", "maca", "quarto", "uti");
        assertEquals(Map.of(4, 2L, 5, 1L, 6, 1L, 3, 1L), IndicadorService.contar(palavras, p -> true, String::length));
        assertEquals(Map.of('l', 1L, 'm', 1L), IndicadorService.contar(palavras,
            p -> p.length() > 3 && !p.startsWith("q") && !p.startsWith("s"), p -> p.charAt(0)));
    }
}
