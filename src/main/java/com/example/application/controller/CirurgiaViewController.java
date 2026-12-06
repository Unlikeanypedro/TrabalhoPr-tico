package com.example.application.controller;

import com.example.application.dto.CirurgiaAtualizacaoRequest;
import com.example.application.dto.CirurgiaForm;
import com.example.application.dto.CirurgiaRequest;
import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.Cirurgia;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.model.CategoriaProfissional;
import com.example.application.service.CirurgiaService;
import com.example.application.service.PacienteService;
import com.example.application.service.ProfissionalService;
import com.example.application.service.SalaCirurgicaService;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/cirurgias.html")
public class CirurgiaViewController {
    private static final int TAMANHO_PAGINA = 5;
    private final CirurgiaService cirurgias;
    private final PacienteService pacientes;
    private final ProfissionalService profissionais;
    private final SalaCirurgicaService salas;

    public CirurgiaViewController(CirurgiaService cirurgias, PacienteService pacientes,
            ProfissionalService profissionais, SalaCirurgicaService salas) {
        this.cirurgias = cirurgias;
        this.pacientes = pacientes;
        this.profissionais = profissionais;
        this.salas = salas;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) Long pacienteId, @RequestParam(required = false) Long profissionalId,
            @RequestParam(required = false) Long salaId, @RequestParam(required = false) SituacaoCirurgia situacao,
            @RequestParam(defaultValue = "0") int pagina, Model model) {
        return preencher(model, new CirurgiaForm(), data, pacienteId, profissionalId, salaId, situacao, pagina);
    }

    @GetMapping("/nova")
    public String nova(Model model) {
        return preencher(model, new CirurgiaForm(), null, null, null, null, null, 0);
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable long id, Model model) {
        Cirurgia cirurgia = cirurgias.buscar(id);
        if (cirurgia.getSituacao() != SituacaoCirurgia.AGENDADA)
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "Só é possível editar cirurgias agendadas.");
        CirurgiaForm formulario = new CirurgiaForm();
        formulario.setId(cirurgia.getId());
        formulario.setPacienteId(cirurgia.getPacienteId());
        formulario.setProfissionalId(cirurgia.getProfissionalId());
        formulario.setSalaId(cirurgia.getSalaId());
        formulario.setInicio(cirurgia.getInicio());
        formulario.setFim(cirurgia.getFim());
        formulario.setAreaCirurgica(cirurgia.getAreaCirurgica());
        formulario.setDescricao(cirurgia.getDescricao());
        return preencher(model, formulario, null, null, null, null, null, 0);
    }

    @PostMapping
    public String salvar(@ModelAttribute("formulario") CirurgiaForm formulario, BindingResult binding,
            Model model, RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            model.addAttribute("erro", "Verifique os IDs, as datas e os horários do formulário.");
            return preencher(model, formulario, null, null, null, null, null, 0);
        }
        try {
            if (formulario.getId() == null) {
                CirurgiaRequest dados = new CirurgiaRequest(formulario.getPacienteId(),
                    formulario.getProfissionalId(), formulario.getSalaId(), formulario.getInicio(),
                    formulario.getFim(), formulario.getAreaCirurgica(), formulario.getDescricao());
                dados.validar();
                cirurgias.agendar(dados.pacienteId(), dados.profissionalId(), dados.salaId(),
                    dados.inicio(), dados.fim(), dados.areaCirurgica(), dados.descricao());
            } else {
                CirurgiaAtualizacaoRequest dados = new CirurgiaAtualizacaoRequest(
                    formulario.getProfissionalId(), formulario.getSalaId(), formulario.getInicio(),
                    formulario.getFim(), formulario.getAreaCirurgica(), formulario.getDescricao());
                dados.validar();
                cirurgias.reagendar(formulario.getId(), dados.profissionalId(), dados.salaId(),
                    dados.inicio(), dados.fim(), dados.areaCirurgica(), dados.descricao());
            }
            redirect.addFlashAttribute("mensagem", "Cirurgia salva.");
            return "redirect:/cirurgias.html";
        } catch (IllegalArgumentException | ConflitoException | NaoEncontradoException e) {
            model.addAttribute("erro", e.getMessage());
            return preencher(model, formulario, null, null, null, null, null, 0);
        }
    }

    @PostMapping("/{id}/situacao")
    public String alterarSituacao(@PathVariable long id, @RequestParam String situacao,
            RedirectAttributes redirect) {
        try {
            cirurgias.alterarSituacao(id, SituacaoCirurgia.valueOf(situacao));
            redirect.addFlashAttribute("mensagem", "Situação atualizada.");
        } catch (IllegalArgumentException | ConflitoException | NaoEncontradoException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/cirurgias.html";
    }

    private String preencher(Model model, CirurgiaForm formulario, LocalDate data, Long pacienteId,
            Long profissionalId, Long salaId, SituacaoCirurgia situacao, int pagina) {
        var filtradas = cirurgias.listar(data, pacienteId, profissionalId, salaId, situacao);
        int total = filtradas.size();
        int ultima = total == 0 ? 0 : (total - 1) / TAMANHO_PAGINA;
        int atual = Math.max(0, Math.min(pagina, ultima));
        int inicio = atual * TAMANHO_PAGINA;
        int fim = Math.min(inicio + TAMANHO_PAGINA, total);

        Map<Long, String> nomesPacientes = new TreeMap<>();
        pacientes.listar().forEach(p -> nomesPacientes.put(p.getId(),
            p.getNome() == null || p.getNome().isBlank() ? "Paciente #" + p.getId() : p.getNome()));
        Map<Long, String> nomesProfissionais = new TreeMap<>();
        profissionais.listar(null, CategoriaProfissional.CIRURGIAO, null).forEach(p -> nomesProfissionais.put(p.getId(), p.getNome()));
        Map<Long, String> nomesSalas = new TreeMap<>();
        salas.listar().forEach(s -> nomesSalas.put(s.getId(), s.getNome()));

        model.addAttribute("cirurgias", filtradas.subList(inicio, fim));
        model.addAttribute("nomesPacientes", nomesPacientes);
        model.addAttribute("nomesProfissionais", nomesProfissionais);
        model.addAttribute("nomesSalas", nomesSalas);
        model.addAttribute("cirurgioes", profissionais.listar(null, CategoriaProfissional.CIRURGIAO, null));
        model.addAttribute("salas", salas.listar());
        model.addAttribute("situacoes", SituacaoCirurgia.values());
        model.addAttribute("formulario", formulario);
        model.addAttribute("filtroData", data);
        model.addAttribute("filtroPaciente", pacienteId);
        model.addAttribute("filtroProfissional", profissionalId);
        model.addAttribute("filtroSala", salaId);
        model.addAttribute("filtroSituacao", situacao);
        model.addAttribute("pagina", atual);
        model.addAttribute("ultimaPagina", ultima);
        model.addAttribute("total", total);
        model.addAttribute("inicio", total == 0 ? 0 : inicio + 1);
        model.addAttribute("fim", fim);
        model.addAttribute("tamanhoPagina", TAMANHO_PAGINA);
        return "cirurgias";
    }
}
