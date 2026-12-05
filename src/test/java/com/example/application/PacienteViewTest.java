package com.example.application;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PacienteViewTest {

    @LocalServerPort int porta;
    private final HttpClient cliente = HttpClient.newHttpClient();

    private HttpResponse<String> enviar(String caminho) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
            .GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void entregaTelaComFormularioTabelaEHistorico() throws Exception {
        var pagina = enviar("/pacientes.html");
        assertEquals(200, pagina.statusCode());
        String html = pagina.body();
        assertTrue(html.contains("<title>Pacientes</title>"));
        assertTrue(html.contains("id=\"formulario-filtro\""));
        assertTrue(html.contains("id=\"lista-pacientes\""));
        assertTrue(html.contains("id=\"historico-paciente\""));
        assertTrue(html.contains("id=\"mensagem\""));
        assertTrue(html.contains("id=\"formulario-paciente\""));
        for (String campo : new String[]{"nome", "cpf", "dataNascimento", "telefone", "email",
                "logradouro", "numero", "bairro", "cidade", "uf", "cep"}) {
            assertTrue(html.contains("name=\"" + campo + "\""), "campo ausente: " + campo);
        }
        assertTrue(html.contains("src=\"js/pacientes.js\""));
        assertFalse(html.contains("th:"));
    }

    @Test
    void scriptDaTelaUsaAApiDePacientes() throws Exception {
        var script = enviar("/js/pacientes.js");
        assertEquals(200, script.statusCode());
        assertTrue(script.headers().firstValue("Content-Type").orElseThrow().contains("javascript"));
        String js = script.body();
        assertTrue(js.contains("fetch('/pacientes'"));
        assertTrue(js.contains("'DELETE'"));
        assertTrue(js.contains("'PUT'"));
        assertTrue(js.contains("'POST'"));
        assertTrue(js.contains("'ordem'"));
        assertTrue(js.contains("/consultas"));
        assertTrue(js.contains("histórico") || js.contains("Histórico"));
    }

    @Test
    void menuECssSaoServidos() throws Exception {
        var painel = enviar("/index.html");
        assertEquals(200, painel.statusCode());
        assertTrue(painel.body().contains("href=\"/pacientes.html\""));
        assertEquals(200, enviar("/css/style.css").statusCode());
        assertEquals(200, enviar("/").statusCode());
    }
}
