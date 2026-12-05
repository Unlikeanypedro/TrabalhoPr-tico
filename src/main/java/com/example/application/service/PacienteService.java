package com.example.application.service;

import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.Consulta;
import com.example.application.model.Paciente;
import com.example.application.repository.ConsultaRepository;
import com.example.application.repository.InternacaoRepository;
import com.example.application.repository.PacienteRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;

@Service
public class PacienteService {

    private static final Comparator<String> POR_NOME =
        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);
    private static final Map<String, Comparator<Paciente>> ORDENACOES = Map.of(
        "nome-asc", Comparator.comparing(Paciente::getNome, POR_NOME)
            .thenComparingLong(Paciente::getId),
        "nome-desc", Comparator.comparing(Paciente::getNome, POR_NOME)
            .reversed().thenComparingLong(Paciente::getId),
        "recentes", Comparator.comparingLong(Paciente::getId).reversed()
    );

    private final PacienteRepository repository;
    private final ConsultaRepository consultas;
    private final InternacaoRepository internacoes;

    public PacienteService(PacienteRepository repository, ConsultaRepository consultas,
            InternacaoRepository internacoes) {
        this.repository = repository;
        this.consultas = consultas;
        this.internacoes = internacoes;
    }

    public List<Paciente> listar() {
        return listar(null, null, null, "nome-asc");
    }

    public List<Paciente> listar(String nome, String cpf, String cidade, String ordem) {
        String ordenacao = ordem == null || ordem.isBlank() ? "nome-asc" : ordem;
        Comparator<Paciente> comparador = ORDENACOES.get(ordenacao);
        if (comparador == null) {
            throw new IllegalArgumentException("Informe uma ordenação válida para os pacientes.");
        }
        String nomeFiltro = textoMinusculo(nome);
        String cpfFiltro = normalizarCpf(cpf);
        String cidadeFiltro = textoMinusculo(cidade);
        Predicate<Paciente> filtro = paciente ->
            (nomeFiltro == null || (paciente.getNome() != null
                && paciente.getNome().toLowerCase(Locale.ROOT).contains(nomeFiltro)))
            && (cpfFiltro == null || cpfFiltro.equals(paciente.getCpf()))
            && (cidadeFiltro == null || (paciente.getCidade() != null
                && paciente.getCidade().toLowerCase(Locale.ROOT).contains(cidadeFiltro)));
        return repository.listar().stream().filter(filtro).sorted(comparador).toList();
    }

    public Paciente buscar(long id) {
        if (id <= 0) throw new IllegalArgumentException("ID do paciente deve ser positivo.");
        return repository.buscarPorId(id)
            .orElseThrow(() -> new NaoEncontradoException("Paciente não encontrado."));
    }

    public List<Consulta> listarConsultas(long id) {
        buscar(id);
        return consultas.listar().stream()
            .filter(consulta -> consulta.getPacienteId() == id)
            .sorted(Comparator.comparing(Consulta::getDataHora).reversed()
                .thenComparing(Comparator.comparingLong(Consulta::getId).reversed()))
            .toList();
    }

    public Paciente cadastrar(Paciente dados) {
        if (dados == null) throw new IllegalArgumentException("Informe os dados do paciente.");
        preparar(dados, 0);
        if (dados.getId() <= 0) {
            dados.setId(repository.proximoId());
        }
        return repository.salvar(dados);
    }

    public Paciente atualizar(long id, Paciente dados) {
        if (dados == null) throw new IllegalArgumentException("Informe os dados do paciente.");
        Paciente existente = buscar(id);
        preparar(dados, existente.getId());
        dados.setId(id);
        return repository.salvar(dados);
    }

    public void excluir(long id) {
        buscar(id);
        if (possuiVinculos(id)) {
            throw new ConflitoException(
                "Paciente com consultas ou internações registradas não pode ser excluído.");
        }
        repository.excluir(id);
    }

    private boolean possuiVinculos(long id) {
        return consultas.listar().stream().anyMatch(consulta -> consulta.getPacienteId() == id)
            || internacoes.listar().stream()
                .anyMatch(internacao -> internacao.getPacienteId() == id);
    }

    private void preparar(Paciente dados, long idAtual) {
        dados.setNome(obrigatorio(dados.getNome(), "Nome"));
        dados.setCpf(normalizarCpf(dados.getCpf()));
        if (dados.getCpf() != null) {
            boolean duplicado = repository.listar().stream()
                .anyMatch(paciente -> paciente.getId() != idAtual
                    && dados.getCpf().equals(paciente.getCpf()));
            if (duplicado) {
                throw new ConflitoException("Já existe um paciente com esse CPF.");
            }
        }
    }

    private static String obrigatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " deve ser informado.");
        }
        return valor.strip();
    }

    private static String normalizarCpf(String cpf) {
        if (cpf == null || cpf.isBlank()) return null;
        String digitos = cpf.replaceAll("\\D", "");
        if (digitos.length() != 11) {
            throw new IllegalArgumentException("CPF deve conter 11 dígitos.");
        }
        return digitos;
    }

    private static String textoMinusculo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip().toLowerCase(Locale.ROOT);
    }
}