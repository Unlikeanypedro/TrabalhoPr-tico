package com.example.application.config;

import com.example.application.dto.ProfissionalRequest;
import com.example.application.model.CategoriaProfissional;
import com.example.application.model.Paciente;
import com.example.application.model.PrioridadeAtendimento;
import com.example.application.model.Quarto;
import com.example.application.service.CirurgiaService;
import com.example.application.service.ConsultaService;
import com.example.application.service.InternacaoService;
import com.example.application.service.PacienteService;
import com.example.application.service.ProfissionalService;
import com.example.application.service.QuartoService;
import com.example.application.service.SalaCirurgicaService;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cria dados de demonstração apenas quando o banco está vazio.
 * Pode ser desligado com hospital.dados-iniciais=false.
 */
@Configuration
@ConditionalOnProperty(name = "hospital.dados-iniciais", havingValue = "true", matchIfMissing = true)
public class DadosIniciaisConfig {
    private static final Logger log = LoggerFactory.getLogger(DadosIniciaisConfig.class);

    @Bean
    ApplicationRunner dadosIniciais(PacienteService pacientes, ProfissionalService profissionais,
            QuartoService quartos, ConsultaService consultas, InternacaoService internacoes,
            CirurgiaService cirurgias, SalaCirurgicaService salas) {
        return args -> {
            if (!pacientes.listar().isEmpty()) {
                log.info("Banco já possui dados; carga inicial ignorada.");
                return;
            }
            try {
                criar(pacientes, profissionais, quartos, consultas, internacoes, cirurgias, salas);
                log.info("Dados de demonstração criados.");
            } catch (RuntimeException e) {
                log.warn("Não foi possível concluir a carga inicial: {}", e.getMessage());
            }
        };
    }

    private void criar(PacienteService pacientes, ProfissionalService profissionais,
            QuartoService quartos, ConsultaService consultas, InternacaoService internacoes,
            CirurgiaService cirurgias, SalaCirurgicaService salas) {
        List<Paciente> cadastrados = List.of(
            paciente(pacientes, "Ana Beatriz Souza", "11122233344", "1990-03-12",
                "(31) 99999-0001", "ana@exemplo.com", "Rua das Flores", "120", "Centro",
                "Belo Horizonte", "MG", "30100-000"),
            paciente(pacientes, "Carlos Henrique Lima", "22233344455", "1978-07-25",
                "(31) 98888-0002", "carlos@exemplo.com", "Avenida Brasil", "455", "Funcionários",
                "Belo Horizonte", "MG", "30140-000"),
            paciente(pacientes, "Fernanda Oliveira Rocha", "33344455566", "1985-11-02",
                "(31) 97777-0003", "fernanda@exemplo.com", "Rua da Bahia", "900", "Centro",
                "Contagem", "MG", "32000-000"),
            paciente(pacientes, "João Pedro Martins", "44455566677", "2001-01-18",
                "(31) 96666-0004", "joao@exemplo.com", "Rua Rio Grande do Sul", "210", "Savassi",
                "Belo Horizonte", "MG", "30160-000"),
            paciente(pacientes, "Marina Duarte Alves", "55566677788", "1994-09-30",
                "(31) 95555-0005", "marina@exemplo.com", "Rua dos Aimorés", "75", "Lourdes",
                "Betim", "MG", "32600-000"),
            paciente(pacientes, "Rafael Gomes Pereira", "66677788899", "1969-05-14",
                "(31) 94444-0006", "rafael@exemplo.com", "Rua Pernambuco", "330", "Funcionários",
                "Belo Horizonte", "MG", "30130-000"));

        var clinico = profissionais.criar(new ProfissionalRequest("Dr. Marcelo Antunes",
            "CRM-MG-1001", "(31) 3333-1001", "marcelo@hospital.com",
            CategoriaProfissional.CLINICO_GERAL, null, null));
        var clinica = profissionais.criar(new ProfissionalRequest("Dra. Paula Reis",
            "CRM-MG-1002", "(31) 3333-1002", "paula@hospital.com",
            CategoriaProfissional.CLINICO_GERAL, null, null));
        var cardiologista = profissionais.criar(new ProfissionalRequest("Dra. Helena Castro",
            "CRM-MG-1003", "(31) 3333-1003", "helena@hospital.com",
            CategoriaProfissional.ESPECIALISTA, "Cardiologia", null));
        var ortopedista = profissionais.criar(new ProfissionalRequest("Dr. Rafael Costa",
            "CRM-MG-1004", "(31) 3333-1004", "rafael.costa@hospital.com",
            CategoriaProfissional.ESPECIALISTA, "Ortopedia", null));
        var cirurgiao = profissionais.criar(new ProfissionalRequest("Dr. Sérgio Nogueira",
            "CRM-MG-1005", "(31) 3333-1005", "sergio@hospital.com",
            CategoriaProfissional.CIRURGIAO, "Cirurgia Geral", "Abdominal"));

        quartos.criar(101, 1, 2);
        quartos.criar(102, 1, 2);
        Quarto segundo = quartos.criar(201, 2, 3);
        quartos.criar(202, 2, 1);
        var salaUm = salas.criar("Sala 1");
        var salaDois = salas.criar("Sala 2");

        LocalDate hoje = LocalDate.now();
        consultas.agendarRotina(hoje.plusDays(1).atTime(9, 0), cadastrados.get(0).getId(),
            clinico.getId(), "Consulta de rotina");
        consultas.agendarEspecializada(hoje.plusDays(1).atTime(10, 0), cadastrados.get(1).getId(),
            cardiologista.getId(), "Avaliação cardiológica", "Cardiologia");
        consultas.registrarEmergencia(hoje.atTime(8, 30), cadastrados.get(2).getId(),
            clinica.getId(), "Dor abdominal intensa", PrioridadeAtendimento.ALTA);
        consultas.agendarRotina(hoje.plusDays(2).atTime(14, 0), cadastrados.get(0).getId(),
            clinico.getId(), "Retorno");
        consultas.agendarEspecializada(hoje.plusDays(3).atTime(11, 0), cadastrados.get(3).getId(),
            ortopedista.getId(), "Dor no joelho", "Ortopedia");

        internacoes.registrar(cadastrados.get(4).getId(), clinico.getId(), segundo.getId(),
            hoje.minusDays(3), hoje.plusDays(4), "Paciente em observação clínica.");

        cirurgias.agendar(cadastrados.get(3).getId(), cirurgiao.getId(), salaUm.getId(),
            hoje.plusDays(4).atTime(8, 0), hoje.plusDays(4).atTime(10, 0),
            "Abdominal", "Colecistectomia - jejum a partir da meia-noite.");
        cirurgias.agendar(cadastrados.get(5).getId(), cirurgiao.getId(), salaDois.getId(),
            hoje.plusDays(5).atTime(9, 0), hoje.plusDays(5).atTime(11, 30),
            "Abdominal", "Herniorrafia inguinal.");
    }

    private Paciente paciente(PacienteService service, String nome, String cpf, String nascimento,
            String telefone, String email, String logradouro, String numero, String bairro,
            String cidade, String uf, String cep) {
        Paciente paciente = new Paciente();
        paciente.setNome(nome);
        paciente.setCpf(cpf);
        paciente.setDataNascimento(LocalDate.parse(nascimento));
        paciente.setTelefone(telefone);
        paciente.setEmail(email);
        paciente.setLogradouro(logradouro);
        paciente.setNumero(numero);
        paciente.setBairro(bairro);
        paciente.setCidade(cidade);
        paciente.setUf(uf);
        paciente.setCep(cep);
        return service.cadastrar(paciente);
    }
}
