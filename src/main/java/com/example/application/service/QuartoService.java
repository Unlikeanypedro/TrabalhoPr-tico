package com.example.application.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.application.model.Quarto;
import com.example.application.model.SituacaoQuarto;
import com.example.application.repository.QuartoRepository;
import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;

@Service
public class QuartoService {
    public static final String ORDEM_PADRAO = "numero-asc";

    private static final Comparator<Quarto> POR_NUMERO = Comparator.comparingInt(Quarto::getNumero);
    private static final Map<String, Comparator<Quarto>> ORDENACOES = Map.of(
        "numero-asc", POR_NUMERO,
        "numero-desc", POR_NUMERO.reversed(),
        "andar", Comparator.comparingInt(Quarto::getAndar).thenComparing(POR_NUMERO),
        "vagas", Comparator.comparingInt((Quarto quarto) -> quarto.getCapacidadeMaxima() - quarto.ocupacaoAtual())
            .reversed().thenComparing(POR_NUMERO)
    );

    private final QuartoRepository repository;

    public QuartoService(QuartoRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Quarto criar(int numero, int andar, int capacidade) {
        return alterar(() -> {
            validarNumeroUnico(numero, null);
            Quarto quarto = new Quarto(repository.proximoId(), numero, andar, capacidade);
            repository.salvar(quarto);
            return quarto;
        });
    }

    public List<Quarto> listar(Integer numero, Integer andar, SituacaoQuarto situacao) {
        return listar(numero, andar, situacao, ORDEM_PADRAO);
    }

    public List<Quarto> listar(Integer numero, Integer andar, SituacaoQuarto situacao, String ordem) {
        String ordenacao = ordem == null || ordem.isBlank() ? ORDEM_PADRAO : ordem;
        if (!aceitaOrdenacao(ordenacao)) {
            throw new IllegalArgumentException("Ordenação inválida. Use numero-asc, numero-desc, andar ou vagas.");
        }
        Predicate<Quarto> filtro = quarto -> true;
        if (numero != null) filtro = filtro.and(quarto -> quarto.getNumero() == numero);
        if (andar != null) filtro = filtro.and(quarto -> quarto.getAndar() == andar);
        if (situacao != null) filtro = filtro.and(quarto -> quarto.getSituacao() == situacao);
        return consultar(filtro, ORDENACOES.get(ordenacao));
    }

    public static boolean aceitaOrdenacao(String ordem) {
        return ordem != null && ORDENACOES.containsKey(ordem);
    }

    public List<Quarto> consultar(Predicate<Quarto> filtro, Comparator<Quarto> ordem) {
        return repository.listar().stream().filter(filtro).sorted(ordem).toList();
    }

    public Quarto buscar(long id) {
        return repository.buscarPorId(id)
            .orElseThrow(() -> new NaoEncontradoException("Quarto não encontrado."));
    }

    @Transactional
    public Quarto atualizar(long id, int numero, int andar, int capacidade) {
        return alterar(() -> {
            Quarto quarto = buscar(id);
            validarNumeroUnico(numero, id);
            quarto.atualizar(numero, andar, capacidade);
            repository.salvar(quarto);
            return quarto;
        });
    }

    @Transactional
    public void excluir(long id) {
        alterar(() -> {
            Quarto quarto = buscar(id);
            if (quarto.ocupacaoAtual() > 0) {
                throw new ConflitoException("Não é possível excluir um quarto com internações ativas.");
            }
            repository.excluir(id);
            return null;
        });
    }

    @Transactional
    public Quarto registrarEntrada(long quartoId, long internacaoId) {
        return alterar(() -> {
            Quarto quarto = buscar(quartoId);
            if (repository.listar().stream().anyMatch(q -> q.getInternacoesAtivas().contains(internacaoId))) {
                throw new ConflitoException("Internação já está alocada em um quarto.");
            }
            quarto.alocarPaciente(internacaoId);
            repository.salvar(quarto);
            return quarto;
        });
    }

    @Transactional
    public Quarto registrarAlta(long quartoId, long internacaoId) {
        return alterar(() -> {
            Quarto quarto = buscar(quartoId);
            quarto.liberarQuarto(internacaoId);
            repository.salvar(quarto);
            return quarto;
        });
    }

    @Transactional
    public Quarto transferirOcupacao(long origemId, long destinoId, long internacaoId) {
        if (origemId == destinoId) {
            throw new ConflitoException("A internação já está neste quarto.");
        }
        return alterar(() -> {
            Quarto origem = buscar(origemId);
            Quarto destino = buscar(destinoId);
            destino.alocarPaciente(internacaoId);
            origem.liberarQuarto(internacaoId);
            repository.salvar(origem);
            repository.salvar(destino);
            return destino;
        });
    }

    <T> T alterar(Supplier<T> acao) {
        repository.bloquearAlteracoes();
        synchronized (this) {
            return acao.get();
        }
    }

    private void validarNumeroUnico(int numero, Long idAtual) {
        if (repository.listar().stream().anyMatch(q -> q.getNumero() == numero
                && (idAtual == null || q.getId() != idAtual))) {
            throw new ConflitoException("Já existe um quarto com esse número.");
        }
    }
}
