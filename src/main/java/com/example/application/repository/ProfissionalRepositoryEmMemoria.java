package com.example.application.repository;

import com.example.application.model.Encaminhamento;
import com.example.application.model.ProcedimentoProfissional;
import com.example.application.model.Profissional;
import java.util.*;

public class ProfissionalRepositoryEmMemoria implements ProfissionalRepository {
    private final Map<Long, Profissional> profissionais = new LinkedHashMap<>();
    private final Map<Long, List<Encaminhamento>> encaminhamentos = new HashMap<>();
    private final Map<Long, List<ProcedimentoProfissional>> procedimentos = new HashMap<>();
    private long sequencia;
    public synchronized long proximoId() { return ++sequencia; }
    public synchronized void salvar(Profissional profissional) { profissionais.put(profissional.getId(), profissional); }
    public synchronized Optional<Profissional> buscarPorId(long id) { return Optional.ofNullable(profissionais.get(id)); }
    public synchronized List<Profissional> listar() { return List.copyOf(profissionais.values()); }
    public synchronized void excluir(long id) { profissionais.remove(id); }

    public synchronized void salvarEncaminhamento(long profissionalId, Encaminhamento encaminhamento) {
        encaminhamentos.computeIfAbsent(profissionalId, chave -> new ArrayList<>()).add(encaminhamento);
    }

    public synchronized List<Encaminhamento> listarEncaminhamentos(long profissionalId) {
        return List.copyOf(encaminhamentos.getOrDefault(profissionalId, List.of()));
    }

    public synchronized void salvarProcedimento(long profissionalId, ProcedimentoProfissional procedimento) {
        procedimentos.computeIfAbsent(profissionalId, chave -> new ArrayList<>()).add(procedimento);
    }

    public synchronized List<ProcedimentoProfissional> listarProcedimentos(long profissionalId) {
        return List.copyOf(procedimentos.getOrDefault(profissionalId, List.of()));
    }
}
