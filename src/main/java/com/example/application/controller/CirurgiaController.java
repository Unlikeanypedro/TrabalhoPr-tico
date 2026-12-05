package com.example.application.controller;

import com.example.application.dto.CirurgiaForm;
import com.example.application.dto.CirurgiaResponse;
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

    public CirurgiaController(CirurgiaService service) { this.service = service; }

    @GetMapping
    public List<CirurgiaResponse> listar(@RequestParam(required = false) Long pacienteId,
            @RequestParam(required = false) Long profissionalId,
            @RequestParam(required = false) SituacaoCirurgia situacao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.listar(pacienteId, profissionalId, situacao, data).stream()
            .map(CirurgiaResponse::de).toList();
    }

    @GetMapping("/{id}")
    public CirurgiaResponse buscar(@PathVariable long id) {
        return CirurgiaResponse.de(service.buscar(id));
    }

    @PostMapping
    public ResponseEntity<CirurgiaResponse> registrar(@RequestBody CirurgiaForm dados) {
        var cirurgia = service.registrar(dados.getPacienteId(), dados.getProfissionalId(),
            dados.getSala(), dados.getInicio(), dados.getFim(), dados.getProcedimento(),
            dados.getObservacoes());
        return ResponseEntity.created(URI.create("/cirurgias/" + cirurgia.getId()))
            .body(CirurgiaResponse.de(cirurgia));
    }

    @PutMapping("/{id}")
    public CirurgiaResponse atualizar(@PathVariable long id, @RequestBody CirurgiaForm dados) {
        return CirurgiaResponse.de(service.atualizar(id, dados.getPacienteId(),
            dados.getProfissionalId(), dados.getSala(), dados.getInicio(), dados.getFim(),
            dados.getProcedimento(), dados.getObservacoes()));
    }

    @PatchMapping("/{id}/cancelar")
    public CirurgiaResponse cancelar(@PathVariable long id) {
        return CirurgiaResponse.de(service.cancelar(id));
    }

    @PatchMapping("/{id}/realizar")
    public CirurgiaResponse realizar(@PathVariable long id) {
        return CirurgiaResponse.de(service.realizar(id));
    }
}
