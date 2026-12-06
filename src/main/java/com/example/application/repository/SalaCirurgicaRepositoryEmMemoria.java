package com.example.application.repository;

import com.example.application.model.SalaCirurgica;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class SalaCirurgicaRepositoryEmMemoria implements SalaCirurgicaRepository {
    private final Map<Long, SalaCirurgica> salas = new LinkedHashMap<>();
    private long sequencia;

    public synchronized long proximoId() { return ++sequencia; }
    public synchronized List<SalaCirurgica> listar() { return salas.values().stream().map(SalaCirurgica::copia).toList(); }
    public synchronized Optional<SalaCirurgica> buscarPorId(long id) { return Optional.ofNullable(salas.get(id)).map(SalaCirurgica::copia); }
    public synchronized void salvar(SalaCirurgica sala) {
        salas.put(sala.getId(), sala.copia());
        sequencia = Math.max(sequencia, sala.getId());
    }
    public synchronized void excluir(long id) { salas.remove(id); }
}
