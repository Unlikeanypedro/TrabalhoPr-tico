package com.example.application.controller;

import com.example.application.dto.CirurgiaForm;
import com.example.application.dto.CirurgiaResponse;
import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.CategoriaProfissional;
import com.example.application.model.Cirurgia;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.service.CirurgiaService;
import com.example.application.service.PacienteService;
import com.example.application.service.ProfissionalService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/cirurgias.html")
public class CirurgiaViewController {
    private final CirurgiaService service;
    private final PacienteService pacientes;
    private final ProfissionalService profissionais;

    public CirurgiaViewController(CirurgiaService service, PacienteService pacientes,
            ProfissionalService profissionais) {
        this.service = service;
        this.pacientes = pacientes;
        this.profissionais = profissionais;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) Long pacienteId,
            @RequestParam(required = false) Long profissionalId,
            @RequestParam(required = false) SituacaoCirurgia situacao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            Model model) {
        return preencher(model, new CirurgiaForm(), pacienteId, profissionalId, situacao, data);
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model, RedirectAttributes redirect) {
        Cirurgia cirurgia = buscar(id);
        if (cirurgia.getSituacao() != SituacaoCirurgia.AGENDADA) {
            redirect.addFlashAttribute("erro", "Somente cirurgias agendadas podem ser editadas.");
            return "redirect:/cirurgias.html";
        }
        CirurgiaForm formulario = new CirurgiaForm();
        formulario.setId(cirurgia.getId());
        formulario.setPacienteId(cirurgia.getPacienteId());
        formulario.setProfissionalId(cirurgia.getProfissionalId());
        formulario.setSala(cirurgia.getSala());
        formulario.setInicio(cirurgia.getInicio());
        formulario.setFim(cirurgia.getFim());
        formulario.setProcedimento(cirurgia.getProcedimento());
        formulario.setObservacoes(cirurgia.getObservacoes());
        return preencher(model, formulario, null, null, null, null);
    }

    @PostMapping
    public String salvar(@ModelAttribute("formulario") CirurgiaForm formulario,
            BindingResult resultado, Model model, RedirectAttributes redirect) {
        if (resultado.hasErrors()) {
            model.addAttribute("erro", "Informe IDs válidos, sala, procedimento e datas corretas.");
            return preencher(model, formulario, null, null, null, null);
        }
        try {
            if (formulario.getId() == null) {
                service.registrar(formulario.getPacienteId(), formulario.getProfissionalId(),
                    formulario.getSala(), formulario.getInicio(), formulario.getFim(),
                    formulario.getProcedimento(), formulario.getObservacoes());
                redirect.addFlashAttribute("mensagem", "Cirurgia agendada.");
            } else {
                service.atualizar(formulario.getId(), formulario.getPacienteId(),
                    formulario.getProfissionalId(), formulario.getSala(), formulario.getInicio(),
                    formulario.getFim(), formulario.getProcedimento(), formulario.getObservacoes());
                redirect.addFlashAttribute("mensagem", "Cirurgia atualizada.");
            }
            return "redirect:/cirurgias.html";
        } catch (IllegalArgumentException | ConflitoException | NaoEncontradoException e) {
            model.addAttribute("erro", e.getMessage());
            return preencher(model, formulario, null, null, null, null);
        }
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable long id, RedirectAttributes redirect) {
        try {
            service.cancelar(id);
            redirect.addFlashAttribute("mensagem", "Cirurgia cancelada.");
        } catch (ConflitoException | NaoEncontradoException | IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/cirurgias.html";
    }

    @PostMapping("/{id}/realizar")
    public String realizar(@PathVariable long id, RedirectAttributes redirect) {
        try {
            service.realizar(id);
            redirect.addFlashAttribute("mensagem", "Cirurgia marcada como realizada.");
        } catch (ConflitoException | NaoEncontradoException | IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/cirurgias.html";
    }

    private Cirurgia buscar(long id) {
        try {
            return service.buscar(id);
        } catch (NaoEncontradoException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private String preencher(Model model, CirurgiaForm formulario, Long pacienteId,
            Long profissionalId, SituacaoCirurgia situacao, LocalDate data) {
        model.addAttribute("cirurgias", service.listar(pacienteId, profissionalId, situacao, data)
            .stream().map(CirurgiaResponse::de).toList());
        model.addAttribute("formulario", formulario);
        model.addAttribute("pacientes", pacientes.listar());
        model.addAttribute("cirurgioes", profissionais.listar(null, CategoriaProfissional.CIRURGIAO, null));
        model.addAttribute("nomesPacientes", nomesPacientes());
        model.addAttribute("nomesProfissionais", nomesProfissionais());
        model.addAttribute("situacoes", SituacaoCirurgia.values());
        model.addAttribute("filtroPaciente", pacienteId);
        model.addAttribute("filtroProfissional", profissionalId);
        model.addAttribute("filtroSituacao", situacao);
        model.addAttribute("filtroData", data);
        return "cirurgias";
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
