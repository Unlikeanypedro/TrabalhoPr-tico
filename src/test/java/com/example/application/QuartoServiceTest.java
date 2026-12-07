package com.example.application;

import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.example.application.model.*;
import com.example.application.repository.QuartoRepositoryEmMemoria;
import com.example.application.service.QuartoService;
import com.example.application.exception.*;

class QuartoServiceTest {
    private QuartoService service;
    @BeforeEach void preparar() { service = new QuartoService(new QuartoRepositoryEmMemoria()); }

    @Test void cadastroValidaDadosENumeroUnico() {
        assertThrows(IllegalArgumentException.class, () -> service.criar(0, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> service.criar(101, 1, 0));
        var q = service.criar(101, 0, 2);
        assertEquals(0, q.ocupacaoAtual());
        assertEquals(SituacaoQuarto.DISPONIVEL, q.getSituacao());
        assertThrows(ConflitoException.class, () -> service.criar(101, 2, 3));
    }

    @Test void lotacaoEAltaPreservamOutrasInternacoes() {
        long id = service.criar(101, 1, 2).getId();
        service.registrarEntrada(id, 10);
        assertTrue(service.buscar(id).estaDisponivel());
        service.registrarEntrada(id, 11);
        assertEquals(SituacaoQuarto.OCUPADO, service.buscar(id).getSituacao());
        assertThrows(ConflitoException.class, () -> service.registrarEntrada(id, 12));
        assertThrows(ConflitoException.class, () -> service.registrarEntrada(id, 10));
        assertThrows(ConflitoException.class, () -> service.registrarAlta(id, 99));
        service.registrarAlta(id, 10);
        assertEquals(java.util.Set.of(11L), service.buscar(id).getInternacoesAtivas());
        assertTrue(service.buscar(id).estaDisponivel());
        assertThrows(ConflitoException.class, () -> service.registrarAlta(id, 10));
    }

    @Test void alteracoesInvalidasNaoModificamDadosSalvos() {
        long id = service.criar(101, 1, 2).getId();
        service.criar(102, 1, 1);
        service.registrarEntrada(id, 10);
        service.registrarEntrada(id, 11);
        assertThrows(ConflitoException.class, () -> service.atualizar(id, 999, 3, 1));
        assertEquals(101, service.buscar(id).getNumero());
        assertThrows(ConflitoException.class, () -> service.atualizar(id, 102, 1, 2));
        assertThrows(ConflitoException.class, () -> service.excluir(id));
        service.buscar(id).liberarQuarto(10);
        assertEquals(2, service.buscar(id).ocupacaoAtual());
        service.registrarAlta(id, 10);
        service.registrarAlta(id, 11);
        service.excluir(id);
        assertThrows(NaoEncontradoException.class, () -> service.buscar(id));
    }

    @Test void mesmaInternacaoNaoOcupaDoisQuartos() {
        long a = service.criar(101, 1, 2).getId();
        long b = service.criar(102, 1, 2).getId();
        service.registrarEntrada(a, 1);
        assertThrows(ConflitoException.class, () -> service.registrarEntrada(b, 1));
        service.registrarAlta(a, 1);
        service.registrarEntrada(b, 1);
        assertEquals(1, service.buscar(b).ocupacaoAtual());
    }

    @Test void filtraPorNumeroAndarESituacao() {
        long id = service.criar(101, 1, 1).getId();
        service.criar(201, 2, 2);
        service.registrarEntrada(id, 1);
        assertEquals(1, service.listar(101, 1, SituacaoQuarto.OCUPADO).size());
        assertTrue(service.listar(101, 1, SituacaoQuarto.DISPONIVEL).isEmpty());
    }

    @Test void duasEntradasSimultaneasNaoUltrapassamCapacidade() throws Exception {
        long id = service.criar(101, 1, 1).getId();
        var inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var tarefas = new java.util.ArrayList<Future<Boolean>>();
            for (long internacao = 1; internacao <= 2; internacao++) {
                final long referencia = internacao;
                tarefas.add(executor.submit(() -> {
                    inicio.await();
                    try { service.registrarEntrada(id, referencia); return true; }
                    catch (ConflitoException e) { return false; }
                }));
            }
            inicio.countDown();
            int sucessos = 0;
            for (var tarefa : tarefas) if (tarefa.get(5, TimeUnit.SECONDS)) sucessos++;
            assertEquals(1, sucessos);
            assertEquals(1, service.buscar(id).ocupacaoAtual());
        }
    }
    @Test void limitesValemMesmoSemPassarPelosControllers() {
        int[][] invalidos = {
            {0, 0, 1}, {10000, 0, 1}, {101, -3, 1},
            {101, 31, 1}, {101, 0, 0}, {101, 0, 21}
        };
        for (int[] dados : invalidos) {
            assertThrows(DadosQuartoInvalidosException.class,
                () -> service.criar(dados[0], dados[1], dados[2]));
        }
        assertTrue(service.listar(null, null, null).isEmpty());
        var minimo = service.criar(1, -2, 1);
        var maximo = service.criar(9999, 30, 20);
        assertEquals(-2, minimo.getAndar());
        assertEquals(20, maximo.getCapacidadeMaxima());
        assertThrows(DadosQuartoInvalidosException.class,
            () -> service.atualizar(maximo.getId(), 9998, 31, 20));
        assertEquals(9999, service.buscar(maximo.getId()).getNumero());
        assertEquals(30, service.buscar(maximo.getId()).getAndar());
    }

    @Test void identificadoresInvalidosNaoAlteramOcupacao() {
        long id = service.criar(101, 1, 2).getId();
        assertThrows(DadosQuartoInvalidosException.class, () -> service.registrarEntrada(id, 0));
        assertThrows(DadosQuartoInvalidosException.class, () -> service.registrarEntrada(id, -1));
        assertThrows(DadosQuartoInvalidosException.class, () -> service.registrarAlta(id, -1));
        assertEquals(0, service.buscar(id).ocupacaoAtual());
    }

    @Test void mesmoMetodoListaComOrdenacoesDiferentes() {
        long a = service.criar(301, 3, 2).getId();
        service.criar(102, 1, 1);
        long c = service.criar(205, 2, 4).getId();
        service.registrarEntrada(a, 1);
        service.registrarEntrada(c, 2);
        assertEquals(java.util.List.of(102, 205, 301), numeros("numero-asc"));
        assertEquals(java.util.List.of(301, 205, 102), numeros("numero-desc"));
        assertEquals(java.util.List.of(102, 205, 301), numeros("andar"));
        assertEquals(java.util.List.of(205, 102, 301), numeros("vagas"));
        assertEquals(numeros("numero-asc"), numeros(null));
        assertEquals(java.util.List.of(205, 301), service.listar(null, null, SituacaoQuarto.DISPONIVEL, "numero-asc")
            .stream().filter(q -> q.getNumero() != 102).map(Quarto::getNumero).toList());
        assertThrows(IllegalArgumentException.class, () -> service.listar(null, null, null, "nome"));
        assertFalse(QuartoService.aceitaOrdenacao("qualquer"));
    }

    private java.util.List<Integer> numeros(String ordem) {
        return service.listar(null, null, null, ordem).stream().map(Quarto::getNumero).toList();
    }

    @Test void consultarRecebeFiltroEOrdemComoInterfacesFuncionais() {
        service.criar(101, 1, 2);
        service.criar(102, 1, 6);
        service.criar(201, 2, 8);
        var grandes = service.consultar(q -> q.getCapacidadeMaxima() > 4,
            java.util.Comparator.comparingInt(Quarto::getCapacidadeMaxima).reversed());
        assertEquals(java.util.List.of(201, 102), grandes.stream().map(Quarto::getNumero).toList());
    }
}
