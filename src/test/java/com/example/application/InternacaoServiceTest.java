package com.example.application;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.example.application.exception.*;
import com.example.application.model.*;
import com.example.application.repository.InternacaoRepositoryEmMemoria;
import com.example.application.repository.QuartoRepositoryEmMemoria;
import com.example.application.repository.PacienteRepositoryEmMemoria;
import com.example.application.repository.ProfissionalRepositoryEmMemoria;
import com.example.application.service.InternacaoService;
import com.example.application.service.QuartoService;

class InternacaoServiceTest {
    private final LocalDate hoje = LocalDate.now();
    private QuartoService quartos;
    private InternacaoService service;

    @BeforeEach void preparar() {
        quartos = new QuartoService(new QuartoRepositoryEmMemoria());
        var pacientes = new PacienteRepositoryEmMemoria();
        var profissionais = new ProfissionalRepositoryEmMemoria();
        for (long id : new long[]{1, 2, 3}) CadastrosInternacaoTeste.paciente(pacientes, id);
        for (long id : new long[]{20, 21, 22, 30, 40}) CadastrosInternacaoTeste.profissional(profissionais, id);
        service = new InternacaoService(new InternacaoRepositoryEmMemoria(), quartos, pacientes, profissionais);
    }

    private Internacao internar(long pacienteId, long quartoId) {
        return service.registrar(pacienteId, 20L, quartoId, hoje.minusDays(3), hoje.plusDays(2), "Pós-operatório");
    }

    @Test void registrarOcupaVagaDoQuarto() {
        long quarto = quartos.criar(101, 1, 2).getId();
        var internacao = internar(1, quarto);
        assertTrue(internacao.estaAtiva());
        assertEquals(SituacaoInternacao.ATIVA, service.buscar(internacao.getId()).getSituacao());
        assertEquals(1, quartos.buscar(quarto).ocupacaoAtual());
        assertTrue(quartos.buscar(quarto).getInternacoesAtivas().contains(internacao.getId()));
    }

    @Test void quartoLotadoRecusaNovaInternacaoSemGravar() {
        long quarto = quartos.criar(204, 2, 1).getId();
        internar(1, quarto);
        assertEquals(SituacaoQuarto.OCUPADO, quartos.buscar(quarto).getSituacao());
        assertThrows(QuartoSemVagasException.class, () -> internar(2, quarto));
        assertEquals(1, service.listar(null, null, null, null).size());
        assertEquals(1, quartos.buscar(quarto).ocupacaoAtual());
    }

    @Test void pacienteNaoPodeTerDuasInternacoesAtivas() {
        long a = quartos.criar(101, 1, 2).getId();
        long b = quartos.criar(102, 1, 2).getId();
        var primeira = internar(1, a);
        var erro = assertThrows(InternacaoSimultaneaException.class, () -> internar(1, b));
        assertEquals("O paciente já possui uma internação ativa.", erro.getMessage());
        assertEquals(0, quartos.buscar(b).ocupacaoAtual());
        assertEquals(1, service.listar(1L, null, null, null).size());
        service.darAlta(primeira.getId(), hoje, null);
        internar(1, b);
        assertEquals(2, service.listar(1L, null, null, null).size());
    }

    @Test void dadosInvalidosNaoOcupamQuarto() {
        long quarto = quartos.criar(101, 1, 2).getId();
        assertThrows(IllegalArgumentException.class,
            () -> service.registrar(null, 20L, quarto, hoje, hoje, null));
        assertThrows(IllegalArgumentException.class,
            () -> service.registrar(1L, 0L, quarto, hoje, hoje, null));
        assertThrows(IllegalArgumentException.class,
            () -> service.registrar(1L, 20L, quarto, hoje.plusDays(1), hoje.plusDays(5), null));
        assertThrows(IllegalArgumentException.class,
            () -> service.registrar(1L, 20L, quarto, hoje, hoje.minusDays(1), null));
        assertThrows(IllegalArgumentException.class,
            () -> service.registrar(1L, 20L, quarto, null, hoje, null));
        assertThrows(NaoEncontradoException.class,
            () -> service.registrar(1L, 20L, 999L, hoje, hoje, null));
        assertThrows(NaoEncontradoException.class,
            () -> service.registrar(999L, 20L, quarto, hoje, hoje, null));
        assertThrows(NaoEncontradoException.class,
            () -> service.registrar(1L, 999L, quarto, hoje, hoje, null));
        assertEquals(0, quartos.buscar(quarto).ocupacaoAtual());
        assertTrue(service.listar(null, null, null, null).isEmpty());
    }

    @Test void altaFinalizaELiberaVaga() {
        long quarto = quartos.criar(204, 2, 1).getId();
        var internacao = internar(1, quarto);
        var finalizada = service.darAlta(internacao.getId(), hoje, "Paciente estável");
        assertEquals(SituacaoInternacao.FINALIZADA, finalizada.getSituacao());
        assertEquals(hoje, finalizada.getDataEfetivaAlta());
        assertTrue(finalizada.getObservacoes().contains("Alta: Paciente estável"));
        assertEquals(0, quartos.buscar(quarto).ocupacaoAtual());
        assertEquals(SituacaoQuarto.DISPONIVEL, quartos.buscar(quarto).getSituacao());
    }

    @Test void altaInvalidaNaoAlteraNada() {
        long quarto = quartos.criar(101, 1, 2).getId();
        long id = internar(1, quarto).getId();
        assertThrows(IllegalArgumentException.class, () -> service.darAlta(id, hoje.minusDays(10), null));
        assertThrows(IllegalArgumentException.class, () -> service.darAlta(id, hoje.plusDays(1), null));
        assertThrows(IllegalArgumentException.class, () -> service.darAlta(id, null, null));
        assertTrue(service.buscar(id).estaAtiva());
        assertEquals(1, quartos.buscar(quarto).ocupacaoAtual());
        service.darAlta(id, hoje, null);
        assertThrows(ConflitoException.class, () -> service.darAlta(id, hoje, null));
        assertThrows(NaoEncontradoException.class, () -> service.darAlta(999, hoje, null));
    }

    @Test void atualizarSoEmInternacaoAtiva() {
        long quarto = quartos.criar(101, 1, 2).getId();
        long id = internar(1, quarto).getId();
        var atualizada = service.atualizar(id, 21L, hoje.plusDays(10), "Prorrogada");
        assertEquals(21, atualizada.getProfissionalId());
        assertEquals(hoje.plusDays(10), atualizada.getDataPrevistaAlta());
        assertEquals("Prorrogada", service.buscar(id).getObservacoes());
        assertThrows(IllegalArgumentException.class, () -> service.atualizar(id, 21L, hoje.minusDays(10), null));
        assertEquals(hoje.plusDays(10), service.buscar(id).getDataPrevistaAlta());
        service.darAlta(id, hoje, null);
        assertThrows(ConflitoException.class, () -> service.atualizar(id, 22L, hoje.plusDays(20), null));
    }

    @Test void transferenciaMoveVagaEntreQuartos() {
        long origem = quartos.criar(204, 2, 1).getId();
        long destino = quartos.criar(305, 3, 4).getId();
        long id = internar(1, origem).getId();
        var transferida = service.transferir(id, destino);
        assertEquals(destino, transferida.getQuartoId());
        assertEquals(2, transferida.getHistoricoQuartos().size());
        assertEquals(204, transferida.getHistoricoQuartos().get(0).getNumeroQuarto());
        assertEquals(hoje, transferida.getHistoricoQuartos().get(0).getDataSaida());
        assertNull(transferida.getHistoricoQuartos().get(1).getDataSaida());
        assertThrows(IllegalArgumentException.class, () -> service.darAlta(id, hoje.minusDays(1), null));
        assertEquals(0, quartos.buscar(origem).ocupacaoAtual());
        assertEquals(1, quartos.buscar(destino).ocupacaoAtual());
        service.darAlta(id, hoje, null);
        assertEquals(0, quartos.buscar(destino).ocupacaoAtual());
    }

    @Test void transferenciaInvalidaMantemQuartoOriginal() {
        long origem = quartos.criar(101, 1, 2).getId();
        long lotado = quartos.criar(204, 2, 1).getId();
        internar(2, lotado);
        long id = internar(1, origem).getId();
        assertThrows(QuartoSemVagasException.class, () -> service.transferir(id, lotado));
        assertThrows(ConflitoException.class, () -> service.transferir(id, origem));
        assertThrows(NaoEncontradoException.class, () -> service.transferir(id, 999L));
        assertEquals(origem, service.buscar(id).getQuartoId());
        assertEquals(1, quartos.buscar(origem).ocupacaoAtual());
        assertEquals(1, quartos.buscar(lotado).ocupacaoAtual());
    }

    @Test void editarAlteraDadosETransfereDeUmaVez() {
        long origem = quartos.criar(101, 1, 2).getId();
        long destino = quartos.criar(102, 1, 2).getId();
        long lotado = quartos.criar(103, 1, 1).getId();
        internar(2, lotado);
        long id = internar(1, origem).getId();
        assertThrows(ConflitoException.class,
            () -> service.editar(id, 30L, hoje.plusDays(9), "Não deve gravar", lotado));
        assertEquals(20, service.buscar(id).getProfissionalId());
        service.editar(id, 30L, hoje.plusDays(9), "Transferido", destino);
        var editada = service.buscar(id);
        assertEquals(30, editada.getProfissionalId());
        assertEquals(destino, editada.getQuartoId());
        assertEquals(0, quartos.buscar(origem).ocupacaoAtual());
        assertEquals(1, quartos.buscar(destino).ocupacaoAtual());
    }

    @Test void quartoComInternacaoAtivaNaoPodeSerExcluido() {
        long quarto = quartos.criar(101, 1, 2).getId();
        long id = internar(1, quarto).getId();
        assertThrows(ConflitoException.class, () -> quartos.excluir(quarto));
        service.darAlta(id, hoje, null);
        quartos.excluir(quarto);
    }

    @Test void filtraPorPacienteProfissionalQuartoESituacao() {
        long a = quartos.criar(101, 1, 3).getId();
        long b = quartos.criar(102, 1, 3).getId();
        long primeira = internar(1, a).getId();
        internar(2, a);
        service.registrar(3L, 40L, b, hoje.minusDays(1), hoje.plusDays(1), null);
        service.darAlta(primeira, hoje, null);
        assertEquals(1, service.listar(1L, null, null, null).size());
        assertEquals(1, service.listar(null, 40L, null, null).size());
        assertEquals(2, service.listar(null, null, a, null).size());
        assertEquals(2, service.listar(null, null, null, SituacaoInternacao.ATIVA).size());
        assertEquals(1, service.listar(null, null, a, SituacaoInternacao.FINALIZADA).size());
    }

    @Test void transicaoDeSituacaoSoDeAtivaParaFinalizada() {
        assertTrue(SituacaoInternacao.ATIVA.permiteTransicaoPara(SituacaoInternacao.FINALIZADA));
        assertFalse(SituacaoInternacao.FINALIZADA.permiteTransicaoPara(SituacaoInternacao.ATIVA));
        assertFalse(SituacaoInternacao.ATIVA.permiteTransicaoPara(SituacaoInternacao.ATIVA));
    }

    @Test void filtraPorPeriodoDeEntradaComExtremosInclusos() {
        long quarto = quartos.criar(101, 1, 3).getId();
        service.registrar(1L, 20L, quarto, hoje.minusDays(10), hoje, null);
        service.registrar(2L, 20L, quarto, hoje.minusDays(5), hoje, null);
        service.registrar(3L, 20L, quarto, hoje.minusDays(1), hoje, null);
        var periodo = service.listar(null, null, null, null, hoje.minusDays(10), hoje.minusDays(5), "entrada-asc");
        assertEquals(List.of(1L, 2L), periodo.stream().map(Internacao::getPacienteId).toList());
        assertEquals(1, service.listar(null, null, null, null, hoje.minusDays(2), null, null).size());
        assertEquals(2, service.listar(null, null, null, null, null, hoje.minusDays(5), null).size());
    }

    @Test void mesmoMetodoAceitaOrdenacoesDiferentes() {
        long quarto = quartos.criar(101, 1, 3).getId();
        service.registrar(2L, 20L, quarto, hoje.minusDays(5), hoje.plusDays(1), null);
        service.registrar(3L, 20L, quarto, hoje.minusDays(9), hoje.plusDays(7), null);
        service.registrar(1L, 20L, quarto, hoje.minusDays(1), hoje.plusDays(3), null);
        assertEquals(List.of(1L, 2L, 3L), pacientesNaOrdem("entrada-desc"));
        assertEquals(List.of(3L, 2L, 1L), pacientesNaOrdem("entrada-asc"));
        assertEquals(List.of(2L, 1L, 3L), pacientesNaOrdem("alta-prevista"));
        assertEquals(List.of(1L, 2L, 3L), pacientesNaOrdem("paciente"));
        assertEquals(pacientesNaOrdem("entrada-desc"), pacientesNaOrdem(null));
    }

    private List<Long> pacientesNaOrdem(String ordem) {
        return service.listar(null, null, null, null, null, null, ordem).stream()
            .map(Internacao::getPacienteId).toList();
    }

    @Test void ordenacaoOuPeriodoInvalidoSaoRecusados() {
        assertThrows(IllegalArgumentException.class,
            () -> service.listar(null, null, null, null, null, null, "nome"));
        assertThrows(IllegalArgumentException.class,
            () -> service.listar(null, null, null, null, hoje, hoje.minusDays(1), null));
        assertFalse(InternacaoService.aceitaOrdenacao("qualquer"));
        assertTrue(InternacaoService.aceitaOrdenacao(InternacaoService.ORDEM_PADRAO));
    }

    @Test void consultarRecebeCriterioEOrdemComoInterfacesFuncionais() {
        long quarto = quartos.criar(101, 1, 3).getId();
        service.registrar(1L, 20L, quarto, hoje.minusDays(4), hoje.plusDays(10), null);
        service.registrar(2L, 21L, quarto, hoje.minusDays(2), hoje, null);
        Predicate<Internacao> altaPrevistaAteHoje = i -> !i.getDataPrevistaAlta().isAfter(hoje);
        var resultado = service.consultar(altaPrevistaAteHoje, Comparator.comparingLong(Internacao::getId));
        assertEquals(1, resultado.size());
        assertEquals(2, resultado.get(0).getPacienteId());
    }
}
