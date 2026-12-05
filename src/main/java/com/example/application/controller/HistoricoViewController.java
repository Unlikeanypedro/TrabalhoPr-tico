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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/historico.html")
public class HistoricoViewController {
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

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
    public String historico(@RequestParam(required = false) Long pacienteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            Model model) {
        validarPeriodo(inicio, fim);
        model.addAttribute("pacientes", pacientes.listar());
        model.addAttribute("pacienteId", pacienteId);
        model.addAttribute("pacienteSelecionado", null);
        model.addAttribute("consultas", List.of());
        model.addAttribute("internacoes", List.of());
        model.addAttribute("informacoes", List.of());
        model.addAttribute("nomesProfissionais", Map.of());
        model.addAttribute("filtroInicio", inicio);
        model.addAttribute("filtroFim", fim);
        if (pacienteId == null) {
            return "historico";
        }

        Paciente paciente = buscarPaciente(pacienteId);
        List<Consulta> consultasDoPaciente = filtrarConsultas(
            pacientes.listarConsultas(pacienteId), inicio, fim);
        List<Internacao> internacoesDoPaciente = filtrarInternacoes(
            internacoes.listar(pacienteId, null, null, null), inicio, fim);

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

    @GetMapping("/csv")
    public ResponseEntity<byte[]> exportarCsv(@RequestParam(required = false) Long pacienteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        if (pacienteId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Selecione um paciente para exportar o histórico.");
        }
        validarPeriodo(inicio, fim);
        Paciente paciente = buscarPaciente(pacienteId);
        Map<Long, String> nomes = nomesDosProfissionais();
        List<Consulta> consultasDoPaciente = filtrarConsultas(
            pacientes.listarConsultas(pacienteId), inicio, fim);
        List<Internacao> internacoesDoPaciente = filtrarInternacoes(
            internacoes.listar(pacienteId, null, null, null), inicio, fim);

        StringBuilder csv = new StringBuilder("\uFEFF");
        linha(csv, "Paciente", paciente.getNome());
        linha(csv, "CPF", formatarCpf(paciente.getCpf()));
        linha(csv, "Período", periodo(inicio, fim));
        csv.append('\n');
        linha(csv, "Tipo", "Data", "Profissional", "Descrição", "Observações");
        for (Consulta consulta : consultasDoPaciente) {
            linha(csv, "Consulta", consulta.getDataHora().format(DIA_HORA),
                nomes.getOrDefault(consulta.getMedico().id(), "Profissional #" + consulta.getMedico().id()),
                consulta.getTipo().getDescricao() + ": " + consulta.getMotivo(),
                consulta.getObservacoes());
        }
        for (Internacao internacao : internacoesDoPaciente) {
            String quarto = internacao.getHistoricoQuartos().isEmpty() ? "—"
                : String.valueOf(internacao.getHistoricoQuartos()
                    .get(internacao.getHistoricoQuartos().size() - 1).getNumeroQuarto());
            String descricao = "Internação no quarto " + quarto
                + (internacao.getDataEfetivaAlta() == null ? " (ativa)"
                    : " (alta em " + internacao.getDataEfetivaAlta().format(DIA) + ")");
            linha(csv, "Internação", internacao.getDataEntrada().format(DIA),
                nomes.getOrDefault(internacao.getProfissionalId(),
                    "Profissional #" + internacao.getProfissionalId()),
                descricao, internacao.getObservacoes());
        }

        byte[] corpo = csv.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"historico-" + pacienteId + ".csv\"")
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .body(corpo);
    }

    private static void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "A data inicial não pode ser posterior à data final.");
        }
    }

    private static List<Consulta> filtrarConsultas(List<Consulta> consultas, LocalDate inicio, LocalDate fim) {
        return consultas.stream()
            .filter(consulta -> inicio == null || !consulta.getDataHora().toLocalDate().isBefore(inicio))
            .filter(consulta -> fim == null || !consulta.getDataHora().toLocalDate().isAfter(fim))
            .toList();
    }

    private static List<Internacao> filtrarInternacoes(List<Internacao> internacoes,
            LocalDate inicio, LocalDate fim) {
        return internacoes.stream()
            .filter(internacao -> fim == null || !internacao.getDataEntrada().isAfter(fim))
            .filter(internacao -> inicio == null || internacao.getDataEfetivaAlta() == null
                || !internacao.getDataEfetivaAlta().isBefore(inicio))
            .toList();
    }

    private static String periodo(LocalDate inicio, LocalDate fim) {
        if (inicio == null && fim == null) return "Todo o histórico";
        if (inicio == null) return "Até " + fim.format(DIA);
        if (fim == null) return "A partir de " + inicio.format(DIA);
        return inicio.format(DIA) + " a " + fim.format(DIA);
    }

    private static void linha(StringBuilder csv, String... campos) {
        for (int i = 0; i < campos.length; i++) {
            if (i > 0) csv.append(';');
            csv.append(escrever(campos[i]));
        }
        csv.append('\n');
    }

    private static String escrever(String valor) {
        if (valor == null) return "";
        String texto = valor.replace("\r\n", " ").replace("\n", " ");
        if (texto.contains(";") || texto.contains("\"")) {
            return "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return texto;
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
