package com.example.application.repository;

import com.example.application.model.Consulta;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public interface ConsultaRepository {
    long proximoId();
    List<Consulta> listar();
    /** Consulta o instante exato quando fim é nulo, ou o intervalo [inicio, fim). */
    List<Consulta> listarNoHorario(LocalDateTime inicio, LocalDateTime fim);
    <T> T comAgendaBloqueada(Supplier<T> operacao);
    Optional<Consulta> buscarPorId(long id);
    void salvar(Consulta consulta);
    void excluir(long id);
}
