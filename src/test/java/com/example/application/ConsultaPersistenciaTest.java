package com.example.application;

import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.AtendimentoEmergencia;
import com.example.application.model.ConsultaEspecializada;
import com.example.application.model.ConsultaRotina;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.PrioridadeAtendimento;
import com.example.application.model.SituacaoConsulta;
import com.example.application.repository.ReferenciasConsultaEmMemoria;
import com.example.application.service.ConsultaService;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.*;

class ConsultaPersistenciaTest {
    @TempDir Path pasta;

    @Test void recuperaModalidadesEHistoricoDepoisDeReiniciar() {
        var horario = LocalDateTime.of(2026, 11, 20, 10, 30, 15, 123_456_000);
        long rotinaId;
        long especializadaId;
        long emergenciaId;
        long excluidaId;
        try (var app = iniciar()) {
            var referencias = app.getBean(ReferenciasConsultaEmMemoria.class);
            referencias.registrarPaciente(10);
            referencias.registrarPaciente(20);
            referencias.registrarMedico(new MedicoConsulta(1, null));
            referencias.registrarMedico(new MedicoConsulta(2, "Cardiologia"));
            var consultas = app.getBean(ConsultaService.class);

            rotinaId = consultas.agendarRotina(horario, 10, 1, "Avaliação").getId();
            consultas.alterarSituacao(rotinaId, SituacaoConsulta.CONFIRMADA);
            consultas.atualizar(rotinaId, horario.plusDays(1), 20, 2, "Retorno");
            especializadaId = consultas.agendarEspecializada(horario, 10, 2, "Avaliação cardíaca", "Cardiologia").getId();
            consultas.alterarSituacao(especializadaId, SituacaoConsulta.EM_ATENDIMENTO);
            consultas.registrarObservacoes(especializadaId, "Paciente estável");
            consultas.alterarSituacao(especializadaId, SituacaoConsulta.CONCLUIDA);
            emergenciaId = consultas.registrarEmergencia(horario.plusHours(1), 10, 1, "Dor aguda", PrioridadeAtendimento.CRITICA).getId();
            consultas.alterarSituacao(emergenciaId, SituacaoConsulta.EM_ATENDIMENTO);
            consultas.registrarObservacoes(emergenciaId, "Encaminhado para avaliação");
            consultas.alterarSituacao(emergenciaId, SituacaoConsulta.CANCELADA);
            excluidaId = consultas.agendarRotina(horario.plusHours(2), 10, 1, "Triagem").getId();
            consultas.excluir(excluidaId);
        }
        try (var app = iniciar()) {
            var consultas = app.getBean(ConsultaService.class);

            var rotina = assertInstanceOf(ConsultaRotina.class, consultas.buscar(rotinaId));
            assertEquals(horario.plusDays(1), rotina.getDataHora());
            assertEquals(20, rotina.getPacienteId());
            assertEquals(new MedicoConsulta(2, "Cardiologia"), rotina.getMedico());
            assertEquals("Retorno", rotina.getMotivo());
            assertEquals(SituacaoConsulta.CONFIRMADA, rotina.getSituacao());
            assertEquals("", rotina.getObservacoes());

            var especializada = assertInstanceOf(ConsultaEspecializada.class, consultas.buscar(especializadaId));
            assertEquals("Cardiologia", especializada.getEspecialidade());
            assertEquals(SituacaoConsulta.CONCLUIDA, especializada.getSituacao());
            assertEquals("Paciente estável", especializada.getObservacoes());
            assertThrows(ConflitoException.class, () -> consultas.excluir(especializadaId));

            var emergencia = assertInstanceOf(AtendimentoEmergencia.class, consultas.buscar(emergenciaId));
            assertEquals(PrioridadeAtendimento.CRITICA, emergencia.getPrioridade());
            assertEquals(SituacaoConsulta.CANCELADA, emergencia.getSituacao());
            assertEquals("Encaminhado para avaliação", emergencia.getObservacoes());
            assertThrows(NaoEncontradoException.class, () -> consultas.buscar(excluidaId));
            assertEquals(3, consultas.listar(null, null, null, null).size());

            var referencias = app.getBean(ReferenciasConsultaEmMemoria.class);
            referencias.registrarPaciente(10);
            referencias.registrarMedico(new MedicoConsulta(1, null));
            assertTrue(consultas.agendarRotina(horario.plusDays(2), 10, 1, "Novo retorno").getId() > excluidaId);
        }
    }

    private ConfigurableApplicationContext iniciar() {
        return new SpringApplicationBuilder(DemoApplication.class).web(WebApplicationType.NONE).run(
            "--spring.datasource.url=jdbc:h2:file:" + pasta.resolve("consultas") + ";MODE=PostgreSQL",
            "--spring.main.banner-mode=off");
    }
}
