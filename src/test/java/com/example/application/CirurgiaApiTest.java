package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.repository.ReferenciasConsultaEmMemoria;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CirurgiaApiTest {
    @LocalServerPort int porta;
    @Autowired ReferenciasConsultaEmMemoria referencias;
    private final HttpClient cliente = HttpClient.newHttpClient();

    private HttpResponse<String> enviar(String metodo, String caminho, String json) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
            .header("Content-Type", "application/json")
            .method(metodo, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json))
            .build(), HttpResponse.BodyHandlers.ofString());
    }

    private String criar(String caminho, String json) throws Exception {
        var resposta = enviar("POST", caminho, json);
        assertEquals(201, resposta.statusCode(), resposta.body());
        return resposta.headers().firstValue("Location").orElseThrow();
    }

    private static long id(String local) {
        return Long.parseLong(local.substring(local.lastIndexOf('/') + 1));
    }

    private static String profissional(String registro, String categoria, String especialidade, String area) {
        return "{\"nome\":\"Profissional " + registro + "\",\"registroProfissional\":\"" + registro + "\","
            + "\"telefone\":\"31999999999\",\"email\":\"medico@hospital.com\",\"categoria\":\"" + categoria + "\""
            + (especialidade == null ? "" : ",\"especialidade\":\"" + especialidade + "\"")
            + (area == null ? "" : ",\"areaCirurgica\":\"" + area + "\"") + "}";
    }

    private static String cirurgia(long paciente, long profissional, long sala, String inicio, String fim, String area) {
        return "{\"pacienteId\":" + paciente + ",\"profissionalId\":" + profissional + ",\"salaId\":" + sala
            + ",\"inicio\":\"" + inicio + "\",\"fim\":\"" + fim + "\",\"areaCirurgica\":\"" + area
            + "\",\"descricao\":\"Procedimento\"}";
    }

    @Test void agendaValidandoHabilitacaoSalaEConsultas() throws Exception {
        referencias.registrarPaciente(93001);
        referencias.registrarPaciente(93002);
        long cirurgiao = id(criar("/profissionais", profissional("CRM/MG API-CIR1", "CIRURGIAO", "Ortopedia", "Joelho")));
        long outro = id(criar("/profissionais", profissional("CRM/MG API-CIR2", "CIRURGIAO", "Ortopedia", "Joelho")));
        long clinico = id(criar("/profissionais", profissional("CRM/MG API-CLI1", "CLINICO_GERAL", null, null)));
        long sala1 = id(criar("/salas-cirurgicas", "{\"nome\":\"Sala API 1\"}"));
        long sala2 = id(criar("/salas-cirurgicas", "{\"nome\":\"Sala API 2\"}"));
        assertEquals(409, enviar("POST", "/salas-cirurgicas", "{\"nome\":\"sala api 1\"}").statusCode());
        assertEquals(400, enviar("POST", "/salas-cirurgicas", "{}").statusCode());

        String inicio = "2026-11-20T10:00:00";
        String fim = "2026-11-20T12:00:00";
        String local = criar("/cirurgias", cirurgia(93001, cirurgiao, sala1, inicio, fim, "Joelho"));
        assertTrue(enviar("GET", local, null).body().contains("AGENDADA"));

        assertEquals(409, enviar("POST", "/cirurgias", cirurgia(93002, outro, sala1, "2026-11-20T11:00:00", "2026-11-20T13:00:00", "Joelho")).statusCode());
        assertEquals(409, enviar("POST", "/cirurgias", cirurgia(93001, outro, sala2, "2026-11-20T11:00:00", "2026-11-20T13:00:00", "Joelho")).statusCode());
        assertEquals(400, enviar("POST", "/cirurgias", cirurgia(93002, clinico, sala2, inicio, fim, "Joelho")).statusCode());
        assertEquals(400, enviar("POST", "/cirurgias", cirurgia(93002, outro, sala2, inicio, fim, "Coração")).statusCode());
        assertEquals(400, enviar("POST", "/cirurgias", cirurgia(93002, outro, sala2, fim, inicio, "Joelho")).statusCode());
        assertEquals(404, enviar("POST", "/cirurgias", cirurgia(93002, outro, 999999, inicio, fim, "Joelho")).statusCode());
        assertEquals(404, enviar("POST", "/cirurgias", cirurgia(999999, outro, sala2, inicio, fim, "Joelho")).statusCode());
        assertEquals(400, enviar("POST", "/cirurgias", "{}").statusCode());
        assertEquals(400, enviar("POST", "/cirurgias", "{quebrado").statusCode());

        String consulta = "{\"tipo\":\"ROTINA\",\"dataHora\":\"%s\",\"pacienteId\":%d,\"medicoId\":%d,\"motivo\":\"Avaliação\"}";
        assertEquals(409, enviar("POST", "/consultas", consulta.formatted("2026-11-20T11:00:00", 93001, clinico)).statusCode());
        assertEquals(409, enviar("POST", "/consultas", consulta.formatted("2026-11-20T11:00:00", 93002, cirurgiao)).statusCode());
        var noFim = enviar("POST", "/consultas", consulta.formatted(fim, 93001, clinico));
        assertEquals(201, noFim.statusCode(), noFim.body());
        assertEquals(409, enviar("POST", "/cirurgias", cirurgia(93001, outro, sala2, "2026-11-20T11:30:00", "2026-11-20T12:30:00", "Joelho")).statusCode());

        assertEquals(409, enviar("DELETE", "/profissionais/" + cirurgiao, null).statusCode());
        assertEquals(409, enviar("DELETE", "/salas-cirurgicas/" + sala1, null).statusCode());
        assertTrue(enviar("GET", "/cirurgias?salaId=" + sala1 + "&situacao=AGENDADA", null).body().contains("\"pacienteId\":93001"));
        assertEquals(400, enviar("GET", "/cirurgias?situacao=INVALIDA", null).statusCode());

        var reagendada = enviar("PUT", local, "{\"profissionalId\":" + cirurgiao + ",\"salaId\":" + sala1
            + ",\"inicio\":\"2026-11-20T10:30:00\",\"fim\":\"2026-11-20T11:30:00\",\"areaCirurgica\":\"Joelho\",\"descricao\":\"Novo\"}");
        assertEquals(200, reagendada.statusCode(), reagendada.body());
        assertTrue(reagendada.body().contains("\"descricao\":\"Novo\""));

        assertEquals(200, enviar("PATCH", local + "/situacao", "{\"situacao\":\"CANCELADA\"}").statusCode());
        assertEquals(409, enviar("PATCH", local + "/situacao", "{\"situacao\":\"EM_ANDAMENTO\"}").statusCode());
        assertEquals(409, enviar("PUT", local, "{\"profissionalId\":" + cirurgiao + ",\"salaId\":" + sala1
            + ",\"inicio\":\"" + inicio + "\",\"fim\":\"" + fim + "\",\"areaCirurgica\":\"Joelho\",\"descricao\":\"X\"}").statusCode());
        assertEquals(400, enviar("PATCH", local + "/situacao", "{}").statusCode());
        assertEquals(404, enviar("GET", "/cirurgias/999999", null).statusCode());
        assertEquals(201, enviar("POST", "/cirurgias", cirurgia(93002, outro, sala1, inicio, fim, "Joelho")).statusCode());
        assertEquals(204, enviar("DELETE", "/salas-cirurgicas/" + sala2, null).statusCode());
    }
}
