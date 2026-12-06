package com.example.application.controller;

import com.example.application.dto.ConsultaResponse;
import com.example.application.model.Paciente;
import com.example.application.service.PacienteService;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/pacientes")
public class PacienteController {

    private final PacienteService service;
    public PacienteController(PacienteService service) { this.service = service; }

    @GetMapping
    public List<Paciente> listar(@RequestParam(required = false) String nome,
            @RequestParam(required = false) String cpf,
            @RequestParam(required = false) String cidade,
            @RequestParam(defaultValue = "nome-asc") String ordem) {
        return service.listar(nome, cpf, cidade, ordem);
    }

    @GetMapping("/{id}")
    public Paciente buscar(@PathVariable long id) {
        return service.buscar(id);
    }

    @GetMapping("/{id}/consultas")
    public List<ConsultaResponse> consultas(@PathVariable long id) {
        return service.listarConsultas(id).stream().map(ConsultaResponse::de).toList();
    }

    @PostMapping
    public ResponseEntity<Paciente> criar(@RequestBody Paciente dados) {
        var paciente = service.cadastrar(dados);
        return ResponseEntity.created(URI.create("/pacientes/" + paciente.getId())).body(paciente);
    }

    @PutMapping("/{id}")
    public Paciente atualizar(@PathVariable long id, @RequestBody Paciente dados) {
        return service.atualizar(id, dados);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}