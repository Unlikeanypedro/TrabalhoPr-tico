package com.example.application.repository;

import com.example.application.model.Paciente;
import java.util.List;
import java.util.Optional;

public interface PacienteRepository {
    long proximoId();
    List<Paciente> listar();
    Optional<Paciente> buscarPorId(long id);
    Paciente salvar(Paciente paciente);
    void excluir(long id);
}