package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.exception.AtendimentoIndisponivelException;
import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.Cirurgia;
import com.example.application.model.ClinicoGeral;
import com.example.application.model.Consulta;
import com.example.application.model.Cirurgiao;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.Paciente;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.TipoConsulta;
import com.example.application.repository.CirurgiaRepositoryEmMemoria;
import com.example.application.repository.ConsultaRepositoryEmMemoria;
import com.example.application.repository.PacienteRepositoryEmMemoria;
import com.example.application.repository.ProfissionalRepositoryEmMemoria;
import com.example.application.service.AgendaCirurgicaRepositorio;
import com.example.application.service.AgendaService;
import com.example.application.service.CirurgiaService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CirurgiaServiceTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 10, 12, 8, 0);
    private static final LocalDateTime FIM = INICIO.plusHours(2);

    private PacienteRepositoryEmMemoria pacientes;
    private ProfissionalRepositoryEmMemoria profissionais;
    private ConsultaRepositoryEmMemoria consultas;
    private CirurgiaRepositoryEmMemoria repositorio;
    private CirurgiaService service;

    @BeforeEach
    void preparar() {
        pacientes = new PacienteRepositoryEmMemoria();
        profissionais = new ProfissionalRepositoryEmMemoria();
        consultas = new ConsultaRepositoryEmMemoria();
        repositorio = new CirurgiaRepositoryEmMemoria();
        var agenda = new AgendaService(consultas, List.of(new AgendaCirurgicaRepositorio(repositorio)));
        service = new CirurgiaService(repositorio, pacientes, profissionais, agenda);

        pacientes.salvar(paciente(1, "Ana Souza"));
        pacientes.salvar(paciente(2, "Carlos Lima"));
        profissionais.salvar(new Cirurgiao(10, "Dr. Sérgio", "CRM-10", "31999999999",
            "sergio@exemplo.com", "Cirurgia Geral", "Abdominal"));
        profissionais.salvar(new Cirurgiao(12, "Dra. Renata", "CRM-12", "31988888888",
            "renata@exemplo.com", "Cirurgia Geral", "Pélvica"));
        profissionais.salvar(new ClinicoGeral(11, "Dra. Paula", "CRM-11", "31977777777",
            "paula@exemplo.com"));
    }

    private static Paciente paciente(long id, String nome) {
        Paciente paciente = new Paciente();
        paciente.setId(id);
        paciente.setNome(nome);
        return paciente;
    }

    @Test
    void agendaListaEBuscaCirurgias() {
        Cirurgia cirurgia = service.registrar(1L, 10L, "Sala 1", INICIO, FIM,
            "Apendicectomia", "Jejum");

        assertTrue(cirurgia.getId() > 0);
        assertEquals(SituacaoCirurgia.AGENDADA, cirurgia.getSituacao());
        assertEquals("Sala 1", service.buscar(cirurgia.getId()).getSala());
        assertEquals(1, service.listar(null, null, null, null).size());
        assertEquals(1, service.listar(1L, null, null, INICIO.toLocalDate()).size());
        assertTrue(service.listar(2L, null, null, null).isEmpty());
        assertEquals(1, service.listar(null, null, SituacaoCirurgia.AGENDADA,
            INICIO.toLocalDate()).size());
        assertTrue(service.listar(null, null, null, LocalDate.of(2026, 10, 13)).isEmpty());
    }

    @Test
    void validaDadosVinculosECategoriaDoCirurgiao() {
        assertThrows(IllegalArgumentException.class, () ->
            service.registrar(1L, 10L, "Sala 1", FIM, INICIO, "Procedimento", null));
        assertThrows(IllegalArgumentException.class, () ->
            service.registrar(1L, 10L, " ", INICIO, FIM, "Procedimento", null));
        assertThrows(IllegalArgumentException.class, () ->
            service.registrar(1L, 10L, "Sala 1", INICIO, FIM, " ", null));
        assertThrows(IllegalArgumentException.class, () ->
            service.registrar(null, 10L, "Sala 1", INICIO, FIM, "Procedimento", null));
        assertThrows(NaoEncontradoException.class, () ->
            service.registrar(99L, 10L, "Sala 1", INICIO, FIM, "Procedimento", null));
        assertThrows(NaoEncontradoException.class, () ->
            service.registrar(1L, 99L, "Sala 1", INICIO, FIM, "Procedimento", null));
        assertThrows(ConflitoException.class, () ->
            service.registrar(1L, 11L, "Sala 1", INICIO, FIM, "Procedimento", null));
        assertTrue(service.listar(null, null, null, null).isEmpty());
    }

    @Test
    void impedeChoqueDeSalaPacienteEProfissional() {
        service.registrar(1L, 10L, "Sala 1", INICIO, FIM, "Apendicectomia", null);

        var sala = assertThrows(ConflitoException.class, () ->
            service.registrar(2L, 12L, "Sala 1", INICIO.plusMinutes(30), FIM, "Outro", null));
        assertTrue(sala.getMessage().contains("sala"));

        var paciente = assertThrows(ConflitoException.class, () ->
            service.registrar(1L, 12L, "Sala 2", INICIO, FIM, "Outro", null));
        assertTrue(paciente.getMessage().contains("paciente"));

        var cirurgiao = assertThrows(ConflitoException.class, () ->
            service.registrar(2L, 10L, "Sala 2", INICIO, FIM, "Outro", null));
        assertTrue(cirurgiao.getMessage().contains("cirurgião"));

        assertDoesNotThrow(() -> service.registrar(2L, 12L, "Sala 2", FIM, FIM.plusHours(1),
            "Sem sobreposição", null));
        assertEquals(2, service.listar(null, null, null, null).size());
    }

    @Test
    void consultaNoPeriodoImpedeCirurgia() {
        consultas.salvar(Consulta.restaurar(consultas.proximoId(), INICIO.plusMinutes(30),
            1L, new MedicoConsulta(10, "Cirurgia Geral"), "Avaliação", TipoConsulta.ROTINA,
            null, null, SituacaoConsulta.AGENDADA, ""));

        assertThrows(AtendimentoIndisponivelException.class, () ->
            service.registrar(1L, 10L, "Sala 1", INICIO, FIM, "Apendicectomia", null));
        assertThrows(AtendimentoIndisponivelException.class, () ->
            service.registrar(2L, 10L, "Sala 1", INICIO, FIM, "Apendicectomia", null));
        assertTrue(service.listar(null, null, null, null).isEmpty());
    }

    @Test
    void cancelarERealizarRespeitamTransicoes() {
        long cancelada = service.registrar(1L, 10L, "Sala 1", INICIO, FIM, "A", null).getId();
        assertEquals(SituacaoCirurgia.CANCELADA, service.cancelar(cancelada).getSituacao());
        assertThrows(ConflitoException.class, () -> service.cancelar(cancelada));
        assertThrows(ConflitoException.class, () -> service.realizar(cancelada));
        assertThrows(ConflitoException.class, () -> service.atualizar(cancelada, 1L, 10L,
            "Sala 1", INICIO, FIM, "B", null));

        long realizada = service.registrar(2L, 10L, "Sala 2", INICIO, FIM, "B", null).getId();
        assertEquals(SituacaoCirurgia.REALIZADA, service.realizar(realizada).getSituacao());
        assertThrows(ConflitoException.class, () -> service.cancelar(realizada));
        assertThrows(ConflitoException.class, () -> service.realizar(realizada));

        assertThrows(NaoEncontradoException.class, () -> service.buscar(999));
        assertThrows(IllegalArgumentException.class, () -> service.buscar(0));
    }

    @Test
    void atualizacaoIgnoraAPropriaCirurgiaEExigeSituacaoAgendada() {
        long id = service.registrar(1L, 10L, "Sala 1", INICIO, FIM, "Apendicectomia", null).getId();

        var atualizada = service.atualizar(id, 2L, 12L, "Sala 2", INICIO, FIM,
            "Colecistectomia", "Nova observação");
        assertEquals(2L, atualizada.getPacienteId());
        assertEquals(12L, atualizada.getProfissionalId());
        assertEquals("Sala 2", atualizada.getSala());
        assertEquals("Nova observação", atualizada.getObservacoes());

        service.realizar(id);
        assertThrows(ConflitoException.class, () -> service.atualizar(id, 1L, 10L, "Sala 1",
            INICIO, FIM, "Outra", null));
    }
}
