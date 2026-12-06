package com.example.application.controller;

import com.example.application.dto.IndicadoresResponse;
import com.example.application.service.IndicadorService;
import com.example.application.service.ProfissionalService;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/indicadores")
public class IndicadorController {
    private final IndicadorService service;
    private final ProfissionalService profissionais;

    public IndicadorController(IndicadorService service, ProfissionalService profissionais) {
        this.service = service;
        this.profissionais = profissionais;
    }

    @GetMapping
    public IndicadoresResponse consultar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return IndicadoresResponse.de(service, inicio, fim, nomesProfissionais());
    }

    private Map<Long, String> nomesProfissionais() {
        return profissionais.listar(null, null, null).stream()
            .collect(Collectors.toMap(profissional -> profissional.getId(), profissional -> profissional.getNome(),
                (primeiro, segundo) -> primeiro));
    }
}
