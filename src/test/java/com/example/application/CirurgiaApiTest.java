package com.example.application;

import com.example.application.model.Cirurgiao;
import com.example.application.model.ClinicoGeral;
import com.example.application.model.Paciente;
import com.example.application.repository.PacienteRepository;
import com.example.application.repository.ProfissionalRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CirurgiaApiTest {
    @LocalServerPort int porta;
    @Autowired PacienteRepository pacientes;
    @Autowired ProfissionalRepository profissionais;

    private final HttpClient cliente = HttpClient.newHttpClient();

    private HttpResponse<String> enviar(String metodo, String caminho, String json) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
            .header("Content-Type", "application/json")
            .method(metodo, json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json))
            .build(), HttpResponse.BodyHandlers.ofString());
    }

    private void prepararVinculos() {
        Paciente paciente = new Paciente();
        paciente.setId(950001);
        paciente.setNome("Paciente Cirurgia API");
        pacientes.salvar(paciente);
        profissionais.salvar(new Cirurgiao(950101, "Dr. Sérgio API", "CRM-950101",
            "31999999999", "sergio.api@exemplo.com", "Cirurgia Geral", "Abdominal"));
        profissionais.salvar(new ClinicoGeral(950102, "Dra. Paula API", "CRM-950102",
            "31988888888", "paula.api@exemplo.com"));
    }

    @Test
    void cicloCompletoDeAgendamentoAteCancelamento() throws Exception {
        prepararVinculos();
        String dados = """
            {"pacienteId":950001,"profissionalId":950101,"sala":"Sala API",
             "inicio":"2026-06-10T08:00:00","fim":"2026-06-10T09:30:00",
             "procedimento":"Procedimento API","observacoes":"Teste"}
            """;
        var criada = enviar("POST", "/cirurgias", dados);
        assertEquals(201, criada.statusCode(), criada.body());
        String local = criada.headers().firstValue("Location").orElseThrow();
        assertTrue(local.startsWith("/cirurgias/"));
        assertTrue(criada.body().contains("\"situacao\":\"AGENDADA\""));
        assertTrue(criada.body().contains("\"sala\":\"Sala API\""));

        assertEquals(200, enviar("GET", local, null).statusCode());
        assertTrue(enviar("GET", "/cirurgias?pacienteId=950001", null).body()
            .contains("\"procedimento\":\"Procedimento API\""));
        assertEquals(200, enviar("GET", "/cirurgias?data=2026-06-10", null).statusCode());
        assertEquals(200, enviar("GET", "/cirurgias?situacao=AGENDADA", null).statusCode());

        var atualizada = enviar("PUT", local, """
            {"pacienteId":950001,"profissionalId":950101,"sala":"Sala API 2",
             "inicio":"2026-06-10T08:00:00","fim":"2026-06-10T10:00:00",
             "procedimento":"Procedimento atualizado"}
            """);
        assertEquals(200, atualizada.statusCode(), atualizada.body());
        assertTrue(atualizada.body().contains("\"sala\":\"Sala API 2\""));

        var cancelada = enviar("PATCH", local + "/cancelar", null);
        assertEquals(200, cancelada.statusCode(), cancelada.body());
        assertTrue(cancelada.body().contains("\"situacao\":\"CANCELADA\""));
        assertEquals(409, enviar("PATCH", local + "/realizar", null).statusCode());
    }

    @Test
    void errosDeValidacaoEVinculosUsamOsStatusCorretos() throws Exception {
        prepararVinculos();
        assertEquals(400, enviar("POST", "/cirurgias", """
            {"pacienteId":950001,"profissionalId":950101,"sala":"Sala X",
             "inicio":"2026-06-11T09:00:00","fim":"2026-06-11T08:00:00","procedimento":"X"}
            """).statusCode());
        assertEquals(400, enviar("POST", "/cirurgias", "{\"sala\":\"Sala X\"}").statusCode());
        assertEquals(400, enviar("POST", "/cirurgias", "{quebrado").statusCode());
        assertEquals(409, enviar("POST", "/cirurgias", """
            {"pacienteId":950001,"profissionalId":950102,"sala":"Sala X",
             "inicio":"2026-06-11T09:00:00","fim":"2026-06-11T10:00:00","procedimento":"X"}
            """).statusCode());
        assertEquals(404, enviar("POST", "/cirurgias", """
            {"pacienteId":999999,"profissionalId":950101,"sala":"Sala X",
             "inicio":"2026-06-11T09:00:00","fim":"2026-06-11T10:00:00","procedimento":"X"}
            """).statusCode());
        assertEquals(404, enviar("GET", "/cirurgias/999999", null).statusCode());
        assertEquals(400, enviar("GET", "/cirurgias/abc", null).statusCode());
    }
}
