# Cirurgias (agendamento)

Agendamento de cirurgias sobre o cadastro de profissionais existente, com validação da habilitação do cirurgião e da disponibilidade da sala. A verificação de choques com consultas usa a agenda descrita em `agenda.md`.

## Regras

1. Paciente, profissional e sala precisam existir (404).
2. O profissional precisa ser `CIRURGIAO` e estar habilitado para a área cirúrgica informada: ela deve coincidir com a **área cirúrgica** ou com a **especialidade** do cadastro, sem distinguir maiúsculas, acentos ou espaços nas pontas (400).
3. A cirurgia ocupa `[inicio, fim)`, com fim exclusivo, e `fim` deve ser posterior a `inicio`.
4. A sala não pode ter outra cirurgia ativa que se sobreponha ao intervalo (409, `SalaIndisponivelException`).
5. Paciente e profissional não podem ter outra cirurgia ativa que se sobreponha (409, `AtendimentoIndisponivelException`).
6. Paciente e profissional não podem ter consulta agendada, confirmada ou em atendimento dentro do intervalo (409). A consulta exatamente no `fim` é permitida.
7. Em contrapartida, uma consulta não pode ser marcada em horário coberto por cirurgia ativa do paciente ou do profissional.
8. "Ativa" = `AGENDADA` ou `EM_ANDAMENTO`. `CONCLUIDA` e `CANCELADA` liberam paciente, profissional e sala.
9. Só cirurgia `AGENDADA` pode ser reagendada. O paciente não muda. Transições: `AGENDADA → EM_ANDAMENTO | CANCELADA`, `EM_ANDAMENTO → CONCLUIDA | CANCELADA`.
10. Profissional com cirurgia (em qualquer situação) não pode ser excluído nem ter categoria, especialidade ou área cirúrgica alteradas. Sala com cirurgia não pode ser excluída.

## Integração com a agenda de consultas

| Operação | Caminho no código |
| --- | --- |
| Agendar / reagendar | `CirurgiaService` → `AgendaService.reservarCirurgia(...)` (consulta os choques com consultas e grava na mesma transação, com a agenda bloqueada) |
| Cancelar, iniciar, concluir | `CirurgiaService` → `AgendaService.alterar(...)` |
| Consulta × cirurgia | `AgendaService.validarConsulta` → `AgendaCirurgicaPadrao.possuiConflito` → `CirurgiaRepository.existeReservaNoHorario` |

Choques entre cirurgias (sala, paciente, profissional) e a leitura da reserva atual em reagendamentos são verificados dentro da operação bloqueada. As tabelas `sprint3_cirurgia` e `sprint3_sala_cirurgica` ficam no mesmo banco das consultas (`db/cirurgias.sql`).

## API

| Método | Caminho | Operação |
| --- | --- | --- |
| GET | `/cirurgias?data=AAAA-MM-DD&pacienteId=&profissionalId=&salaId=&situacao=&ordem=` | Listar (filtros opcionais). `ordem`: `inicio-asc` (padrão), `inicio-desc` ou `situacao` |
| GET | `/cirurgias/{id}` | Detalhes |
| POST | `/cirurgias` | Agendar (201 + `Location`) |
| PUT | `/cirurgias/{id}` | Reagendar / corrigir (só `AGENDADA`) |
| PATCH | `/cirurgias/{id}/situacao` | Alterar situação |
| GET / POST | `/salas-cirurgicas` | Listar / cadastrar sala |
| GET / PUT / DELETE | `/salas-cirurgicas/{id}` | Detalhes / renomear / excluir |

Não há DELETE de cirurgia: ela fica no histórico (use `CANCELADA`).

```json
{
  "pacienteId": 10,
  "profissionalId": 3,
  "salaId": 1,
  "inicio": "2026-11-20T10:00:00",
  "fim": "2026-11-20T12:00:00",
  "areaCirurgica": "Cirurgia do joelho",
  "descricao": "Artroscopia do joelho"
}
```

`PUT` aceita os mesmos campos, exceto `pacienteId`. `PATCH`: `{"situacao": "EM_ANDAMENTO"}`. Sala: `{"nome": "Sala 1"}`. Erros retornam `{"mensagem": "..."}`: 400 dados inválidos ou profissional não habilitado, 404 não encontrado, 409 conflito.

## Filtros e ordenação com interfaces funcionais

O `CirurgiaService` monta cada filtro informado como um `Predicate<Cirurgia>` e junta os critérios com `and`. As ordenações ficam num `Map<String, Comparator<Cirurgia>>`. O método `consultar(Predicate, Comparator)` aceita qualquer critério e ordem, então a API e a tela usam o mesmo caminho, sem um método para cada combinação.

## Classes

```mermaid
classDiagram
    class Cirurgia {
        -long id
        -long pacienteId
        -long profissionalId
        -long salaId
        -LocalDateTime inicio
        -LocalDateTime fim
        -String areaCirurgica
        -String descricao
        -SituacaoCirurgia situacao
        +reagendar(...)
        +alterarSituacao(destino)
        +sobrepoe(inicio, fim) boolean
    }
    class SalaCirurgica { -long id; -String nome }
    class SituacaoCirurgia { <<enum>> AGENDADA EM_ANDAMENTO CONCLUIDA CANCELADA }
    class Cirurgiao { +habilitadoPara(area) boolean }
    class CirurgiaService
    class AgendaService
    class AgendaCirurgica { <<interface>> }
    class AgendaCirurgicaPadrao
    class CirurgiaRepository { <<interface>> }
    Cirurgia --> SituacaoCirurgia
    Cirurgia --> SalaCirurgica
    Cirurgia --> Cirurgiao : profissionalId
    CirurgiaService --> AgendaService : reservarCirurgia / alterar
    CirurgiaService --> CirurgiaRepository
    AgendaService --> AgendaCirurgica
    AgendaCirurgicaPadrao ..|> AgendaCirurgica
    AgendaCirurgicaPadrao --> CirurgiaRepository
```

## Verificação

`CirurgiaServiceTest` cobre habilitação, existência dos vínculos, choques (sala, paciente, profissional, fim exclusivo), choques nos dois sentidos com consultas, reagendamento, situações, vínculos do profissional e salas. `CirurgiaApiTest` cobre os contratos HTTP sobre o banco H2.
