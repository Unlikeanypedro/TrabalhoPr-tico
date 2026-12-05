package com.example.application;

import com.example.application.model.Consulta;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.Paciente;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.TipoConsulta;
import com.example.application.repository.ConsultaRepository;
import com.example.application.repository.PacienteRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PacienteApiTest {

    @LocalServerPort int porta;
    @Autowired PacienteRepository pacientes;
    @Autowired ConsultaRepository consultas;
    private final HttpClient cliente = HttpClient.newHttpClient();

    private HttpResponse<String> enviar(String metodo, String caminho, String json) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
            .header("Content-Type", "application/json")
            .method(metodo, json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json))
            .build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void cicloCompletoDeCrudEFiltros() throws Exception {
        String dados = """
            {"nome":"Mariana Alves Ribeiro","cpf":"390.533.447-05","dataNascimento":"1988-04-17",
             "telefone":"(31) 98888-1234","email":"mariana@exemplo.com","logradouro":"Rua das Flores",
             "numero":"120","bairro":"Centro","cidade":"Betim","uf":"MG","cep":"32500-000"}
            """;
        var criado = enviar("POST", "/pacientes", dados);
        assertEquals(201, criado.statusCode(), criado.body());
        assertTrue(criado.headers().firstValue("Location").orElseThrow().startsWith("/pacientes/"));
        assertTrue(criado.body().contains("\"nome\":\"Mariana Alves Ribeiro\""));
        assertTrue(criado.body().contains("\"cpf\":\"39053344705\""));
        assertEquals("application/json", criado.headers().firstValue("Content-Type").orElseThrow()
            .split(";")[0]);
        String local = criado.headers().firstValue("Location").orElseThrow();
        long id = Long.parseLong(local.substring(local.lastIndexOf('/') + 1));

        var encontrado = enviar("GET", local, null);
        assertEquals(200, encontrado.statusCode());
        assertTrue(encontrado.body().contains("\"cidade\":\"Betim\""));
        assertTrue(encontrado.body().contains("\"cep\":\"32500-000\""));

        assertTrue(enviar("GET", "/pacientes?nome=mariana", null).body().contains("\"id\":" + id));
        assertTrue(enviar("GET", "/pacientes?cpf=390.533.447-05", null).body().contains("\"id\":" + id));
        assertTrue(enviar("GET", "/pacientes?cidade=betim&ordem=nome-desc", null)
            .body().contains("\"id\":" + id));
        assertEquals(200, enviar("GET", "/pacientes?ordem=recentes", null).statusCode());

        assertEquals(409, enviar("POST", "/pacientes",
            "{\"nome\":\"Outra Pessoa\",\"cpf\":\"39053344705\"}").statusCode());
        assertTrue(enviar("POST", "/pacientes",
            "{\"nome\":\"Outra Pessoa\",\"cpf\":\"39053344705\"}").body().contains("mensagem"));
        assertEquals(400, enviar("POST", "/pacientes", "{\"cpf\":\"11144477735\"}").statusCode());
        assertEquals(400, enviar("POST", "/pacientes", "{\"nome\":\"Ana\",\"cpf\":\"123\"}").statusCode());
        assertEquals(400, enviar("POST", "/pacientes", "{\"nome\":\"Ana\",\"cpf\":\"abc\"}").statusCode());
        assertEquals(400, enviar("POST", "/pacientes", "{\"nome\":\"Ana\",\"dataNascimento\":\"17/04/1988\"}")
            .statusCode());
        assertEquals(400, enviar("POST", "/pacientes", "{quebrado").statusCode());
        assertEquals(400, enviar("GET", "/pacientes/abc", null).statusCode());
        assertEquals(400, enviar("GET", "/pacientes?ordem=invalida", null).statusCode());
        assertEquals("[]", enviar("GET", "/pacientes?nome=NinguemComEsseNome", null).body());

        String atualizacao = """
            {"nome":"Mariana Alves","cpf":"390.533.447-05","cidade":"Contagem","uf":"MG",
             "email":"mariana.nova@exemplo.com"}
            """;
        var atualizado = enviar("PUT", local, atualizacao);
        assertEquals(200, atualizado.statusCode(), atualizado.body());
        assertTrue(atualizado.body().contains("\"nome\":\"Mariana Alves\""));
        assertTrue(atualizado.body().contains("\"cidade\":\"Contagem\""));
        assertTrue(enviar("GET", local, null).body().contains("\"email\":\"mariana.nova@exemplo.com\""));

        assertEquals(404, enviar("GET", "/pacientes/99999999", null).statusCode());
        assertEquals(404, enviar("PUT", "/pacientes/99999999", atualizacao).statusCode());
        assertEquals(404, enviar("DELETE", "/pacientes/99999999", null).statusCode());

        assertEquals(204, enviar("DELETE", local, null).statusCode());
        assertEquals(404, enviar("GET", local, null).statusCode());
        assertEquals(404, enviar("DELETE", local, null).statusCode());
    }

    @Test
    void historicoDoPacienteUsaAsConsultasRegistradas() throws Exception {
        Paciente paciente = new Paciente();
        paciente.setNome("Histórico Teste");
        paciente.setCpf("86288316055");
        paciente.setId(pacientes.proximoId());
        pacientes.salvar(paciente);

        consultas.salvar(Consulta.restaurar(consultas.proximoId(),
            LocalDateTime.of(2026, 11, 20, 9, 30), paciente.getId(),
            new MedicoConsulta(1, null), "Avaliação inicial", TipoConsulta.ROTINA,
            null, null, SituacaoConsulta.CONCLUIDA, "Paciente estável"));
        consultas.salvar(Consulta.restaurar(consultas.proximoId(),
            LocalDateTime.of(2026, 11, 25, 15, 0), paciente.getId(),
            new MedicoConsulta(1, null), "Retorno", TipoConsulta.ROTINA,
            null, null, SituacaoConsulta.AGENDADA, ""));

        var historico = enviar("GET", "/pacientes/" + paciente.getId() + "/consultas", null);
        assertEquals(200, historico.statusCode());
        assertTrue(historico.body().contains("Retorno"));
        assertTrue(historico.body().contains("Avaliação inicial"));
        assertTrue(historico.body().contains("\"situacao\":\"CONCLUIDA\""));
        assertTrue(historico.body().indexOf("Retorno") < historico.body().indexOf("Avaliação inicial"));
        assertEquals(404, enviar("GET", "/pacientes/99999999/consultas", null).statusCode());
    }

    @Test
    void pacienteComConsultaNaoPodeSerExcluido() throws Exception {
        var criado = enviar("POST", "/pacientes",
            "{\"nome\":\"Paciente Vinculado\",\"cpf\":\"52998224725\"}");
        assertEquals(201, criado.statusCode(), criado.body());
        String local = criado.headers().firstValue("Location").orElseThrow();
        long id = Long.parseLong(local.substring(local.lastIndexOf('/') + 1));

        consultas.salvar(Consulta.restaurar(consultas.proximoId(),
            LocalDateTime.of(2026, 12, 1, 8, 0), id, new MedicoConsulta(1, null),
            "Consulta vinculada", TipoConsulta.ROTINA, null, null,
            SituacaoConsulta.AGENDADA, ""));

        var exclusao = enviar("DELETE", local, null);
        assertEquals(409, exclusao.statusCode());
        assertTrue(exclusao.body().contains("não pode ser excluído"));
        assertEquals(200, enviar("GET", local, null).statusCode());
    }
}
