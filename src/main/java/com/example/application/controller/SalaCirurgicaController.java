package com.example.application.controller;

import com.example.application.dto.SalaCirurgicaRequest;
import com.example.application.model.SalaCirurgica;
import com.example.application.service.SalaCirurgicaService;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/salas-cirurgicas")
public class SalaCirurgicaController {
    private final SalaCirurgicaService service;

    public SalaCirurgicaController(SalaCirurgicaService service) {
        this.service = service;
    }

    @GetMapping
    public List<SalaCirurgica> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public SalaCirurgica buscar(@PathVariable long id) {
        return service.buscar(id);
    }

    @PostMapping
    public ResponseEntity<SalaCirurgica> criar(@RequestBody SalaCirurgicaRequest dados) {
        SalaCirurgica sala = service.criar(dados.nome());
        return ResponseEntity.created(URI.create("/salas-cirurgicas/" + sala.getId())).body(sala);
    }

    @PutMapping("/{id}")
    public SalaCirurgica atualizar(@PathVariable long id, @RequestBody SalaCirurgicaRequest dados) {
        return service.atualizar(id, dados.nome());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
