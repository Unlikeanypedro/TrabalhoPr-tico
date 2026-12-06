package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.Consulta;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.Paciente;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.TipoConsulta;
import com.example.application.model.Internacao;
import com.example.application.repository.ConsultaRepositoryEmMemoria;
import com.example.application.repository.InternacaoRepositoryEmMemoria;
import com.example.application.repository.PacienteRepositoryEmMemoria;
import com.example.application.service.PacienteService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PacienteServiceTest {

    private PacienteRepositoryEmMemoria pacientes;
    private ConsultaRepositoryEmMemoria consultas;
    private InternacaoRepositoryEmMemoria internacoes;
    private PacienteService service;

    @BeforeEach
    void preparar() {
        pacientes = new PacienteRepositoryEmMemoria();
        consultas = new ConsultaRepositoryEmMemoria();
        internacoes = new InternacaoRepositoryEmMemoria();
        service = new PacienteService(pacientes, consultas, internacoes);
    }

    private Paciente paciente(String nome, String cpf, String cidade) {
        Paciente paciente = new Paciente();
        paciente.setNome(nome);
        paciente.setCpf(cpf);
        paciente.setCidade(cidade);
        paciente.setDataNascimento(LocalDate.of(1990, 3, 12));
        return paciente;
    }

    @Test
    void cadastraGeraIdEPersisteTodosOsCampos() {
        Paciente dados = paciente("Ana Beatriz Souza", "111.222.333-44", "Belo Horizonte");
        dados.setTelefone("(31) 99999-0001");
        dados.setEmail("ana@example.com");
        dados.setLogradouro("Rua A");
        dados.setNumero("10");
        dados.setBairro("Centro");
        dados.setUf("MG");
        dados.setCep("30100-000");

        Paciente salvo = service.cadastrar(dados);

        assertEquals(1, salvo.getId());
        Paciente encontrado = service.buscar(salvo.getId());
        assertEquals("Ana Beatriz Souza", encontrado.getNome());
        assertEquals("11122233344", encontrado.getCpf());
        assertEquals("Belo Horizonte", encontrado.getCidade());
        assertEquals("MG", encontrado.getUf());
        assertEquals(LocalDate.of(1990, 3, 12), encontrado.getDataNascimento());
    }

    @Test
    void filtraPorNomeCpfECidadeCombinados() {
        service.cadastrar(paciente("Ana Beatriz Souza", "111.222.333-44", "Belo Horizonte"));
        service.cadastrar(paciente("Carlos Henrique Lima", "555.666.777-88", "Contagem"));
        service.cadastrar(paciente("Fernanda Oliveira Rocha", "222.333.444-55", "Betim"));

        assertEquals(1, service.listar("ana", null, null, null).size());
        assertEquals(1, service.listar(null, "55566677788", null, null).size());
        assertEquals(0, service.listar("ana", null, "Contagem", null).size());
        assertEquals("Fernanda Oliveira Rocha",
            service.listar(null, null, "betim", null).get(0).getNome());
        assertEquals(3, service.listar(null, null, null, null).size());
    }

    @Test
    void ordenaPorNomeNasDuasDirecoesEPorCadastroRecente() {
        service.cadastrar(paciente("Carlos", null, null));
        service.cadastrar(paciente("Ana", null, null));
        service.cadastrar(paciente("Bruno", null, null));

        assertEquals("Ana", service.listar(null, null, null, "nome-asc").get(0).getNome());
        assertEquals("Carlos", service.listar(null, null, null, "nome-desc").get(0).getNome());
        assertEquals("Bruno", service.listar(null, null, null, "recentes").get(0).getNome());
        assertThrows(IllegalArgumentException.class,
            () -> service.listar(null, null, null, "invalida"));
    }

    @Test
    void rejeitaCpfDuplicadoAoCadastrarEAtualizar() {
        Paciente primeiro = service.cadastrar(paciente("Ana", "111.222.333-44", null));
        assertThrows(ConflitoException.class,
            () -> service.cadastrar(paciente("Outra", "11122233344", null)));

        Paciente segundo = service.cadastrar(paciente("Carlos", "555.666.777-88", null));
        Paciente atualizacao = paciente("Carlos", "111.222.333-44", null);
        assertThrows(ConflitoException.class, () -> service.atualizar(segundo.getId(), atualizacao));

        Paciente mesmoCpf = paciente("Ana Maria", "111.222.333-44", "Betim");
        assertEquals("Ana Maria", service.atualizar(primeiro.getId(), mesmoCpf).getNome());
    }

    @Test
    void atualizaEExcluiPaciente() {
        Paciente salvo = service.cadastrar(paciente("Ana", null, "Betim"));
        Paciente alterado = paciente("Ana Souza", null, "Nova Lima");
        alterado.setEmail("ana@example.com");

        Paciente atualizado = service.atualizar(salvo.getId(), alterado);

        assertEquals(salvo.getId(), atualizado.getId());
        assertEquals("Ana Souza", service.buscar(salvo.getId()).getNome());
        service.excluir(salvo.getId());
        assertThrows(NaoEncontradoException.class, () -> service.buscar(salvo.getId()));
        assertThrows(NaoEncontradoException.class, () -> service.atualizar(salvo.getId(), alterado));
        assertThrows(NaoEncontradoException.class, () -> service.excluir(salvo.getId()));
    }

    @Test
    void validaNomeCpfENaoEncontrado() {
        assertThrows(IllegalArgumentException.class, () -> service.cadastrar(paciente(" ", null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.cadastrar(null));
        assertThrows(IllegalArgumentException.class,
            () -> service.cadastrar(paciente("Ana", "123", null)));
        assertThrows(IllegalArgumentException.class, () -> service.buscar(0));
        assertThrows(NaoEncontradoException.class, () -> service.buscar(999));
    }

    @Test
    void bloqueiaExclusaoDePacienteComConsultaOuInternacao() {
        Paciente comConsulta = service.cadastrar(paciente("Ana", null, null));
        consultas.salvar(Consulta.restaurar(1, LocalDateTime.of(2026, 11, 20, 10, 0),
            comConsulta.getId(), new MedicoConsulta(1, null), "Retorno", TipoConsulta.ROTINA,
            null, null, SituacaoConsulta.CONCLUIDA, ""));

        assertThrows(ConflitoException.class, () -> service.excluir(comConsulta.getId()));
        assertEquals("Ana", service.buscar(comConsulta.getId()).getNome());

        Paciente comInternacao = service.cadastrar(paciente("Carlos", null, null));
        internacoes.salvar(Internacao.restaurar(1, comInternacao.getId(), 2, 3,
            LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 20), null, "", List.of()));

        assertThrows(ConflitoException.class, () -> service.excluir(comInternacao.getId()));
        assertEquals("Carlos", service.buscar(comInternacao.getId()).getNome());

        Paciente semVinculos = service.cadastrar(paciente("Bruno", null, null));
        service.excluir(semVinculos.getId());
        assertThrows(NaoEncontradoException.class, () -> service.buscar(semVinculos.getId()));
    }

    @Test
    void listaConsultasDoPacienteEmOrdemDecrescente() {
        Paciente salvo = service.cadastrar(paciente("Ana", null, null));
        consultas.salvar(Consulta.restaurar(1, LocalDateTime.of(2026, 11, 20, 10, 0), salvo.getId(),
            new MedicoConsulta(1, null), "Primeira", TipoConsulta.ROTINA, null, null,
            SituacaoConsulta.CONCLUIDA, ""));
        consultas.salvar(Consulta.restaurar(2, LocalDateTime.of(2026, 11, 21, 10, 0), salvo.getId(),
            new MedicoConsulta(1, null), "Segunda", TipoConsulta.ROTINA, null, null,
            SituacaoConsulta.AGENDADA, ""));

        var historico = service.listarConsultas(salvo.getId());

        assertEquals(2, historico.size());
        assertEquals("Segunda", historico.get(0).getMotivo());
        assertEquals("Primeira", historico.get(1).getMotivo());
        assertThrows(IllegalArgumentException.class, () -> service.listarConsultas(0));
    }
}