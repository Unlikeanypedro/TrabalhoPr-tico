package com.example.application.repository;

import com.example.application.model.Consulta;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public class ConsultaRepositoryEmMemoria implements ConsultaRepository {

    private final Map<Long, Consulta> consultas = new HashMap<>();
    private long sequencia;

    public synchronized long proximoId() {
        return ++sequencia;
    }

    public synchronized List<Consulta> listar() {
        return consultas.values().stream().map(Consulta::copia).toList();
    }

    public synchronized List<Consulta> listarNoHorario(LocalDateTime inicio, LocalDateTime fim) {
        return consultas.values().stream().filter(consulta -> {
            var horario = consulta.getDataHora();
            return fim == null ? horario.equals(inicio) : !horario.isBefore(inicio) && horario.isBefore(fim);
        }).map(Consulta::copia).toList();
    }

    public synchronized <T> T comAgendaBloqueada(Supplier<T> operacao) {
        return operacao.get();
    }

    public synchronized Optional<Consulta> buscarPorId(long id) {
        return Optional.ofNullable(consultas.get(id)).map(Consulta::copia);
    }

    public synchronized void salvar(Consulta consulta) {
        consultas.put(consulta.getId(), consulta.copia());
        sequencia = Math.max(sequencia, consulta.getId());
    }

    public synchronized void excluir(long id) {
        consultas.remove(id);
    }
}
