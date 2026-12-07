package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.dto.ProfissionalRequest;
import com.example.application.exception.ConflitoException;
import com.example.application.model.CategoriaProfissional;
import com.example.application.model.Cirurgiao;
import com.example.application.model.ClinicoGeral;
import com.example.application.model.Encaminhamento;
import com.example.application.model.MedicoEspecialista;
import com.example.application.model.ProcedimentoProfissional;
import com.example.application.repository.PacienteRepository;
import com.example.application.service.ProfissionalService;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class ProfissionalPersistenciaTest {
    @TempDir Path pasta;

    private ConfigurableApplicationContext iniciar() {
        return new SpringApplicationBuilder(DemoApplication.class).web(WebApplicationType.NONE).run(
            "--spring.datasource.url=jdbc:h2:file:" + pasta.resolve("profissionais") + ";MODE=PostgreSQL",
            "--spring.main.banner-mode=off");
    }

    private static ProfissionalRequest dados(String nome, String registro, CategoriaProfissional categoria,
            String especialidade, String area) {
        return new ProfissionalRequest(nome, registro, "31999999999", "medico@hospital.com", categoria,
            especialidade, area);
    }

    @Test void profissionaisEncaminhamentosEProcedimentosContinuamDepoisDeReiniciar() {
        long clinico;
        long especialista;
        long cirurgiao;
        LocalDateTime dataProcedimento = LocalDateTime.of(2026, 11, 10, 9, 30);
        try (var app = iniciar()) {
            CadastrosInternacaoTeste.paciente(app.getBean(PacienteRepository.class), 1);
            var service = app.getBean(ProfissionalService.class);
            clinico = service.criar(dados("Ana Clínica", "CRM/MG 101", CategoriaProfissional.CLINICO_GERAL,
                null, null)).getId();
            especialista = service.criar(dados("Bruno Especialista", "CRM/MG 102",
                CategoriaProfissional.ESPECIALISTA, "Cardiologia", null)).getId();
            cirurgiao = service.criar(dados("Carla Cirurgiã", "CRM/MG 103", CategoriaProfissional.CIRURGIAO,
                "Ortopedia", "Joelho")).getId();
            service.encaminhar(clinico, new Encaminhamento(1, "Cardiologia", "Dor no peito"));
            service.registrarProcedimento(cirurgiao, new ProcedimentoProfissional(1, dataProcedimento,
                "Artroscopia"));
        }
        try (var app = iniciar()) {
            var service = app.getBean(ProfissionalService.class);
            assertEquals(3, service.listar(null, null, null).size());
            assertInstanceOf(ClinicoGeral.class, service.buscar(clinico));
            var restaurado = assertInstanceOf(MedicoEspecialista.class, service.buscar(especialista));
            assertEquals("Cardiologia", restaurado.getEspecialidade());
            var cirurgia = assertInstanceOf(Cirurgiao.class, service.buscar(cirurgiao));
            assertEquals("Joelho", cirurgia.getAreaCirurgica());
            assertEquals("CRM/MG 103", cirurgia.getRegistroProfissional());
            assertEquals(new Encaminhamento(1, "Cardiologia", "Dor no peito"),
                service.listarEncaminhamentos(clinico).getFirst());
            assertEquals(new ProcedimentoProfissional(1, dataProcedimento, "Artroscopia"),
                service.listarProcedimentos(cirurgiao).getFirst());
            assertThrows(ConflitoException.class, () -> service.excluir(clinico));
            assertThrows(ConflitoException.class, () -> service.excluir(cirurgiao));
            assertThrows(ConflitoException.class, () -> service.criar(dados("Outro", "crm/mg 101",
                CategoriaProfissional.CLINICO_GERAL, null, null)));
            long novo = service.criar(dados("Diego", "CRM/MG 104", CategoriaProfissional.CLINICO_GERAL,
                null, null)).getId();
            assertTrue(novo > cirurgiao);
            service.excluir(especialista);
        }
        try (var app = iniciar()) {
            var service = app.getBean(ProfissionalService.class);
            assertEquals(3, service.listar(null, null, null).size());
            assertTrue(service.listar(null, CategoriaProfissional.ESPECIALISTA, null).isEmpty());
        }
    }
}
