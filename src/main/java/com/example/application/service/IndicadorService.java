package com.example.application.service;

import com.example.application.model.Consulta;
import com.example.application.model.Quarto;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.SituacaoQuarto;
import com.example.application.model.TipoConsulta;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class IndicadorService {
    public static final String CIRURGIA = "Cirurgia";
    public static final List<String> MODALIDADES = List.of(
        TipoConsulta.ROTINA.getDescricao(),
        TipoConsulta.ESPECIALIZADA.getDescricao(),
        TipoConsulta.EMERGENCIA.getDescricao(),
        CIRURGIA
    );

    private static final Predicate<Consulta> CONSULTA_REALIZADA =
        consulta -> consulta.getSituacao() == SituacaoConsulta.CONCLUIDA;
    private static final Predicate<Consulta> CONSULTA_VALIDA =
        consulta -> consulta.getSituacao() != SituacaoConsulta.CANCELADA
            && consulta.getSituacao() != SituacaoConsulta.NAO_COMPARECEU;

    private record Atendimento(String modalidade, long profissionalId, LocalDate data) {}

    private final ConsultaService consultas;
    private final CirurgiaService cirurgias;
    private final QuartoService quartos;

    public IndicadorService(ConsultaService consultas, CirurgiaService cirurgias, QuartoService quartos) {
        this.consultas = consultas;
        this.cirurgias = cirurgias;
        this.quartos = quartos;
    }

    public static <T, K> Map<K, Long> contar(Collection<T> itens, Predicate<? super T> filtro,
            Function<? super T, ? extends K> agrupador) {
        return itens.stream().filter(filtro)
            .collect(Collectors.groupingBy(agrupador, Collectors.counting()));
    }

    public long consultasRealizadas(LocalDate inicio, LocalDate fim) {
        Predicate<LocalDate> periodo = periodo(inicio, fim);
        Predicate<Consulta> noPeriodo = consulta -> periodo.test(consulta.getDataHora().toLocalDate());
        return todasAsConsultas().stream().filter(CONSULTA_REALIZADA.and(noPeriodo)).count();
    }

    public Map<String, Long> atendimentosPorModalidade(LocalDate inicio, LocalDate fim) {
        Map<String, Long> contagem = contarAtendimentos(inicio, fim, Atendimento::modalidade);
        Map<String, Long> resultado = new LinkedHashMap<>();
        MODALIDADES.forEach(modalidade -> resultado.put(modalidade, contagem.getOrDefault(modalidade, 0L)));
        return resultado;
    }

    public Map<Long, Long> atendimentosPorProfissional(LocalDate inicio, LocalDate fim) {
        Map<Long, Long> contagem = contarAtendimentos(inicio, fim, Atendimento::profissionalId);
        return contagem.entrySet().stream()
            .sorted(Map.Entry.<Long, Long>comparingByValue(Comparator.reverseOrder())
                .thenComparing(Map.Entry.comparingByKey()))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                (primeiro, segundo) -> primeiro, LinkedHashMap::new));
    }

    public Map<SituacaoQuarto, Long> quartosPorSituacao() {
        Map<SituacaoQuarto, Long> contagem = contar(quartos.listar(null, null, null), quarto -> true,
            Quarto::getSituacao);
        Map<SituacaoQuarto, Long> resultado = new EnumMap<>(SituacaoQuarto.class);
        for (SituacaoQuarto situacao : SituacaoQuarto.values()) {
            resultado.put(situacao, contagem.getOrDefault(situacao, 0L));
        }
        return resultado;
    }

    public static Predicate<LocalDate> periodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("O fim do período não pode ser anterior ao início.");
        }
        return data -> (inicio == null || !data.isBefore(inicio)) && (fim == null || !data.isAfter(fim));
    }

    private <K> Map<K, Long> contarAtendimentos(LocalDate inicio, LocalDate fim,
            Function<Atendimento, K> agrupador) {
        Predicate<LocalDate> periodo = periodo(inicio, fim);
        return contar(atendimentos(), atendimento -> periodo.test(atendimento.data()), agrupador);
    }

    private List<Atendimento> atendimentos() {
        Stream<Atendimento> deConsultas = todasAsConsultas().stream().filter(CONSULTA_VALIDA)
            .map(consulta -> new Atendimento(consulta.getTipo().getDescricao(), consulta.getMedico().id(),
                consulta.getDataHora().toLocalDate()));
        Stream<Atendimento> deCirurgias = cirurgias.listar(null, null, null, null).stream()
            .filter(cirurgia -> cirurgia.getSituacao() != SituacaoCirurgia.CANCELADA)
            .map(cirurgia -> new Atendimento(CIRURGIA, cirurgia.getProfissionalId(),
                cirurgia.getInicio().toLocalDate()));
        return Stream.concat(deConsultas, deCirurgias).toList();
    }

    private List<Consulta> todasAsConsultas() {
        return consultas.listar(null, null, null, null, null, "data-asc");
    }
}
