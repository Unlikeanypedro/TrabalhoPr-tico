package com.example.application.service;

import com.example.application.dto.ProfissionalRequest;
import com.example.application.exception.*;
import com.example.application.model.*;
import com.example.application.repository.*;
import java.util.*;
import java.util.function.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ProfissionalService {
    public static final String ORDEM_PADRAO = "nome";

    private static final Comparator<Profissional> POR_NOME =
        Comparator.comparing(Profissional::getNome, String.CASE_INSENSITIVE_ORDER).thenComparingLong(Profissional::getId);
    private static final Map<String, Comparator<Profissional>> ORDENACOES = Map.of(
        "nome", POR_NOME,
        "nome-desc", POR_NOME.reversed(),
        "categoria", Comparator.comparing(Profissional::getCategoria).thenComparing(POR_NOME),
        "registro", Comparator.comparing(Profissional::getRegistroProfissional, String.CASE_INSENSITIVE_ORDER)
            .thenComparingLong(Profissional::getId)
    );

    private final ProfissionalRepository repository;
    private final ReferenciasConsulta referencias;
    private final ConsultaRepository consultas;
    private final CirurgiaRepository cirurgias;
    private final InternacaoRepository internacoes;

    public ProfissionalService(ProfissionalRepository repository, ReferenciasConsulta referencias, ConsultaRepository consultas) {
        this(repository, referencias, consultas, null, null);
    }

    public ProfissionalService(ProfissionalRepository repository, ReferenciasConsulta referencias,
            ConsultaRepository consultas, CirurgiaRepository cirurgias) {
        this(repository, referencias, consultas, cirurgias, null);
    }

    @Autowired
    public ProfissionalService(ProfissionalRepository repository, ReferenciasConsulta referencias,
            ConsultaRepository consultas, CirurgiaRepository cirurgias, InternacaoRepository internacoes) {
        this.repository = repository;
        this.referencias = referencias;
        this.consultas = consultas;
        this.cirurgias = cirurgias;
        this.internacoes = internacoes;
    }

    public synchronized Profissional criar(ProfissionalRequest dados) {
        Profissional profissional = dados.criar(repository.proximoId());
        validarRegistroUnico(profissional);
        repository.salvar(profissional);
        return profissional;
    }

    public synchronized Profissional buscar(long id) {
        if (id <= 0) throw new IllegalArgumentException("ID do profissional deve ser positivo.");
        return repository.buscarPorId(id).orElseThrow(() -> new NaoEncontradoException("Profissional não encontrado."));
    }

    public synchronized List<Profissional> listar(String nome, CategoriaProfissional categoria, String especialidade) {
        return listar(nome, categoria, especialidade, ORDEM_PADRAO);
    }

    public synchronized List<Profissional> listar(String nome, CategoriaProfissional categoria, String especialidade,
            String ordem) {
        String ordenacao = ordem == null || ordem.isBlank() ? ORDEM_PADRAO : ordem;
        if (!aceitaOrdenacao(ordenacao))
            throw new IllegalArgumentException("Ordenação inválida. Use nome, nome-desc, categoria ou registro.");
        Predicate<Profissional> filtro = p -> true;
        if (nome != null && !nome.isBlank()) {
            String procurado = nome.strip().toLowerCase(Locale.ROOT);
            filtro = filtro.and(p -> p.getNome().toLowerCase(Locale.ROOT).contains(procurado));
        }
        if (categoria != null) filtro = filtro.and(p -> p.getCategoria() == categoria);
        if (especialidade != null && !especialidade.isBlank()) {
            String procurada = especialidade.strip();
            filtro = filtro.and(p -> p.getEspecialidade() != null && p.getEspecialidade().equalsIgnoreCase(procurada));
        }
        return consultar(filtro, ORDENACOES.get(ordenacao));
    }

    public synchronized List<Profissional> consultar(Predicate<Profissional> filtro, Comparator<Profissional> ordem) {
        return repository.listar().stream().filter(filtro).sorted(ordem).toList();
    }

    public static boolean aceitaOrdenacao(String ordem) {
        return ordem != null && ORDENACOES.containsKey(ordem);
    }

    public synchronized Profissional atualizar(long id, ProfissionalRequest dados) {
        Profissional anterior = buscar(id);
        Profissional atualizado = dados.criar(id);
        validarRegistroUnico(atualizado);
        boolean cirurgico = temCirurgias(id);
        if ((temHistorico(id) || !listarConsultas(id).isEmpty() || cirurgico) &&
                (anterior.getCategoria() != atualizado.getCategoria() ||
                 !Objects.equals(anterior.getEspecialidade(), atualizado.getEspecialidade())))
            throw new ConflitoException("Não é possível alterar categoria ou especialidade de um profissional com registros vinculados.");
        if (cirurgico && !Objects.equals(anterior.getAreaCirurgica(), atualizado.getAreaCirurgica()))
            throw new ConflitoException("Não é possível alterar a área cirúrgica de um profissional com cirurgias vinculadas.");
        repository.salvar(atualizado);
        return atualizado;
    }

    public synchronized void excluir(long id) {
        buscar(id);
        if (temHistorico(id) || !listarConsultas(id).isEmpty() || temCirurgias(id) || temInternacoes(id))
            throw new ConflitoException("Não é possível excluir um profissional com registros vinculados.");
        repository.excluir(id);
    }

    public synchronized List<Consulta> listarConsultas(long id) {
        buscar(id);
        return consultas.listar().stream().filter(c -> c.getMedico().id() == id)
            .sorted(Comparator.comparing(Consulta::getDataHora)).toList();
    }

    public synchronized Encaminhamento encaminhar(long id, Encaminhamento dados) {
        if (!(buscar(id) instanceof ClinicoGeral clinico))
            throw new ConflitoException("Somente clínicos gerais podem registrar encaminhamentos neste módulo.");
        validarPaciente(dados.pacienteId());
        Encaminhamento registro = clinico.encaminhar(dados.pacienteId(), dados.especialidade(), dados.motivo());
        repository.salvarEncaminhamento(id, registro);
        return registro;
    }

    public synchronized ProcedimentoProfissional registrarProcedimento(long id, ProcedimentoProfissional dados) {
        if (!(buscar(id) instanceof Cirurgiao cirurgiao))
            throw new ConflitoException("Somente cirurgiões podem registrar procedimentos cirúrgicos.");
        validarPaciente(dados.pacienteId());
        var registro = cirurgiao.registrarProcedimento(dados.pacienteId(), dados.dataHora(), dados.descricao());
        repository.salvarProcedimento(id, registro);
        return registro;
    }

    public synchronized List<Encaminhamento> listarEncaminhamentos(long id) {
        buscar(id);
        return List.copyOf(repository.listarEncaminhamentos(id));
    }

    public synchronized List<ProcedimentoProfissional> listarProcedimentos(long id) {
        buscar(id);
        return List.copyOf(repository.listarProcedimentos(id));
    }

    private boolean temHistorico(long id) {
        return !repository.listarEncaminhamentos(id).isEmpty() || !repository.listarProcedimentos(id).isEmpty();
    }

    private boolean temCirurgias(long id) {
        return cirurgias != null && cirurgias.existePorProfissional(id);
    }

    private boolean temInternacoes(long id) {
        return internacoes != null && internacoes.listar().stream().anyMatch(i -> i.getProfissionalId() == id);
    }

    private void validarPaciente(long id) {
        if (!referencias.pacienteExiste(id)) throw new NaoEncontradoException("Paciente não encontrado.");
    }

    private void validarRegistroUnico(Profissional profissional) {
        if (repository.listar().stream().anyMatch(p -> p.getId() != profissional.getId() &&
                p.getRegistroProfissional().equalsIgnoreCase(profissional.getRegistroProfissional())))
            throw new ConflitoException("Já existe um profissional com esse registro.");
    }
}
