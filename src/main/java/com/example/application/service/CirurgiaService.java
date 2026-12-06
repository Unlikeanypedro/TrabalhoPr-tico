package com.example.application.service;

import com.example.application.exception.AtendimentoIndisponivelException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.exception.ProfissionalIncompativelException;
import com.example.application.exception.SalaIndisponivelException;
import com.example.application.model.Cirurgia;
import com.example.application.model.Cirurgiao;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.repository.CirurgiaRepository;
import com.example.application.repository.ProfissionalRepository;
import com.example.application.repository.SalaCirurgicaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Agendamento de cirurgias. Toda gravação passa por AgendaService, que bloqueia a agenda
 * compartilhada com as consultas e verifica choques com elas:
 * criar e reagendar usam reservarCirurgia; mudanças de situação usam alterar.
 * A habilitação do profissional e a disponibilidade da sala são verificadas aqui.
 */
@Service
public class CirurgiaService {
    private static final Comparator<Cirurgia> ORDEM_CRONOLOGICA =
        Comparator.comparing(Cirurgia::getInicio).thenComparingLong(Cirurgia::getId);

    private final CirurgiaRepository repository;
    private final SalaCirurgicaRepository salas;
    private final ProfissionalRepository profissionais;
    private final ReferenciasConsulta referencias;
    private final AgendaService agenda;

    public CirurgiaService(CirurgiaRepository repository, SalaCirurgicaRepository salas,
            ProfissionalRepository profissionais, ReferenciasConsulta referencias, AgendaService agenda) {
        this.repository = repository;
        this.salas = salas;
        this.profissionais = profissionais;
        this.referencias = referencias;
        this.agenda = agenda;
    }

    public Cirurgia agendar(long pacienteId, long profissionalId, long salaId, LocalDateTime inicio,
            LocalDateTime fim, String areaCirurgica, String descricao) {
        var cirurgia = new Cirurgia(repository.proximoId(), pacienteId, profissionalId, salaId,
            inicio, fim, areaCirurgica, descricao);
        validarVinculos(pacienteId, profissionalId, salaId, cirurgia.getAreaCirurgica());
        return agenda.reservarCirurgia(pacienteId, profissionalId, cirurgia.getInicio(), cirurgia.getFim(), () -> {
            validarChoques(cirurgia);
            repository.salvar(cirurgia);
            return cirurgia;
        });
    }

    public Cirurgia reagendar(long id, long profissionalId, long salaId, LocalDateTime inicio,
            LocalDateTime fim, String areaCirurgica, String descricao) {
        long pacienteId = buscar(id).getPacienteId(); // o paciente nunca muda
        validarVinculos(pacienteId, profissionalId, salaId, areaCirurgica);
        return agenda.reservarCirurgia(pacienteId, profissionalId, inicio, fim, () -> {
            Cirurgia cirurgia = buscar(id); // leitura da reserva atual dentro da operação bloqueada
            cirurgia.reagendar(profissionalId, salaId, inicio, fim, areaCirurgica, descricao);
            validarChoques(cirurgia);
            repository.salvar(cirurgia);
            return cirurgia;
        });
    }

    public Cirurgia alterarSituacao(long id, SituacaoCirurgia situacao) {
        return agenda.alterar(() -> {
            Cirurgia cirurgia = buscar(id);
            cirurgia.alterarSituacao(situacao);
            repository.salvar(cirurgia);
            return cirurgia;
        });
    }

    public Cirurgia buscar(long id) {
        if (id <= 0) throw new IllegalArgumentException("ID da cirurgia deve ser positivo.");
        return repository.buscarPorId(id).orElseThrow(() -> new NaoEncontradoException("Cirurgia não encontrada."));
    }

    public List<Cirurgia> listar(LocalDate data, Long pacienteId, Long profissionalId, Long salaId,
            SituacaoCirurgia situacao) {
        return repository.listar().stream()
            .filter(c -> data == null || c.getInicio().toLocalDate().equals(data))
            .filter(c -> pacienteId == null || c.getPacienteId() == pacienteId)
            .filter(c -> profissionalId == null || c.getProfissionalId() == profissionalId)
            .filter(c -> salaId == null || c.getSalaId() == salaId)
            .filter(c -> situacao == null || c.getSituacao() == situacao)
            .sorted(ORDEM_CRONOLOGICA)
            .toList();
    }

    public List<Cirurgia> listar(Long pacienteId, Long profissionalId, SituacaoCirurgia situacao,
            LocalDate data) {
        return listar(data, pacienteId, profissionalId, null, situacao);
    }

    private void validarVinculos(long pacienteId, long profissionalId, long salaId, String areaCirurgica) {
        if (areaCirurgica == null || areaCirurgica.isBlank())
            throw new IllegalArgumentException("Área cirúrgica deve ser informada.");
        if (!referencias.pacienteExiste(pacienteId)) throw new NaoEncontradoException("Paciente não encontrado.");
        var profissional = profissionais.buscarPorId(profissionalId)
            .orElseThrow(() -> new NaoEncontradoException("Profissional não encontrado."));
        if (!(profissional instanceof Cirurgiao cirurgiao))
            throw new ProfissionalIncompativelException("Somente cirurgiões podem ser alocados em cirurgias.");
        if (!cirurgiao.habilitadoPara(areaCirurgica))
            throw new ProfissionalIncompativelException("O cirurgião não está habilitado para a área cirúrgica informada.");
        if (salas.buscarPorId(salaId).isEmpty()) throw new NaoEncontradoException("Sala cirúrgica não encontrada.");
    }

    /** Deve rodar dentro da operação bloqueada da agenda. Ignora a própria cirurgia. */
    private void validarChoques(Cirurgia cirurgia) {
        if (salas.buscarPorId(cirurgia.getSalaId()).isEmpty())
            throw new NaoEncontradoException("Sala cirúrgica não encontrada.");
        var concorrentes = repository.listarOcupandoIntervalo(cirurgia.getInicio(), cirurgia.getFim()).stream()
            .filter(outra -> outra.getId() != cirurgia.getId()).toList();
        if (concorrentes.stream().anyMatch(outra -> outra.getSalaId() == cirurgia.getSalaId()))
            throw new SalaIndisponivelException("A sala já está reservada nesse período.");
        if (concorrentes.stream().anyMatch(outra -> outra.getPacienteId() == cirurgia.getPacienteId()
                || outra.getProfissionalId() == cirurgia.getProfissionalId()))
            throw new AtendimentoIndisponivelException("O paciente ou o profissional já possui cirurgia nesse período.");
    }
}
