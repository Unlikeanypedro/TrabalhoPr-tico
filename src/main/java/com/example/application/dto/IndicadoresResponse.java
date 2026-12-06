package com.example.application.dto;

import com.example.application.model.SituacaoQuarto;
import com.example.application.service.IndicadorService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record IndicadoresResponse(
    LocalDate inicio,
    LocalDate fim,
    long consultasRealizadas,
    Map<String, Long> atendimentosPorModalidade,
    List<AtendimentosDoProfissional> atendimentosPorProfissional,
    long quartosDisponiveis,
    long quartosOcupados
) {
    public record AtendimentosDoProfissional(long profissionalId, String nome, long quantidade) {}

    public static IndicadoresResponse de(IndicadorService service, LocalDate inicio, LocalDate fim,
            Map<Long, String> nomesProfissionais) {
        Map<SituacaoQuarto, Long> quartos = service.quartosPorSituacao();
        List<AtendimentosDoProfissional> porProfissional = service.atendimentosPorProfissional(inicio, fim)
            .entrySet().stream()
            .map(item -> new AtendimentosDoProfissional(item.getKey(),
                nomesProfissionais.getOrDefault(item.getKey(), "Profissional #" + item.getKey()),
                item.getValue()))
            .toList();
        return new IndicadoresResponse(inicio, fim, service.consultasRealizadas(inicio, fim),
            service.atendimentosPorModalidade(inicio, fim), porProfissional,
            quartos.get(SituacaoQuarto.DISPONIVEL), quartos.get(SituacaoQuarto.OCUPADO));
    }
}
