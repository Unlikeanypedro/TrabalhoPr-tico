package com.example.application.service;

import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.Cirurgia;
import com.example.application.model.CategoriaProfissional;
import com.example.application.model.Profissional;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.repository.CirurgiaRepository;
import com.example.application.repository.PacienteRepository;
import com.example.application.repository.ProfissionalRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

@Service
public class CirurgiaService {
    private final CirurgiaRepository repository;
    private final PacienteRepository pacientes;
    private final ProfissionalRepository profissionais;
    private final AgendaService agenda;

    public CirurgiaService(CirurgiaRepository repository, PacienteRepository pacientes,
            ProfissionalRepository profissionais, AgendaService agenda) {
        this.repository = repository;
        this.pacientes = pacientes;
        this.profissionais = profissionais;
        this.agenda = agenda;
    }

    public synchronized Cirurgia registrar(Long pacienteId, Long profissionalId, String sala,
            LocalDateTime inicio, LocalDateTime fim, String procedimento, String observacoes) {
        validarVinculos(pacienteId, profissionalId);
        return comAgenda(pacienteId, profissionalId, inicio, fim, () -> {
            Cirurgia cirurgia = new Cirurgia(repository.proximoId(), pacienteId, profissionalId, sala,
                inicio, fim, procedimento, observacoes);
            validarChoques(cirurgia);
            repository.salvar(cirurgia);
            return cirurgia;
        });
    }

    public synchronized Cirurgia atualizar(long id, Long pacienteId, Long profissionalId, String sala,
            LocalDateTime inicio, LocalDateTime fim, String procedimento, String observacoes) {
        validarVinculos(pacienteId, profissionalId);
        return comAgenda(pacienteId, profissionalId, inicio, fim, () -> {
            Cirurgia cirurgia = buscar(id);
            cirurgia.atualizar(pacienteId, profissionalId, sala, inicio, fim, procedimento, observacoes);
            validarChoques(cirurgia);
            repository.salvar(cirurgia);
            return cirurgia;
        });
    }

    public synchronized Cirurgia cancelar(long id) {
        Cirurgia cirurgia = buscar(id);
        cirurgia.cancelar();
        repository.salvar(cirurgia);
        return cirurgia;
    }

    public synchronized Cirurgia realizar(long id) {
        Cirurgia cirurgia = buscar(id);
        cirurgia.realizar();
        repository.salvar(cirurgia);
        return cirurgia;
    }

    public List<Cirurgia> listar(Long pacienteId, Long profissionalId, SituacaoCirurgia situacao,
            LocalDate data) {
        Predicate<Cirurgia> filtro = cirurgia ->
            (pacienteId == null || cirurgia.getPacienteId() == pacienteId)
            && (profissionalId == null || cirurgia.getProfissionalId() == profissionalId)
            && (situacao == null || cirurgia.getSituacao() == situacao)
            && (data == null || cirurgia.getInicio().toLocalDate().equals(data));
        return repository.listar().stream().filter(filtro)
            .sorted(Comparator.comparing(Cirurgia::getInicio).reversed()
                .thenComparing(Comparator.comparingLong(Cirurgia::getId).reversed()))
            .toList();
    }

    public Cirurgia buscar(long id) {
        if (id <= 0) throw new IllegalArgumentException("ID da cirurgia deve ser positivo.");
        return repository.buscarPorId(id)
            .orElseThrow(() -> new NaoEncontradoException("Cirurgia não encontrada."));
    }

    private <T> T comAgenda(Long pacienteId, Long profissionalId, LocalDateTime inicio,
            LocalDateTime fim, Supplier<T> operacao) {
        return agenda.reservarCirurgia(pacienteId, profissionalId, inicio, fim, operacao);
    }

    private void validarChoques(Cirurgia cirurgia) {
        for (Cirurgia outra : repository.listar()) {
            if (outra.getId() == cirurgia.getId() || outra.getSituacao() == SituacaoCirurgia.CANCELADA) {
                continue;
            }
            boolean sobrepoe = cirurgia.getInicio().isBefore(outra.getFim())
                && outra.getInicio().isBefore(cirurgia.getFim());
            if (!sobrepoe) {
                continue;
            }
            if (cirurgia.getSala().equalsIgnoreCase(outra.getSala())) {
                throw new ConflitoException("A sala já está ocupada nesse período.");
            }
            if (cirurgia.getPacienteId() == outra.getPacienteId()) {
                throw new ConflitoException("O paciente já possui cirurgia nesse período.");
            }
            if (cirurgia.getProfissionalId() == outra.getProfissionalId()) {
                throw new ConflitoException("O cirurgião já possui cirurgia nesse período.");
            }
        }
    }

    private void validarVinculos(Long pacienteId, Long profissionalId) {
        if (pacienteId == null || pacienteId <= 0) {
            throw new IllegalArgumentException("ID do paciente deve ser positivo.");
        }
        if (profissionalId == null || profissionalId <= 0) {
            throw new IllegalArgumentException("ID do cirurgião deve ser positivo.");
        }
        if (pacientes.buscarPorId(pacienteId).isEmpty()) {
            throw new NaoEncontradoException("Paciente não encontrado.");
        }
        Profissional profissional = profissionais.buscarPorId(profissionalId)
            .orElseThrow(() -> new NaoEncontradoException("Profissional não encontrado."));
        if (profissional.getCategoria() != CategoriaProfissional.CIRURGIAO) {
            throw new ConflitoException("Somente cirurgiões podem ser responsáveis por cirurgias.");
        }
    }
}
