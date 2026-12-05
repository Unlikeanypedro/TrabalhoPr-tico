package com.example.application.repository;

import com.example.application.model.Cirurgia;
import java.util.List;
import java.util.Optional;

public interface CirurgiaRepository {
    long proximoId();
    List<Cirurgia> listar();
    Optional<Cirurgia> buscarPorId(long id);
    void salvar(Cirurgia cirurgia);
}
