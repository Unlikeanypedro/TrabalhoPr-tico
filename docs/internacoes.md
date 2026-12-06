# Internações (Sprint 3)

Responsável: João Paulo

API REST em `/internacoes` e tela Thymeleaf em `/internacoes.html`. Os dados ficam no banco (`InternacaoRepositoryJdbc`, tabelas `sprint3_internacao` e `sprint3_estadia` em `db/quartos-internacoes.sql`).
A ocupação dos quartos é sempre feita pelo `QuartoService` (`registrarEntrada`, `registrarAlta` e `transferirOcupacao`), então a regra de vagas fica num lugar só. Cada operação roda numa transação: se uma regra falhar, nem a internação nem a ocupação do quarto são gravadas.

## Regras de negócio

1. Toda internação precisa de paciente, profissional responsável, quarto, data de entrada e data prevista de alta. Paciente e profissional precisam estar cadastrados.
2. A data de entrada não pode ser futura.
3. A data prevista de alta não pode ser anterior à data de entrada.
4. O quarto precisa ter vaga. Quarto lotado gera `QuartoSemVagasException`, e a ocupação nunca passa da capacidade máxima.
5. Um paciente não pode ter duas internações ativas ao mesmo tempo (`InternacaoSimultaneaException`).
6. Só internação `ATIVA` pode ser editada, transferida ou receber alta.
7. A alta não pode ser antes da entrada nem futura. Ela libera a vaga do quarto. Depois da alta a internação fica `FINALIZADA` e não muda mais (`SituacaoInternacao.permiteTransicaoPara`).
8. Na transferência, o quarto de destino precisa ser outro e ter vaga. A vaga do quarto antigo é liberada.
9. O histórico de quartos (`EstadiaQuarto`) guarda o quarto, a data de entrada e a data de saída de cada estadia, e continua disponível depois da alta.

## Exceções

| Exceção | Quando | Status na API |
|---|---|---|
| `QuartoSemVagasException` | Internar ou transferir para um quarto sem vagas | 409 |
| `InternacaoSimultaneaException` | Internar um paciente que já tem internação ativa | 409 |
| `ConflitoException` | Outras regras, como mexer numa internação finalizada | 409 |
| `NaoEncontradoException` | Paciente, profissional, quarto ou internação inexistente | 404 |
| `IllegalArgumentException` | Dados inválidos (datas, IDs, ordenação ou período) | 400 |

As duas primeiras estendem `ConflitoException`, então o tratamento de erro da API continua o mesmo.

## Filtros e ordenação com interfaces funcionais

O `InternacaoService` tem um único método `listar` para todas as combinações de filtro. Cada critério informado vira um `Predicate<Internacao>`, e os predicados são combinados com `and`. As ordenações ficam num `Map<String, Comparator<Internacao>>`, então trocar a ordem é só escolher outro `Comparator`, sem um método para cada caso. A API e a tela usam esse mesmo método.

Critérios de filtro: paciente, profissional responsável, quarto, situação e período de entrada (`entradaDesde` e `entradaAte`, com os dois dias inclusos).

| Ordenação (`ordem`) | Resultado |
|---|---|
| `entrada-desc` (padrão) | Entrada mais recente primeiro |
| `entrada-asc` | Entrada mais antiga primeiro |
| `alta-prevista` | Alta prevista mais próxima primeiro |
| `paciente` | Por ID do paciente |

Também existe `consultar(Predicate, Comparator)`, que recebe qualquer critério e ordem prontos (o teste `consultarRecebeCriterioEOrdemComoInterfacesFuncionais` mostra um exemplo).

## Endpoints

| Método | Caminho | Corpo (JSON) |
|---|---|---|
| GET | `/internacoes` | filtros opcionais na URL: `pacienteId`, `profissionalId`, `quartoId`, `situacao`, `entradaDesde`, `entradaAte`, `ordem` |
| GET | `/internacoes/{id}` | |
| POST | `/internacoes` | `pacienteId`, `profissionalId`, `quartoId`, `dataEntrada`, `dataPrevistaAlta`, `observacoes` |
| PUT | `/internacoes/{id}` | `profissionalId`, `dataPrevistaAlta`, `observacoes` e, opcionalmente, `quartoId` (transfere junto) |
| PATCH | `/internacoes/{id}/transferencia` | `quartoId` |
| PATCH | `/internacoes/{id}/alta` | `dataEfetivaAlta`, `observacoes` |

Exemplo: `GET /internacoes?situacao=ATIVA&entradaDesde=2026-12-01&entradaAte=2026-12-06&ordem=alta-prevista`

Erros (`{"mensagem": "..."}`): 400 dados inválidos, 404 não encontrado, 409 conflito com regra.
Datas no formato `AAAA-MM-DD`. Não há DELETE: internação faz parte do histórico do paciente.

## Testes

- `InternacaoServiceTest`: vagas, capacidade máxima, alta liberando o quarto, internação simultânea do mesmo paciente, transferência, filtros, período e ordenações.
- `InternacaoPersistenciaTest`: dados e histórico continuam depois de reiniciar, e uma falha ao gravar desfaz a ocupação.
- `InternacaoApiTest` e `InternacaoViewTest`: contrato HTTP e tela, incluindo filtro por período e ordenação.

## Trecho para o diagrama de classes (PlantUML)

```plantuml
class Internacao {
  -id: long
  -pacienteId: long
  -profissionalId: long
  -quartoId: long
  -dataEntrada: LocalDate
  -dataPrevistaAlta: LocalDate
  -dataEfetivaAlta: LocalDate
  -observacoes: String
  -situacao: SituacaoInternacao
  -historicoQuartos: List<EstadiaQuarto>
  +atualizar(profissionalId, dataPrevistaAlta, observacoes): void
  +transferirPara(novoQuartoId): void
  +registrarEstadia(quarto, data): void
  +darAlta(dataAlta, observacao): void
  +estaAtiva(): boolean
}

class EstadiaQuarto {
  -quartoId: long
  -numeroQuarto: int
  -dataEntrada: LocalDate
  -dataSaida: LocalDate
}

enum SituacaoInternacao {
  ATIVA
  FINALIZADA
  +permiteTransicaoPara(destino): boolean
}

class InternacaoService {
  +registrar(...): Internacao
  +listar(pacienteId, profissionalId, quartoId, situacao, entradaDesde, entradaAte, ordem): List<Internacao>
  +consultar(filtro: Predicate<Internacao>, ordem: Comparator<Internacao>): List<Internacao>
  +buscar(id): Internacao
  +editar(...): Internacao
  +transferir(id, novoQuartoId): Internacao
  +darAlta(id, dataAlta, observacoes): Internacao
}

interface InternacaoRepository
class InternacaoRepositoryJdbc
class InternacaoSimultaneaException
class ConflitoException

Internacao --> SituacaoInternacao
Internacao "1" *-- "*" EstadiaQuarto
InternacaoService --> InternacaoRepository
InternacaoRepositoryJdbc ..|> InternacaoRepository
InternacaoService --> QuartoService : registrarEntrada / registrarAlta
InternacaoSimultaneaException --|> ConflitoException
```
