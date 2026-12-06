package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.model.Cirurgiao;
import com.example.application.model.ClinicoGeral;
import com.example.application.model.Paciente;
import com.example.application.model.PrioridadeAtendimento;
import com.example.application.model.SituacaoConsulta;
import com.example.application.repository.PacienteRepository;
import com.example.application.repository.ProfissionalRepository;
import com.example.application.service.CirurgiaService;
import com.example.application.service.ConsultaService;
import com.example.application.service.QuartoService;
import com.example.application.service.SalaCirurgicaService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IndicadorApiTest {
    @LocalServerPort int porta;
    @Autowired PacienteRepository pacientes;
    @Autowired ProfissionalRepository profissionais;
    @Autowired ConsultaService consultas;
    @Autowired CirurgiaService cirurgias;
    @Autowired SalaCirurgicaService salas;
    @Autowired QuartoService quartos;
    @Autowired ObjectMapper mapper;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() {
        for (long id : new long[]{960001, 960002}) {
            Paciente paciente = new Paciente();
            paciente.setId(id);
            paciente.setNome("Paciente Indicador " + id);
            pacientes.salvar(paciente);
        }
        profissionais.salvar(new ClinicoGeral(960101, "Dra. Indicadora", "CRM-960101", "31999999999",
            "indicadora@exemplo.com"));
        profissionais.salvar(new Cirurgiao(960102, "Dr. Indicador", "CRM-960102", "31988888888",
            "indicador@exemplo.com", "Cirurgia Geral", "Abdominal"));
    }

    private HttpResponse<String> enviar(String caminho) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode indicadores(String consulta) throws Exception {
        var resposta = enviar("/indicadores" + consulta);
        assertEquals(200, resposta.statusCode(), resposta.body());
        return mapper.readTree(resposta.body());
    }

    private void cadastrarAtendimentos(int ano) {
        var rotina = consultas.agendarRotina(LocalDateTime.of(ano, 3, 1, 10, 0), 960001, 960101, "Avaliação");
        consultas.alterarSituacao(rotina.getId(), SituacaoConsulta.EM_ATENDIMENTO);
        consultas.alterarSituacao(rotina.getId(), SituacaoConsulta.CONCLUIDA);
        consultas.registrarEmergencia(LocalDateTime.of(ano, 3, 2, 10, 0), 960002, 960101, "Dor",
            PrioridadeAtendimento.ALTA);
        var cancelada = consultas.agendarRotina(LocalDateTime.of(ano, 3, 4, 10, 0), 960002, 960101, "Retorno");
        consultas.alterarSituacao(cancelada.getId(), SituacaoConsulta.CANCELADA);
        long salaId = salas.criar("Sala Indicador " + ano).getId();
        cirurgias.agendar(960001L, 960102L, salaId, LocalDateTime.of(ano, 3, 3, 8, 0),
            LocalDateTime.of(ano, 3, 3, 10, 0), "Abdominal", "Apendicectomia");
    }

    @Test
    void apiRetornaOsIndicadoresDoPeriodo() throws Exception {
        cadastrarAtendimentos(2033);
        JsonNode marco = indicadores("?inicio=2033-03-01&fim=2033-03-31");
        assertEquals("2033-03-01", marco.get("inicio").asString());
        assertEquals(1, marco.get("consultasRealizadas").asLong());
        JsonNode modalidades = marco.get("atendimentosPorModalidade");
        assertEquals(1, modalidades.get("Rotina").asLong());
        assertEquals(0, modalidades.get("Especializada").asLong());
        assertEquals(1, modalidades.get("Emergência").asLong());
        assertEquals(1, modalidades.get("Cirurgia").asLong());
        JsonNode porProfissional = marco.get("atendimentosPorProfissional");
        assertEquals(2, porProfissional.size());
        assertEquals(960101, porProfissional.get(0).get("profissionalId").asLong());
        assertEquals("Dra. Indicadora", porProfissional.get(0).get("nome").asString());
        assertEquals(2, porProfissional.get(0).get("quantidade").asLong());
        assertEquals("Dr. Indicador", porProfissional.get(1).get("nome").asString());
        assertEquals(1, porProfissional.get(1).get("quantidade").asLong());

        JsonNode umDia = indicadores("?inicio=2033-03-02&fim=2033-03-02");
        assertEquals(0, umDia.get("consultasRealizadas").asLong());
        assertEquals(1, umDia.get("atendimentosPorModalidade").get("Emergência").asLong());
        assertEquals(0, umDia.get("atendimentosPorModalidade").get("Cirurgia").asLong());
    }

    @Test
    void apiContaQuartosDisponiveisEOcupados() throws Exception {
        JsonNode antes = indicadores("");
        var quarto = quartos.criar(9601, 9, 1);
        JsonNode comQuartoNovo = indicadores("");
        assertEquals(antes.get("quartosDisponiveis").asLong() + 1, comQuartoNovo.get("quartosDisponiveis").asLong());
        assertEquals(antes.get("quartosOcupados").asLong(), comQuartoNovo.get("quartosOcupados").asLong());

        quartos.registrarEntrada(quarto.getId(), 960999);
        JsonNode lotado = indicadores("");
        assertEquals(antes.get("quartosDisponiveis").asLong(), lotado.get("quartosDisponiveis").asLong());
        assertEquals(antes.get("quartosOcupados").asLong() + 1, lotado.get("quartosOcupados").asLong());

        quartos.registrarAlta(quarto.getId(), 960999);
        quartos.excluir(quarto.getId());
    }

    @Test
    void apiRecusaPeriodoInvalido() throws Exception {
        var invertido = enviar("/indicadores?inicio=2033-03-10&fim=2033-03-01");
        assertEquals(400, invertido.statusCode());
        assertTrue(invertido.body().contains("O fim do período não pode ser anterior ao início."));
        var formato = enviar("/indicadores?inicio=10/03/2033");
        assertEquals(400, formato.statusCode());
        assertTrue(formato.body().contains("AAAA-MM-DD"));
    }

    @Test
    void painelMostraOsIndicadores() throws Exception {
        cadastrarAtendimentos(2034);
        var pagina = enviar("/index.html?inicio=2034-03-01&fim=2034-03-31");
        assertEquals(200, pagina.statusCode());
        String html = pagina.body();
        assertTrue(html.contains("<h2>Indicadores</h2>"));
        assertTrue(html.contains("Período: de 01/03/2034 até 31/03/2034"));
        assertTrue(html.contains("Consultas realizadas no período"));
        assertTrue(html.contains("<td>Cirurgia</td>"));
        String tabelaProfissionais = html.substring(html.indexOf("id=\"tabela-profissionais-indicadores\""));
        tabelaProfissionais = tabelaProfissionais.substring(0, tabelaProfissionais.indexOf("</table>"));
        assertTrue(tabelaProfissionais.contains("<td>Dra. Indicadora</td>"));
        assertTrue(tabelaProfissionais.contains("<td>Dr. Indicador (Cirurgia Geral)</td>"));
        assertTrue(html.contains("Quartos disponíveis"));
        assertFalse(html.contains("th:"));

        var invalido = enviar("/index.html?inicio=2034-03-10&fim=2034-03-01");
        assertEquals(200, invalido.statusCode());
        assertTrue(invalido.body().contains("O fim do período não pode ser anterior ao início."));
        assertTrue(invalido.body().contains("Período: desde o primeiro registro até o último registro"));
    }
}
