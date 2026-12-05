package com.example.application.controller;

import com.example.application.dto.ConsultaResponse;
import com.example.application.dto.InternacaoResponse;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.Consulta;
import com.example.application.model.Internacao;
import com.example.application.model.Paciente;
import com.example.application.service.ConsultaService;
import com.example.application.service.InternacaoService;
import com.example.application.service.PacienteService;
import com.example.application.service.ProfissionalService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/historico.html")
public class HistoricoViewController {

    private final PacienteService pacientes;
    private final ConsultaService consultas;
    private final InternacaoService internacoes;
    private final ProfissionalService profissionais;

    public HistoricoViewController(PacienteService pacientes, ConsultaService consultas,
            InternacaoService internacoes, ProfissionalService profissionais) {
        this.pacientes = pacientes;
        this.consultas = consultas;
        this.internacoes = internacoes;
        this.profissionais = profissionais;
    }

    @GetMapping
    public String historico(@RequestParam(required = false) Long pacienteId, Model model) {
        model.addAttribute("pacientes", pacientes.listar());
        model.addAttribute("pacienteId", pacienteId);
        model.addAttribute("pacienteSelecionado", null);
        model.addAttribute("consultas", List.of());
        model.addAttribute("internacoes", List.of());
        model.addAttribute("informacoes", List.of());
        model.addAttribute("nomesProfissionais", Map.of());
        if (pacienteId == null) {
            return "historico";
        }

        Paciente paciente = buscarPaciente(pacienteId);
        List<Consulta> consultasDoPaciente = pacientes.listarConsultas(pacienteId);
        List<Internacao> internacoesDoPaciente = internacoes.listar(pacienteId, null, null, null);

        model.addAttribute("pacienteSelecionado", paciente);
        model.addAttribute("cpfFormatado", formatarCpf(paciente.getCpf()));
        model.addAttribute("endereco", formatarEndereco(paciente));
        model.addAttribute("municipio", formatarMunicipio(paciente));
        model.addAttribute("consultas", consultasDoPaciente.stream().map(ConsultaResponse::de).toList());
        model.addAttribute("internacoes", internacoesDoPaciente.stream().map(InternacaoResponse::de).toList());
        model.addAttribute("informacoes", montarInformacoes(consultasDoPaciente, internacoesDoPaciente));
        model.addAttribute("nomesProfissionais", nomesDosProfissionais());
        return "historico";
    }

    private Paciente buscarPaciente(long id) {
        try {
            return pacientes.buscar(id);
        } catch (NaoEncontradoException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private Map<Long, String> nomesDosProfissionais() {
        Map<Long, String> nomes = new TreeMap<>();
        profissionais.listar(null, null, null).forEach(profissional -> {
            String especialidade = profissional.getEspecialidade();
            String nome = especialidade == null || especialidade.isBlank()
                ? profissional.getNome()
                : profissional.getNome() + " (" + especialidade + ")";
            nomes.put(profissional.getId(), nome);
        });
        return nomes;
    }

    private static List<InformacaoRelevante> montarInformacoes(List<Consulta> consultas,
            List<Internacao> internacoes) {
        List<InformacaoRelevante> informacoes = new ArrayList<>();
        for (Consulta consulta : consultas) {
            if (consulta.getObservacoes() == null || consulta.getObservacoes().isBlank()) {
                continue;
            }
            informacoes.add(new InformacaoRelevante(consulta.getDataHora().toLocalDate(),
                consulta.getObservacoes().strip()));
        }
        for (Internacao internacao : internacoes) {
            if (internacao.getObservacoes() == null || internacao.getObservacoes().isBlank()) {
                continue;
            }
            LocalDate data = internacao.getDataEfetivaAlta() != null
                ? internacao.getDataEfetivaAlta() : internacao.getDataEntrada();
            for (String linha : internacao.getObservacoes().split("\\R")) {
                if (!linha.isBlank()) {
                    informacoes.add(new InformacaoRelevante(data, linha.strip()));
                }
            }
        }
        informacoes.sort(Comparator.comparing(InformacaoRelevante::data).reversed());
        return informacoes;
    }

    private static String formatarCpf(String cpf) {
        if (cpf == null || cpf.isBlank()) return null;
        if (cpf.length() != 11) return cpf;
        return cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9)
            + "-" + cpf.substring(9);
    }

    private static String formatarEndereco(Paciente paciente) {
        List<String> partes = new ArrayList<>();
        adicionarSePreenchido(partes, paciente.getLogradouro());
        adicionarSePreenchido(partes, paciente.getNumero());
        adicionarSePreenchido(partes, paciente.getBairro());
        return partes.isEmpty() ? null : String.join(", ", partes);
    }

    private static String formatarMunicipio(Paciente paciente) {
        String cidade = paciente.getCidade();
        String uf = paciente.getUf();
        if (cidade == null || cidade.isBlank()) return uf == null || uf.isBlank() ? null : uf;
        return uf == null || uf.isBlank() ? cidade : cidade + "/" + uf;
    }

    private static void adicionarSePreenchido(List<String> partes, String valor) {
        if (valor != null && !valor.isBlank()) partes.add(valor.strip());
    }

    public record InformacaoRelevante(LocalDate data, String texto) {}
}
