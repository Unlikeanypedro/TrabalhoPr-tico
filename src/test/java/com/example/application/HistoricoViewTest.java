package com.example.application;

import com.example.application.model.Consulta;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.MedicoEspecialista;
import com.example.application.model.Paciente;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.TipoConsulta;
import com.example.application.repository.ConsultaRepository;
import com.example.application.repository.PacienteRepository;
import com.example.application.repository.ProfissionalRepository;
import com.example.application.service.InternacaoService;
import com.example.application.service.QuartoService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HistoricoViewTest {

    @LocalServerPort int porta;
    @Autowired PacienteRepository pacientes;
    @Autowired ProfissionalRepository profissionais;
    @Autowired ConsultaRepository consultas;
    @Autowired QuartoService quartos;
    @Autowired InternacaoService internacoes;

    private final HttpClient cliente = HttpClient.newHttpClient();
    private final DateTimeFormatter dia = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private HttpResponse<String> enviar(String caminho) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
            .GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private Paciente cadastrarPaciente(long id, String nome, String cpf) {
        Paciente paciente = new Paciente();
        paciente.setId(id);
        paciente.setNome(nome);
        paciente.setCpf(cpf);
        paciente.setDataNascimento(LocalDate.of(1990, 3, 12));
        paciente.setTelefone("(31) 99999-0001");
        paciente.setEmail("ana@exemplo.com");
        paciente.setLogradouro("Rua das Flores");
        paciente.setNumero("120");
        paciente.setBairro("Centro");
        paciente.setCidade("Belo Horizonte");
        paciente.setUf("MG");
        paciente.setCep("30100-000");
        return pacientes.salvar(paciente);
    }

    @Test
    void semPacienteSelecionadoMostraSelecaoVazia() throws Exception {
        cadastrarPaciente(940002, "Paciente Sem Historico", "94000294000");

        var pagina = enviar("/historico.html");
        assertEquals(200, pagina.statusCode());
        String html = pagina.body();
        assertTrue(html.contains("<title>Histórico médico</title>"));
        assertTrue(html.contains("id=\"formulario-historico\""));
        assertTrue(html.contains("name=\"pacienteId\""));
        assertTrue(html.contains("Paciente Sem Historico"));
        assertTrue(html.contains("Selecione um paciente para ver o histórico médico."));
        assertFalse(html.contains("id=\"tabela-consultas\""));
        assertFalse(html.contains("th:"));
    }

    @Test
    void mostraDadosConsultasInternacoesEInformacoesDoPaciente() throws Exception {
        long pacienteId = 940001;
        cadastrarPaciente(pacienteId, "Ana Beatriz Souza", "94000194000");
        profissionais.salvar(new MedicoEspecialista(940101, "Dra. Paula Reis", "CRM-940101",
            "31999999999", "paula@exemplo.com", "Cardiologia"));
        consultas.salvar(Consulta.restaurar(consultas.proximoId(),
            LocalDateTime.of(2026, 3, 10, 8, 30), pacienteId,
            new MedicoConsulta(940101, "Cardiologia"), "Check-up", TipoConsulta.ESPECIALIZADA,
            "Cardiologia", null, SituacaoConsulta.CONCLUIDA,
            "Exames de rotina solicitados durante a consulta."));

        long quarto = quartos.criar(9401, 9, 2).getId();
        long internacaoId = internacoes.registrar(pacienteId, 940101L, quarto,
            LocalDate.now().minusDays(5), LocalDate.now().plusDays(2), "Internado para observação.").getId();
        internacoes.darAlta(internacaoId, LocalDate.now().minusDays(1),
            "Alta concedida após evolução clínica.");

        var pagina = enviar("/historico.html?pacienteId=" + pacienteId);
        assertEquals(200, pagina.statusCode());
        String html = pagina.body();
        assertTrue(html.contains("Ana Beatriz Souza"));
        assertTrue(html.contains("940.001.940-00"));
        assertTrue(html.contains("12/03/1990"));
        assertTrue(html.contains("(31) 99999-0001"));
        assertTrue(html.contains("Rua das Flores, 120, Centro"));
        assertTrue(html.contains("Belo Horizonte/MG"));

        assertTrue(html.contains("id=\"tabela-consultas\""));
        assertTrue(html.contains("10/03/2026"));
        assertTrue(html.contains("08:30"));
        assertTrue(html.contains("Dra. Paula Reis (Cardiologia)"));
        assertTrue(html.contains("Check-up"));
        assertTrue(html.contains("Concluída"));

        assertTrue(html.contains("id=\"tabela-internacoes\""));
        assertTrue(html.contains("9401"));
        assertTrue(html.contains("Finalizada"));
        assertTrue(html.contains(LocalDate.now().minusDays(1).format(dia)));

        assertTrue(html.contains("id=\"lista-informacoes\""));
        assertTrue(html.contains("Exames de rotina solicitados durante a consulta."));
        assertTrue(html.contains("Alta: Alta concedida após evolução clínica."));
        assertFalse(html.contains("th:"));
    }

    @Test
    void pacienteInexistenteRetorna404() throws Exception {
        assertEquals(404, enviar("/historico.html?pacienteId=999999").statusCode());
    }

    @Test
    void filtraPorPeriodoEExportaCsv() throws Exception {
        long pacienteId = 940003;
        cadastrarPaciente(pacienteId, "Paciente Periodo", "94000394000");
        profissionais.salvar(new MedicoEspecialista(940103, "Dr. Periodo", "CRM-940103",
            "31977777777", "periodo@exemplo.com", "Ortopedia"));
        consultas.salvar(Consulta.restaurar(consultas.proximoId(),
            LocalDateTime.of(2026, 1, 15, 9, 0), pacienteId,
            new MedicoConsulta(940103, "Ortopedia"), "Consulta antiga", TipoConsulta.ESPECIALIZADA,
            "Ortopedia", null, SituacaoConsulta.CONCLUIDA, "Observação antiga"));
        consultas.salvar(Consulta.restaurar(consultas.proximoId(),
            LocalDateTime.of(2026, 5, 20, 10, 0), pacienteId,
            new MedicoConsulta(940103, "Ortopedia"), "Consulta recente", TipoConsulta.ESPECIALIZADA,
            "Ortopedia", null, SituacaoConsulta.CONCLUIDA, "Observação recente"));

        var periodo = enviar("/historico.html?pacienteId=" + pacienteId
            + "&inicio=2026-05-01&fim=2026-05-31");
        assertEquals(200, periodo.statusCode());
        assertTrue(periodo.body().contains("Consulta recente"));
        assertFalse(periodo.body().contains("Consulta antiga"));
        assertTrue(periodo.body().contains("id=\"botao-imprimir\""));
        assertTrue(periodo.body().contains("id=\"botao-exportar\""));

        var csv = enviar("/historico.html/csv?pacienteId=" + pacienteId
            + "&inicio=2026-05-01&fim=2026-05-31");
        assertEquals(200, csv.statusCode());
        assertTrue(csv.headers().firstValue("Content-Type").orElseThrow().contains("text/csv"));
        assertTrue(csv.headers().firstValue("Content-Disposition").orElseThrow()
            .contains("historico-" + pacienteId + ".csv"));
        String conteudo = csv.body();
        assertTrue(conteudo.contains("Paciente Periodo"));
        assertTrue(conteudo.contains("Consulta recente"));
        assertFalse(conteudo.contains("Consulta antiga"));

        assertEquals(400, enviar("/historico.html?pacienteId=" + pacienteId
            + "&inicio=2026-06-01&fim=2026-05-01").statusCode());
        assertEquals(400, enviar("/historico.html/csv").statusCode());
    }
}
