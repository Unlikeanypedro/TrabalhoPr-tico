package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.dto.ProfissionalRequest;
import com.example.application.exception.*;
import com.example.application.model.*;
import com.example.application.repository.*;
import com.example.application.service.*;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CirurgiaServiceTest {
    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 11, 20, 10, 0);
    private static final LocalDateTime FIM = INICIO.plusHours(2);

    private ProfissionalService profissionais;
    private ConsultaService consultas;
    private CirurgiaService cirurgias;
    private SalaCirurgicaService salas;
    private long cirurgiao;
    private long outroCirurgiao;
    private long eva;
    private long clinico;
    private long sala1;
    private long sala2;

    @BeforeEach void preparar() {
        var profissionaisRepository = new ProfissionalRepositoryEmMemoria();
        var referencias = new ReferenciasConsultaEmMemoria(profissionaisRepository);
        referencias.registrarPaciente(10);
        referencias.registrarPaciente(20);
        var consultasRepository = new ConsultaRepositoryEmMemoria();
        var cirurgiasRepository = new CirurgiaRepositoryEmMemoria();
        var salasRepository = new SalaCirurgicaRepositoryEmMemoria();
        var agenda = new AgendaService(consultasRepository, List.of(new AgendaCirurgicaPadrao(cirurgiasRepository)));
        consultas = new ConsultaService(consultasRepository, referencias, agenda);
        cirurgias = new CirurgiaService(cirurgiasRepository, salasRepository, profissionaisRepository, referencias, agenda);
        salas = new SalaCirurgicaService(salasRepository, cirurgiasRepository, agenda);
        profissionais = new ProfissionalService(profissionaisRepository, referencias, consultasRepository, cirurgiasRepository);
        cirurgiao = profissional("Carla", "CRM/MG 1", CategoriaProfissional.CIRURGIAO, "Ortopedia", "Cirurgia do joelho");
        outroCirurgiao = profissional("Davi", "CRM/MG 2", CategoriaProfissional.CIRURGIAO, "Cardiologia", "Cirurgia cardíaca");
        eva = profissional("Eva", "CRM/MG 4", CategoriaProfissional.CIRURGIAO, "Ortopedia", "Cirurgia do joelho");
        clinico = profissional("Ana", "CRM/MG 3", CategoriaProfissional.CLINICO_GERAL, null, null);
        sala1 = salas.criar("Sala 1").getId();
        sala2 = salas.criar("Sala 2").getId();
    }

    private long profissional(String nome, String registro, CategoriaProfissional categoria, String especialidade, String area) {
        return profissionais.criar(new ProfissionalRequest(nome, registro, "31999999999", "medico@hospital.com",
            categoria, especialidade, area)).getId();
    }

    private Cirurgia agendar(long paciente, long profissional, long sala, LocalDateTime inicio, LocalDateTime fim) {
        return cirurgias.agendar(paciente, profissional, sala, inicio, fim, "Cirurgia do joelho", "Artroscopia");
    }

    @Test void agendaCirurgiaComProfissionalHabilitadoESalaLivre() {
        var cirurgia = agendar(10, cirurgiao, sala1, INICIO, FIM);
        assertEquals(SituacaoCirurgia.AGENDADA, cirurgia.getSituacao());
        assertEquals(INICIO, cirurgias.buscar(cirurgia.getId()).getInicio());
        assertEquals(1, cirurgias.listar(null, 10L, null, null, null).size());
        assertEquals(1, cirurgias.listar(INICIO.toLocalDate(), null, cirurgiao, sala1, SituacaoCirurgia.AGENDADA).size());
        assertTrue(cirurgias.listar(INICIO.toLocalDate().plusDays(1), null, null, null, null).isEmpty());
    }

    @Test void validaHabilitacaoDoProfissional() {
        assertThrows(ProfissionalIncompativelException.class, () ->
            cirurgias.agendar(10, clinico, sala1, INICIO, FIM, "Cirurgia do joelho", "Artroscopia"));
        assertThrows(ProfissionalIncompativelException.class, () ->
            cirurgias.agendar(10, outroCirurgiao, sala1, INICIO, FIM, "Cirurgia do joelho", "Artroscopia"));
        assertDoesNotThrow(() -> cirurgias.agendar(10, cirurgiao, sala1, INICIO, FIM, "  CIRURGIA DO JOELHO ", "Por área"));
        assertDoesNotThrow(() -> cirurgias.agendar(20, outroCirurgiao, sala2, INICIO, FIM, "CIRURGIA CARDIACA", "Sem acento"));
        assertDoesNotThrow(() -> cirurgias.agendar(10, eva, sala2, FIM, FIM.plusHours(1), "ortopedia", "Por especialidade"));
        assertThrows(IllegalArgumentException.class, () -> cirurgias.agendar(10, cirurgiao, sala1, FIM, FIM.plusHours(1), " ", "Sem área"));
        assertEquals(3, cirurgias.listar(null, null, null, null, null).size());
    }

    @Test void exigeQueOsVinculosExistam() {
        assertThrows(NaoEncontradoException.class, () -> agendar(99, cirurgiao, sala1, INICIO, FIM));
        assertThrows(NaoEncontradoException.class, () -> agendar(10, 99, sala1, INICIO, FIM));
        assertThrows(NaoEncontradoException.class, () -> agendar(10, cirurgiao, 99, INICIO, FIM));
        assertThrows(IllegalArgumentException.class, () -> agendar(10, cirurgiao, sala1, FIM, INICIO));
        assertThrows(IllegalArgumentException.class, () -> agendar(10, cirurgiao, sala1, INICIO, INICIO));
        assertThrows(IllegalArgumentException.class, () -> agendar(0, cirurgiao, sala1, INICIO, FIM));
        assertThrows(NaoEncontradoException.class, () -> cirurgias.buscar(1));
        assertTrue(cirurgias.listar(null, null, null, null, null).isEmpty());
    }

    @Test void impedeChoquesDeSalaPacienteEProfissionalComFimExclusivo() {
        agendar(10, cirurgiao, sala1, INICIO, FIM);
        assertThrows(SalaIndisponivelException.class, () -> agendar(20, eva, sala1, INICIO.plusHours(1), FIM.plusHours(1)));
        assertThrows(AtendimentoIndisponivelException.class, () -> agendar(10, eva, sala2, INICIO.plusHours(1), FIM.plusHours(1)));
        assertThrows(AtendimentoIndisponivelException.class, () -> agendar(20, cirurgiao, sala2, INICIO.minusHours(1), INICIO.plusMinutes(1)));
        assertDoesNotThrow(() -> agendar(20, eva, sala1, FIM, FIM.plusHours(1)));
        assertDoesNotThrow(() -> agendar(10, cirurgiao, sala2, INICIO.minusHours(1), INICIO));
        assertEquals(3, cirurgias.listar(null, null, null, null, null).size());
    }

    @Test void consultasEcirurgiasNaoSeSobrepoemNosDoisSentidos() {
        agendar(10, cirurgiao, sala1, INICIO, FIM);
        assertThrows(AtendimentoIndisponivelException.class, () -> consultas.agendarRotina(INICIO, 10, clinico, "Mesmo paciente"));
        assertThrows(AtendimentoIndisponivelException.class, () -> consultas.agendarRotina(FIM.minusMinutes(1), 20, cirurgiao, "Mesmo profissional"));
        assertDoesNotThrow(() -> consultas.agendarRotina(FIM, 10, cirurgiao, "No fim da cirurgia"));
        assertDoesNotThrow(() -> consultas.agendarRotina(INICIO.minusMinutes(1), 10, cirurgiao, "Antes da cirurgia"));

        var consulta = consultas.agendarRotina(FIM.plusHours(3), 20, clinico, "Consulta marcada");
        assertThrows(AtendimentoIndisponivelException.class, () -> agendar(20, cirurgiao, sala2, FIM.plusHours(2), FIM.plusHours(4)));
        consultas.alterarSituacao(consulta.getId(), SituacaoConsulta.CANCELADA);
        assertDoesNotThrow(() -> agendar(20, cirurgiao, sala2, FIM.plusHours(2), FIM.plusHours(4)));
    }

    @Test void reagendaSemConflitarComASiMesmaEMantemDadosEmCasoDeFalha() {
        var primeira = agendar(10, cirurgiao, sala1, INICIO, FIM);
        var segunda = agendar(20, eva, sala2, FIM, FIM.plusHours(2));

        var movida = cirurgias.reagendar(primeira.getId(), cirurgiao, sala1, INICIO.plusMinutes(30), FIM.minusMinutes(30),
            "Cirurgia do joelho", "Descrição nova");
        assertEquals(INICIO.plusMinutes(30), movida.getInicio());
        assertEquals("Descrição nova", cirurgias.buscar(primeira.getId()).getDescricao());

        assertThrows(SalaIndisponivelException.class, () -> cirurgias.reagendar(primeira.getId(), cirurgiao, sala2,
            FIM.plusMinutes(30), FIM.plusHours(1), "Cirurgia do joelho", "Conflito de sala"));
        assertThrows(AtendimentoIndisponivelException.class, () -> cirurgias.reagendar(primeira.getId(), eva, sala1,
            FIM.plusHours(1), FIM.plusHours(3), "Cirurgia do joelho", "Conflito de profissional"));
        assertThrows(ProfissionalIncompativelException.class, () -> cirurgias.reagendar(primeira.getId(), outroCirurgiao, sala1,
            INICIO, FIM, "Cirurgia do joelho", "Sem habilitação"));
        assertEquals(INICIO.plusMinutes(30), cirurgias.buscar(primeira.getId()).getInicio());
        assertEquals(sala2, cirurgias.buscar(segunda.getId()).getSalaId());
    }

    @Test void reagendarEhBloqueadoPorConsultaNoNovoPeriodo() {
        var cirurgia = agendar(10, cirurgiao, sala1, INICIO, FIM);
        consultas.agendarRotina(FIM.plusHours(1), 10, clinico, "Consulta");
        assertThrows(AtendimentoIndisponivelException.class, () -> cirurgias.reagendar(cirurgia.getId(), cirurgiao, sala1,
            FIM, FIM.plusHours(2), "Cirurgia do joelho", "Choca com a consulta"));
        assertEquals(INICIO, cirurgias.buscar(cirurgia.getId()).getInicio());
    }

    @Test void situacoesLiberamAgendaEBloqueiamEdicao() {
        var cirurgia = agendar(10, cirurgiao, sala1, INICIO, FIM);
        cirurgias.alterarSituacao(cirurgia.getId(), SituacaoCirurgia.EM_ANDAMENTO);
        assertThrows(SalaIndisponivelException.class, () -> agendar(20, eva, sala1, INICIO, FIM));
        assertThrows(ConflitoException.class, () -> cirurgias.reagendar(cirurgia.getId(), cirurgiao, sala1,
            INICIO, FIM, "Cirurgia do joelho", "Em andamento"));
        assertThrows(ConflitoException.class, () -> cirurgias.alterarSituacao(cirurgia.getId(), SituacaoCirurgia.AGENDADA));
        cirurgias.alterarSituacao(cirurgia.getId(), SituacaoCirurgia.CONCLUIDA);
        assertDoesNotThrow(() -> agendar(10, cirurgiao, sala1, INICIO, FIM));
        assertThrows(ConflitoException.class, () -> cirurgias.alterarSituacao(cirurgia.getId(), SituacaoCirurgia.CANCELADA));
        assertThrows(IllegalArgumentException.class, () -> cirurgias.alterarSituacao(cirurgia.getId(), null));
    }

    @Test void cancelamentoLiberaConsultaNoHorario() {
        var cirurgia = agendar(10, cirurgiao, sala1, INICIO, FIM);
        assertThrows(AtendimentoIndisponivelException.class, () -> consultas.agendarRotina(INICIO, 10, clinico, "Bloqueada"));
        cirurgias.alterarSituacao(cirurgia.getId(), SituacaoCirurgia.CANCELADA);
        assertDoesNotThrow(() -> consultas.agendarRotina(INICIO, 10, clinico, "Liberada"));
    }

    @Test void profissionalComCirurgiaNaoPodeSerExcluidoNemTrocarDeArea() {
        agendar(10, cirurgiao, sala1, INICIO, FIM);
        assertThrows(ConflitoException.class, () -> profissionais.excluir(cirurgiao));
        assertThrows(ConflitoException.class, () -> profissionais.atualizar(cirurgiao, new ProfissionalRequest("Carla", "CRM/MG 1",
            "31999999999", "medico@hospital.com", CategoriaProfissional.CIRURGIAO, "Ortopedia", "Outra área")));
        assertDoesNotThrow(() -> profissionais.atualizar(cirurgiao, new ProfissionalRequest("Carla Souza", "CRM/MG 1",
            "31888888888", "novo@hospital.com", CategoriaProfissional.CIRURGIAO, "Ortopedia", "Cirurgia do joelho")));
        assertDoesNotThrow(() -> profissionais.excluir(outroCirurgiao));
    }

    @Test void gerenciaSalasComNomeUnicoESemExcluirSalaComCirurgia() {
        assertThrows(ConflitoException.class, () -> salas.criar(" sala 1 "));
        assertThrows(IllegalArgumentException.class, () -> salas.criar(" "));
        assertEquals("Sala 3", salas.atualizar(sala2, "Sala 3").getNome());
        assertThrows(ConflitoException.class, () -> salas.atualizar(sala2, "SALA 1"));
        assertEquals(List.of("Sala 1", "Sala 3"), salas.listar().stream().map(SalaCirurgica::getNome).toList());
        agendar(10, cirurgiao, sala1, INICIO, FIM);
        assertThrows(ConflitoException.class, () -> salas.excluir(sala1));
        salas.excluir(sala2);
        assertThrows(NaoEncontradoException.class, () -> salas.buscar(sala2));
    }

    @Test void mesmoMetodoListaComOrdenacoesDiferentes() {
        var primeira = agendar(10, cirurgiao, sala1, INICIO, FIM);
        var segunda = agendar(20, eva, sala2, INICIO.plusDays(1), FIM.plusDays(1));
        var terceira = agendar(10, cirurgiao, sala1, INICIO.plusDays(2), FIM.plusDays(2));
        cirurgias.alterarSituacao(terceira.getId(), SituacaoCirurgia.CANCELADA);
        assertEquals(List.of(primeira.getId(), segunda.getId(), terceira.getId()), ids("inicio-asc"));
        assertEquals(List.of(terceira.getId(), segunda.getId(), primeira.getId()), ids("inicio-desc"));
        assertEquals(List.of(primeira.getId(), segunda.getId(), terceira.getId()), ids("situacao"));
        assertEquals(ids("inicio-asc"), ids(null));
        assertThrows(IllegalArgumentException.class, () -> cirurgias.listar(null, null, null, null, null, "nome"));
        assertFalse(CirurgiaService.aceitaOrdenacao("qualquer"));
    }

    private List<Long> ids(String ordem) {
        return cirurgias.listar(null, null, null, null, null, ordem).stream().map(Cirurgia::getId).toList();
    }

    @Test void consultarRecebeFiltroEOrdemComoInterfacesFuncionais() {
        agendar(10, cirurgiao, sala1, INICIO, FIM);
        var longa = agendar(20, eva, sala2, INICIO.plusDays(1), FIM.plusDays(1).plusHours(3));
        var resultado = cirurgias.consultar(
            c -> java.time.Duration.between(c.getInicio(), c.getFim()).toHours() >= 3,
            java.util.Comparator.comparing(Cirurgia::getInicio));
        assertEquals(List.of(longa.getId()), resultado.stream().map(Cirurgia::getId).toList());
    }
}
