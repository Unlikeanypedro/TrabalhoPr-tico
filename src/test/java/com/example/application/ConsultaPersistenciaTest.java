package com.example.application;

import com.example.application.exception.AtendimentoIndisponivelException;
import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.AtendimentoEmergencia;
import com.example.application.model.ConsultaEspecializada;
import com.example.application.model.ConsultaRotina;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.PrioridadeAtendimento;
import com.example.application.model.SituacaoConsulta;
import com.example.application.repository.ReferenciasConsultaEmMemoria;
import com.example.application.service.AgendaCirurgica;
import com.example.application.service.AgendaService;
import com.example.application.service.ConsultaService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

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
        return iniciar(WebApplicationType.NONE);
    }

    @Test void telaEApiRecuperamConsultaConcluidaAposReiniciar() throws Exception {
        try (var cliente = HttpClient.newHttpClient()) {
            long pacienteId;
            long medicoId;
            String consulta;
            try (var app = iniciar(WebApplicationType.SERVLET)) {
                var mapper = app.getBean(ObjectMapper.class);
                var paciente = enviar(cliente, app, "POST", "/pacientes", "{\"nome\":\"Paciente de teste\"}", 201);
                var medico = enviar(cliente, app, "POST", "/profissionais", """
                    {"nome":"Clínica de teste","registroProfissional":"CRM 1","telefone":"31999999999",
                     "email":"medico@example.org","categoria":"CLINICO_GERAL"}
                    """, 201);
                pacienteId = mapper.readTree(paciente.body()).get("id").asLong();
                medicoId = mapper.readTree(medico.body()).get("id").asLong();
                var tela = enviar(cliente, app, "GET", "/consultas.html/nova", null, 200).body();
                assertTrue(tela.contains("Paciente de teste"));
                assertTrue(tela.contains("Clínica de teste"));
                assertTrue(tela.contains("data-metodo=\"POST\""));

                var criada = enviar(cliente, app, "POST", "/consultas", """
                    {"tipo":"ROTINA","dataHora":"2026-11-20T10:30:00","pacienteId":%d,"medicoId":%d,"motivo":"Retorno"}
                    """.formatted(pacienteId, medicoId), 201);
                consulta = criada.headers().firstValue("Location").orElseThrow();
                enviar(cliente, app, "PATCH", consulta + "/situacao", "{\"situacao\":\"EM_ATENDIMENTO\"}", 200);
                enviar(cliente, app, "PATCH", consulta + "/observacoes", "{\"observacoes\":\"Paciente estável\"}", 200);
                enviar(cliente, app, "PATCH", consulta + "/situacao", "{\"situacao\":\"CONCLUIDA\"}", 200);
            }
            try (var app = iniciar(WebApplicationType.SERVLET)) {
                var filtro = "?pacienteId=" + pacienteId + "&medicoId=" + medicoId
                    + "&tipo=ROTINA&situacao=CONCLUIDA&data=2026-11-20";
                var resposta = enviar(cliente, app, "GET", "/consultas" + filtro, null, 200);
                var fechadas = app.getBean(ObjectMapper.class).readTree(resposta.body());
                assertEquals(1, fechadas.size());
                var fechada = fechadas.get(0);
                assertEquals(consulta, "/consultas/" + fechada.get("id").asLong());
                assertEquals("Paciente estável", fechada.get("observacoes").asString());
                assertEquals("CONCLUIDA", fechada.get("situacao").asString());

                var lista = enviar(cliente, app, "GET", "/consultas.html" + filtro, null, 200).body();
                assertTrue(lista.contains("Exibindo 1 a 1 de 1 consultas"));
                var atendimento = consulta.replace("/consultas/", "/consultas.html/atendimento/");
                var detalhes = enviar(cliente, app, "GET", atendimento, null, 200).body();
                assertTrue(detalhes.contains("Paciente estável"));
                enviar(cliente, app, "DELETE", consulta, null, 409);
            }
        }
    }

    @Test void contratoCirurgicoConsultaOJdbcNosDoisSentidosEReverteFalha() {
        var inicio = LocalDateTime.of(2026, 11, 20, 10, 0);
        var fim = inicio.plusHours(1);
        try (var app = iniciar(WebApplicationType.NONE, AgendaCirurgicaTeste.class)) {
            var referencias = app.getBean(ReferenciasConsultaEmMemoria.class);
            referencias.registrarPaciente(10);
            referencias.registrarPaciente(20);
            referencias.registrarMedico(new MedicoConsulta(1, null));
            referencias.registrarMedico(new MedicoConsulta(2, null));
            var agenda = app.getBean(AgendaService.class);
            var consultas = app.getBean(ConsultaService.class);
            var jdbc = app.getBean(JdbcTemplate.class);
            jdbc.execute("""
                CREATE TABLE teste_reserva_cirurgica (
                    paciente_id BIGINT, profissional_id BIGINT, inicio TIMESTAMP, fim TIMESTAMP
                )
                """);
            consultas.agendarRotina(fim, 10, 1, "Retorno");
            assertThrows(AtendimentoIndisponivelException.class, () ->
                agenda.reservarCirurgia(20, 1, fim, fim.plusHours(1), () -> fail("Reserva em conflito")));
            assertThrows(IllegalStateException.class, () -> agenda.reservarCirurgia(10, 1, inicio, fim, () -> {
                jdbc.update("INSERT INTO teste_reserva_cirurgica VALUES (?, ?, ?, ?)", 10, 1, inicio, fim);
                throw new IllegalStateException("Falha simulada após gravar a reserva");
            }));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM teste_reserva_cirurgica", Integer.class));
            agenda.reservarCirurgia(10, 1, inicio, fim, () ->
                jdbc.update("INSERT INTO teste_reserva_cirurgica VALUES (?, ?, ?, ?)", 10, 1, inicio, fim));
            assertThrows(AtendimentoIndisponivelException.class, () -> consultas.agendarRotina(inicio, 10, 2, "Paciente"));
            assertThrows(AtendimentoIndisponivelException.class, () -> consultas.agendarRotina(inicio, 20, 1, "Profissional"));
            assertDoesNotThrow(() -> consultas.agendarRotina(inicio, 20, 2, "Sem conflito"));
        }
    }

    private ConfigurableApplicationContext iniciar(WebApplicationType tipo, Class<?>... configuracoes) {
        return new SpringApplicationBuilder(DemoApplication.class).sources(configuracoes).web(tipo).run(
            "--spring.datasource.url=jdbc:h2:file:" + pasta.resolve("consultas") + ";MODE=PostgreSQL",
            "--server.port=0", "--spring.main.banner-mode=off");
    }

    private HttpResponse<String> enviar(HttpClient cliente, ConfigurableApplicationContext app,
            String metodo, String caminho, String json, int status) throws Exception {
        int porta = ((WebServerApplicationContext) app).getWebServer().getPort();
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
            .header("Content-Type", "application/json")
            .method(metodo, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json))
            .build();
        var resposta = cliente.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(status, resposta.statusCode(), resposta.body());
        return resposta;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class AgendaCirurgicaTeste {
        @Bean AgendaCirurgica agendaCirurgica(JdbcTemplate jdbc) {
            return (pacienteId, profissionalId, horario) -> Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM teste_reserva_cirurgica
                    WHERE (paciente_id = ? OR profissional_id = ?) AND inicio <= ? AND ? < fim)
                """, Boolean.class, pacienteId, profissionalId, horario, horario));
        }
    }
}
