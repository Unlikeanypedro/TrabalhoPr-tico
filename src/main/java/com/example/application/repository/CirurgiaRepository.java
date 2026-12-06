package com.example.application.repository;

import com.example.application.model.Cirurgia;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CirurgiaRepository {
    long proximoId();
    List<Cirurgia> listar();
    Optional<Cirurgia> buscarPorId(long id);
    void salvar(Cirurgia cirurgia);

    /** Reservas agendadas ou em andamento que se sobrepõem ao intervalo [inicio, fim). */
    List<Cirurgia> listarOcupandoIntervalo(LocalDateTime inicio, LocalDateTime fim);

    /** Há reserva agendada ou em andamento do paciente ou do profissional que contém o horário (fim exclusivo)? */
    boolean existeReservaNoHorario(long pacienteId, long profissionalId, LocalDateTime horario);

    boolean existePorSala(long salaId);
    boolean existePorProfissional(long profissionalId);
}
