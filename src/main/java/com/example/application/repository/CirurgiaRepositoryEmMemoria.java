package com.example.application.repository;

import com.example.application.model.Cirurgia;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class CirurgiaRepositoryEmMemoria implements CirurgiaRepository {
    private final Map<Long, Cirurgia> cirurgias = new LinkedHashMap<>();
    private long sequencia;

    public synchronized long proximoId() { return ++sequencia; }

    public synchronized List<Cirurgia> listar() {
        return cirurgias.values().stream().map(Cirurgia::copia).toList();
    }

    public synchronized Optional<Cirurgia> buscarPorId(long id) {
        return Optional.ofNullable(cirurgias.get(id)).map(Cirurgia::copia);
    }

    public synchronized void salvar(Cirurgia cirurgia) {
        cirurgias.put(cirurgia.getId(), cirurgia.copia());
        sequencia = Math.max(sequencia, cirurgia.getId());
    }

    public synchronized List<Cirurgia> listarOcupandoIntervalo(LocalDateTime inicio, LocalDateTime fim) {
        return cirurgias.values().stream()
            .filter(c -> c.ocupaAgenda() && c.sobrepoe(inicio, fim))
            .map(Cirurgia::copia).toList();
    }

    public synchronized boolean existeReservaNoHorario(long pacienteId, long profissionalId, LocalDateTime horario) {
        return cirurgias.values().stream().anyMatch(c -> c.ocupaAgenda()
            && (c.getPacienteId() == pacienteId || c.getProfissionalId() == profissionalId)
            && !horario.isBefore(c.getInicio()) && horario.isBefore(c.getFim()));
    }

    public synchronized boolean existePorSala(long salaId) {
        return cirurgias.values().stream().anyMatch(c -> c.getSalaId() == salaId);
    }

    public synchronized boolean existePorProfissional(long profissionalId) {
        return cirurgias.values().stream().anyMatch(c -> c.getProfissionalId() == profissionalId);
    }
}
