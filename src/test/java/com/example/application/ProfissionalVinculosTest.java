package com.example.application;

import static org.junit.jupiter.api.Assertions.*;

import com.example.application.dto.ProfissionalRequest;
import com.example.application.exception.ConflitoException;
import com.example.application.model.CategoriaProfissional;
import com.example.application.repository.ConsultaRepositoryEmMemoria;
import com.example.application.repository.InternacaoRepositoryEmMemoria;
import com.example.application.repository.PacienteRepositoryEmMemoria;
import com.example.application.repository.ProfissionalRepositoryEmMemoria;
import com.example.application.repository.QuartoRepositoryEmMemoria;
import com.example.application.repository.ReferenciasConsultaEmMemoria;
import com.example.application.service.InternacaoService;
import com.example.application.service.ProfissionalService;
import com.example.application.service.QuartoService;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProfissionalVinculosTest {
    private ProfissionalService profissionais;
    private InternacaoService internacoes;
    private QuartoService quartos;

    @BeforeEach void preparar() {
        var repositorioProfissionais = new ProfissionalRepositoryEmMemoria();
        var pacientes = new PacienteRepositoryEmMemoria();
        var repositorioInternacoes = new InternacaoRepositoryEmMemoria();
        CadastrosInternacaoTeste.paciente(pacientes, 1);
        quartos = new QuartoService(new QuartoRepositoryEmMemoria());
        internacoes = new InternacaoService(repositorioInternacoes, quartos, pacientes, repositorioProfissionais);
        profissionais = new ProfissionalService(repositorioProfissionais,
            new ReferenciasConsultaEmMemoria(repositorioProfissionais), new ConsultaRepositoryEmMemoria(), null,
            repositorioInternacoes);
    }

    private long criarMedico(String nome, String registro) {
        return profissionais.criar(new ProfissionalRequest(nome, registro, "31999999999", "medico@hospital.com",
            CategoriaProfissional.CLINICO_GERAL, null, null)).getId();
    }

    @Test void naoExcluiProfissionalResponsavelPorInternacaoAtivaOuFinalizada() {
        long responsavel = criarMedico("Dra. Responsável", "CRM/MG 201");
        long semVinculo = criarMedico("Dr. Livre", "CRM/MG 202");
        long quarto = quartos.criar(301, 3, 2).getId();
        var internacao = internacoes.registrar(1L, responsavel, quarto, LocalDate.now(), LocalDate.now(), null);

        var erro = assertThrows(ConflitoException.class, () -> profissionais.excluir(responsavel));
        assertEquals("Não é possível excluir um profissional com registros vinculados.", erro.getMessage());

        internacoes.darAlta(internacao.getId(), LocalDate.now(), "Alta");
        assertThrows(ConflitoException.class, () -> profissionais.excluir(responsavel));
        assertNotNull(profissionais.buscar(responsavel));

        profissionais.excluir(semVinculo);
        assertTrue(profissionais.listar(null, null, null).stream().noneMatch(p -> p.getId() == semVinculo));
    }
}
