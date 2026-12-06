# Indicadores (Sprint 3)

Os indicadores aparecem no Painel (`/index.html`, seção "Indicadores") e na API em `GET /indicadores`.
Os cálculos ficam no `IndicadorService`.

## O que é calculado

| Indicador | Como é contado |
|---|---|
| Consultas realizadas no período | Consultas com situação `CONCLUIDA` cuja data está dentro do período |
| Atendimentos por modalidade | Consultas (Rotina, Especializada e Emergência) e cirurgias do período. Todas as modalidades aparecem, mesmo com zero |
| Atendimentos por profissional | Os mesmos atendimentos, agrupados pelo profissional responsável, do maior para o menor |
| Quartos disponíveis e ocupados | Mesma regra da tela de Quartos: disponível é o quarto com vaga, ocupado é o quarto lotado |

Atendimentos são as consultas e as cirurgias. Ficam de fora as consultas canceladas, as marcadas como "não compareceu" e as cirurgias canceladas.
Internação não entra nessa conta porque não é uma modalidade de atendimento no modelo do sistema.

O período é opcional e os dois dias informados entram na conta. Sem `inicio`, conta desde o primeiro registro; sem `fim`, até o último.
A contagem de quartos mostra a situação atual e não depende do período.

## Interfaces funcionais

Todos os indicadores de contagem passam pelo mesmo método genérico:

```java
public static <T, K> Map<K, Long> contar(Collection<T> itens, Predicate<? super T> filtro,
        Function<? super T, ? extends K> agrupador)
```

O `Predicate` diz quais itens entram na conta (por exemplo, só os do período) e a `Function` diz como agrupar (por modalidade, por profissional ou pela situação do quarto).
Assim, um indicador novo é só uma combinação diferente de filtro e agrupamento, sem um método novo de contagem.
O período também é um `Predicate<LocalDate>`, e as consultas realizadas são filtradas combinando dois predicados com `and`.

## API

`GET /indicadores?inicio=2026-12-01&fim=2026-12-31`

```json
{
  "inicio": "2026-12-01",
  "fim": "2026-12-31",
  "consultasRealizadas": 12,
  "atendimentosPorModalidade": {"Rotina": 7, "Especializada": 3, "Emergência": 2, "Cirurgia": 1},
  "atendimentosPorProfissional": [
    {"profissionalId": 1, "nome": "Dra. Ana", "quantidade": 8},
    {"profissionalId": 3, "nome": "Dr. Carlos", "quantidade": 5}
  ],
  "quartosDisponiveis": 4,
  "quartosOcupados": 1
}
```

Erros (status 400, `{"mensagem": "..."}`): fim do período anterior ao início, ou data fora do formato `AAAA-MM-DD`.

## Testes

- `IndicadorServiceTest`: cada indicador, período, modalidades zeradas, exclusão dos cancelados e o método `contar` recebendo filtro e agrupamento.
- `IndicadorApiTest`: resposta da API, quartos disponíveis e ocupados, período inválido e a seção de indicadores no Painel.
