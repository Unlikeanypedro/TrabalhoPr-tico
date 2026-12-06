package com.example.application.repository;

import com.example.application.model.Paciente;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class PacienteRepositoryEmMemoria implements PacienteRepository {

    private final Map<Long, Paciente> pacientes = new LinkedHashMap<>();
    private long sequencia;

    @Override
    public synchronized long proximoId() {
        return ++sequencia;
    }

    @Override
    public synchronized List<Paciente> listar() {
        return new ArrayList<>(pacientes.values());
    }

    @Override
    public synchronized Optional<Paciente> buscarPorId(long id) {
        return Optional.ofNullable(pacientes.get(id));
    }

    @Override
    public synchronized Paciente salvar(Paciente paciente) {
        if (paciente.getId() <= 0) {
            paciente.setId(proximoId());
        }
        sequencia = Math.max(sequencia, paciente.getId());
        pacientes.put(paciente.getId(), paciente);
        return paciente;
    }

    @Override
    public synchronized void excluir(long id) {
        pacientes.remove(id);
    }
}