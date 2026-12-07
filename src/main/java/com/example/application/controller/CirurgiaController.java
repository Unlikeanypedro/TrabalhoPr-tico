package com.example.application.controller;

import com.example.application.dto.CirurgiaAtualizacaoRequest;
import com.example.application.dto.CirurgiaRequest;
import com.example.application.dto.CirurgiaSituacaoRequest;
import com.example.application.model.Cirurgia;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.service.CirurgiaService;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cirurgias")
public class CirurgiaController {
    private final CirurgiaService service;

    public CirurgiaController(CirurgiaService service) {
        this.service = service;
    }

    @GetMapping
    public List<Cirurgia> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) Long pacienteId,
            @RequestParam(required = false) Long profissionalId,
            @RequestParam(required = false) Long salaId,
            @RequestParam(required = false) SituacaoCirurgia situacao,
            @RequestParam(defaultValue = CirurgiaService.ORDEM_PADRAO) String ordem) {
        return service.listar(data, pacienteId, profissionalId, salaId, situacao, ordem);
    }

    @GetMapping("/{id}")
    public Cirurgia buscar(@PathVariable long id) {
        return service.buscar(id);
    }

    @PostMapping
    public ResponseEntity<Cirurgia> agendar(@RequestBody CirurgiaRequest dados) {
        dados.validar();
        Cirurgia cirurgia = service.agendar(dados.pacienteId(), dados.profissionalId(), dados.salaId(),
            dados.inicio(), dados.fim(), dados.areaCirurgica(), dados.descricao());
        return ResponseEntity.created(URI.create("/cirurgias/" + cirurgia.getId())).body(cirurgia);
    }

    @PutMapping("/{id}")
    public Cirurgia reagendar(@PathVariable long id, @RequestBody CirurgiaAtualizacaoRequest dados) {
        dados.validar();
        return service.reagendar(id, dados.profissionalId(), dados.salaId(), dados.inicio(), dados.fim(),
            dados.areaCirurgica(), dados.descricao());
    }

    @PatchMapping("/{id}/situacao")
    public Cirurgia alterarSituacao(@PathVariable long id, @RequestBody CirurgiaSituacaoRequest dados) {
        dados.validar();
        return service.alterarSituacao(id, dados.situacao());
    }
}
