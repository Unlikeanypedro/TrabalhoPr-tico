package com.example.application.repository;

import com.example.application.model.Cirurgia;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repositório em memória usado apenas nos testes unitários. */
public class CirurgiaRepositoryEmMemoria implements CirurgiaRepository {
    private final Map<Long, Cirurgia> cirurgias = new LinkedHashMap<>();
    private long proximoId = 1;

    @Override
    public long proximoId() { return proximoId++; }

    @Override
    public List<Cirurgia> listar() {
        return cirurgias.values().stream().map(Cirurgia::copia).toList();
    }

    @Override
    public Optional<Cirurgia> buscarPorId(long id) {
        return Optional.ofNullable(cirurgias.get(id)).map(Cirurgia::copia);
    }

    @Override
    public void salvar(Cirurgia cirurgia) {
        cirurgias.put(cirurgia.getId(), cirurgia.copia());
    }
}
