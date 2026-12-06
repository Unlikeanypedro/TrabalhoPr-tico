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
class PainelViewTest {
    @LocalServerPort int porta;
    private final HttpClient cliente = HttpClient.newHttpClient();

    private HttpResponse<String> enviar(String caminho) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
            .GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void painelMostraIndicadoresEModulosSemDadosFicticios() throws Exception {
        for (String caminho : new String[]{"/", "/index.html"}) {
            var pagina = enviar(caminho);
            assertEquals(200, pagina.statusCode(), caminho);
            String html = pagina.body();
            assertTrue(html.contains("<title>Painel</title>"));
            assertTrue(html.contains("Painel do hospital"));
            assertTrue(html.contains("class=\"cartoes\""));
            assertTrue(html.contains("Pacientes cadastrados"));
            assertTrue(html.contains("Consultas hoje"));
            assertTrue(html.contains("Internações ativas"));
            assertTrue(html.contains("Taxa de ocupação dos leitos"));
            assertTrue(html.contains("href=\"/cirurgias.html\""));
            assertTrue(html.contains("href=\"/historico.html\""));
            assertFalse(html.contains("@Username"));
            assertFalse(html.contains("th:"));
        }
    }
}
