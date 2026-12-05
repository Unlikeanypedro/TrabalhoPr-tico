# Cirurgias

Agendamento cirúrgico com persistência no mesmo banco H2 dos demais módulos, API REST em `/cirurgias` e tela Thymeleaf em `/cirurgias.html`.

## Regras de negócio

1. Paciente e cirurgião são obrigatórios e precisam existir; o profissional precisa ser da categoria **CIRURGIAO** (409 caso contrário).
2. Sala e procedimento são obrigatórios; espaços nas extremidades são removidos.
3. Início e término são obrigatórios e o término precisa ser posterior ao início.
4. A cirurgia ocupa o intervalo `[início, fim)`, com o fim exclusivo.
5. Não pode haver sobreposição, no mesmo período, de **sala**, **paciente** ou **cirurgião** (409).
6. A agenda de consultas é consultada nos dois sentidos: uma consulta no período impede a cirurgia e uma cirurgia impede agendar consulta no intervalo (409 via `AtendimentoIndisponivelException`).
7. Só cirurgia **AGENDADA** pode ser editada, realizada ou cancelada. Cirurgia **REALIZADA** ou **CANCELADA** não muda mais.
8. Não há exclusão: o registro permanece no histórico; use o cancelamento.

## Endpoints

| Método | Caminho | Operação |
| --- | --- | --- |
| GET | `/cirurgias?pacienteId=&profissionalId=&situacao=&data=AAAA-MM-DD` | Listar com filtros opcionais e combináveis |
| GET | `/cirurgias/{id}` | Buscar uma cirurgia |
| POST | `/cirurgias` | Agendar, com resposta 201 e `Location` |
| PUT | `/cirurgias/{id}` | Atualizar cirurgia agendada |
| PATCH | `/cirurgias/{id}/cancelar` | Cancelar cirurgia agendada |
| PATCH | `/cirurgias/{id}/realizar` | Marcar como realizada |

Exemplo de agendamento:

```json
{
  "pacienteId": 1,
  "profissionalId": 5,
  "sala": "Sala 1",
  "inicio": "2026-06-10T08:00:00",
  "fim": "2026-06-10T10:00:00",
  "procedimento": "Colecistectomia",
  "observacoes": "Jejum a partir da meia-noite."
}
```

Erros retornam JSON com `mensagem`: 400 para dados inválidos, 404 para paciente/profissional/cirurgia inexistente e 409 para categoria incompatível, conflito de sala/paciente/cirurgião, choque com consulta ou transição de situação inválida.

## Armazenamento

`CirurgiaRepositoryJdbc` usa a tabela `sprint3_cirurgia` e a sequência `sprint3_cirurgia_seq`, criadas por `db/cirurgias.sql`. O script está em `spring.sql.init.schema-locations` nas configurações de aplicação e de testes.

`AgendaCirurgicaRepositorio` implementa `AgendaCirurgica` lendo o repositório de cirurgias. Assim o módulo de consultas enxerga a agenda cirúrgica sem depender do `CirurgiaService`, evitando dependência circular.

## Tela

`/cirurgias.html` lista as cirurgias com filtros por paciente, cirurgião, situação e data, e oferece:

- formulário de agendamento/edição com seletores de paciente e cirurgião (somente profissionais da categoria Cirurgião);
- ações de editar, marcar como realizada e cancelar (com confirmação);
- mensagens de sucesso e de erro das regras de negócio.

## Diagrama de classes

```mermaid
classDiagram
    class Cirurgia {
        -long id
        -long pacienteId
        -long profissionalId
        -String sala
        -LocalDateTime inicio
        -LocalDateTime fim
        -String procedimento
        -String observacoes
        -SituacaoCirurgia situacao
        +cancelar() void
        +realizar() void
        +atualizar(...) void
    }
    class SituacaoCirurgia {
        <<enumeration>>
        AGENDADA
        REALIZADA
        CANCELADA
    }
    class CirurgiaRepository {
        <<interface>>
        +proximoId() long
        +listar() List
        +buscarPorId(id) Optional
        +salvar(cirurgia) void
    }
    class CirurgiaService {
        +registrar(...) Cirurgia
        +atualizar(...) Cirurgia
        +cancelar(id) Cirurgia
        +realizar(id) Cirurgia
        +listar(...) List
        +buscar(id) Cirurgia
    }
    class AgendaCirurgicaRepositorio {
        +possuiConflito(pacienteId, profissionalId, horario) boolean
    }
    Cirurgia --> SituacaoCirurgia
    CirurgiaService --> CirurgiaRepository
    CirurgiaService --> AgendaService
    AgendaCirurgicaRepositorio ..|> AgendaCirurgica
    AgendaCirurgicaRepositorio --> CirurgiaRepository
    CirurgiaRepository <|.. CirurgiaRepositoryJdbc
    CirurgiaRepository <|.. CirurgiaRepositoryEmMemoria
```

## Verificação

- `CirurgiaServiceTest` cobre agendamento, filtros, validações, categoria do cirurgião, choques de sala/paciente/cirurgião, conflito com consultas e transições de situação.
- `CirurgiaApiTest` cobre os contratos HTTP (201 com `Location`, 200, 400, 404 e 409) e o ciclo até o cancelamento.
- `CirurgiaViewTest` não existe separadamente: a tela é coberta pela entrega do template e pelos testes de API/serviço; abra `http://localhost:5000/cirurgias.html` para conferir o formulário e os filtros.

Execute `mvn clean test` e inicie a aplicação para usar a tela.
