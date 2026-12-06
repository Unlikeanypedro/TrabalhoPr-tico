package com.example.application.repository;

import com.example.application.model.SalaCirurgica;
import java.util.List;
import java.util.Optional;

public interface SalaCirurgicaRepository {
    long proximoId();
    List<SalaCirurgica> listar();
    Optional<SalaCirurgica> buscarPorId(long id);
    void salvar(SalaCirurgica sala);
    void excluir(long id);
}
