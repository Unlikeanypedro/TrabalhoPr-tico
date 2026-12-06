package com.example.application.controller;

import com.example.application.dto.ConsultaResponse;
import com.example.application.dto.IndicadoresResponse;
import com.example.application.dto.InternacaoResponse;
import com.example.application.model.Consulta;
import com.example.application.model.Internacao;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.SituacaoInternacao;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.service.CirurgiaService;
import com.example.application.service.IndicadorService;
import com.example.application.service.ConsultaService;
import com.example.application.service.InternacaoService;
import com.example.application.service.PacienteService;
import com.example.application.service.ProfissionalService;
import com.example.application.service.QuartoService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PainelController {
    private final PacienteService pacientes;
    private final ProfissionalService profissionais;
    private final ConsultaService consultas;
    private final InternacaoService internacoes;
    private final QuartoService quartos;
    private final CirurgiaService cirurgias;
    private final IndicadorService indicadores;

    public PainelController(PacienteService pacientes, ProfissionalService profissionais,
            ConsultaService consultas, InternacaoService internacoes, QuartoService quartos,
            CirurgiaService cirurgias, IndicadorService indicadores) {
        this.pacientes = pacientes;
        this.profissionais = profissionais;
        this.consultas = consultas;
        this.internacoes = internacoes;
        this.quartos = quartos;
        this.cirurgias = cirurgias;
        this.indicadores = indicadores;
    }

    @GetMapping({"/", "/index.html"})
    public String painel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            Model model) {
        LocalDate hoje = LocalDate.now();
        LocalDateTime agora = LocalDateTime.now();

        List<Consulta> consultasHoje = consultas.listar(hoje, null, null, null);
        List<Consulta> proximas = consultas.listar(null, null, null, null, null, "data-asc").stream()
            .filter(consulta -> (consulta.getSituacao() == SituacaoConsulta.AGENDADA
                    || consulta.getSituacao() == SituacaoConsulta.CONFIRMADA)
                && !consulta.getDataHora().isBefore(agora))
            .limit(5)
            .toList();
        List<Internacao> ativas = internacoes.listar(null, null, null, SituacaoInternacao.ATIVA);
        var todosOsQuartos = quartos.listar(null, null, null);
        int capacidade = todosOsQuartos.stream().mapToInt(quarto -> quarto.getCapacidadeMaxima()).sum();
        int ocupacao = todosOsQuartos.stream().mapToInt(quarto -> quarto.ocupacaoAtual()).sum();

        model.addAttribute("totalPacientes", pacientes.listar().size());
        model.addAttribute("totalProfissionais", profissionais.listar(null, null, null).size());
        model.addAttribute("consultasHoje", consultasHoje.size());
        model.addAttribute("internacoesAtivas", ativas.size());
        model.addAttribute("quartosOcupados", todosOsQuartos.stream()
            .filter(quarto -> quarto.ocupacaoAtual() > 0).count());
        model.addAttribute("totalQuartos", todosOsQuartos.size());
        model.addAttribute("taxaOcupacao", capacidade == 0 ? 0 : Math.round(ocupacao * 100f / capacidade));
        model.addAttribute("cirurgiasAgendadas",
            cirurgias.listar(null, null, SituacaoCirurgia.AGENDADA, null).size());
        model.addAttribute("proximasConsultas",
            proximas.stream().map(ConsultaResponse::de).toList());
        model.addAttribute("internacoes", ativas.stream()
            .map(InternacaoResponse::de).toList());
        model.addAttribute("nomesPacientes", nomesPacientes());
        model.addAttribute("nomesProfissionais", nomesProfissionais());
        Map<Long, Integer> numerosQuartos = new TreeMap<>();
        todosOsQuartos.forEach(quarto -> numerosQuartos.put(quarto.getId(), quarto.getNumero()));
        model.addAttribute("numerosQuartos", numerosQuartos);
        preencherIndicadores(model, inicio, fim);
        return "index";
    }

    private void preencherIndicadores(Model model, LocalDate inicio, LocalDate fim) {
        model.addAttribute("indicadorInicio", inicio);
        model.addAttribute("indicadorFim", fim);
        try {
            model.addAttribute("indicadores", IndicadoresResponse.de(indicadores, inicio, fim, nomesProfissionais()));
        } catch (IllegalArgumentException e) {
            model.addAttribute("erroIndicadores", e.getMessage());
            model.addAttribute("indicadores", IndicadoresResponse.de(indicadores, null, null, nomesProfissionais()));
        }
    }

    private Map<Long, String> nomesPacientes() {
        Map<Long, String> nomes = new TreeMap<>();
        pacientes.listar().forEach(paciente -> nomes.put(paciente.getId(),
            paciente.getNome() == null || paciente.getNome().isBlank()
                ? "Paciente #" + paciente.getId() : paciente.getNome()));
        return nomes;
    }

    private Map<Long, String> nomesProfissionais() {
        Map<Long, String> nomes = new TreeMap<>();
        profissionais.listar(null, null, null).forEach(profissional -> nomes.put(
            profissional.getId(), profissional.getNome() + (profissional.getEspecialidade() == null
                ? "" : " (" + profissional.getEspecialidade() + ")")));
        return nomes;
    }
}
