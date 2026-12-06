# Pacientes (Sprint 3)

Cadastro de pacientes persistido no mesmo banco H2 dos demais módulos (modo PostgreSQL), com API REST em `/pacientes` e tela Thymeleaf em `/pacientes.html`.

## Regras de negócio

1. Nome é obrigatório e não aceita texto em branco; espaços nas extremidades são removidos.
2. CPF é opcional, mas quando informado precisa ter 11 dígitos. Pontuação é ignorada e o valor é gravado apenas com dígitos (`390.533.447-05` → `39053344705`).
3. CPF é único: cadastrar ou atualizar para um CPF já usado por outro paciente retorna 409.
4. Os demais campos (data de nascimento, telefone, e-mail e endereço) são opcionais.
5. A atualização (`PUT`) substitui o cadastro completo; campos omitidos ficam vazios.
6. Paciente com consulta ou internação registrada não pode ser excluído (409). O histórico é preservado.
7. Ordenações aceitas: `nome-asc` (padrão), `nome-desc` e `recentes` (maior ID primeiro). Qualquer outro valor retorna 400.

## Endpoints

| Método | Caminho | Operação |
| --- | --- | --- |
| GET | `/pacientes?nome=ana&cpf=39053344705&cidade=betim&ordem=nome-asc` | Listar e filtrar; todos os parâmetros são opcionais e combináveis |
| GET | `/pacientes/{id}` | Obter um paciente |
| GET | `/pacientes/{id}/consultas` | Histórico de consultas do paciente, da mais recente para a mais antiga |
| POST | `/pacientes` | Cadastrar, com resposta 201 e `Location` |
| PUT | `/pacientes/{id}` | Atualizar o cadastro completo |
| DELETE | `/pacientes/{id}` | Excluir cadastro sem vínculos |

Exemplo de cadastro:

```json
{
  "nome": "Mariana Alves Ribeiro",
  "cpf": "390.533.447-05",
  "dataNascimento": "1988-04-17",
  "telefone": "(31) 98888-1234",
  "email": "mariana@exemplo.com",
  "logradouro": "Rua das Flores",
  "numero": "120",
  "bairro": "Centro",
  "cidade": "Betim",
  "uf": "MG",
  "cep": "32500-000"
}
```

Erros retornam JSON com `mensagem`: 400 para dados inválidos ou JSON malformado, 404 para paciente inexistente e 409 para CPF duplicado ou exclusão com vínculos. Datas no formato `AAAA-MM-DD`.

## Armazenamento

`PacienteRepositoryJdbc` usa a tabela `sprint3_paciente` e a sequência `sprint3_paciente_seq`, criadas por `db/pacientes.sql`. O script está incluído em `spring.sql.init.schema-locations` nas configurações de aplicação e de testes.

`PacienteRepositoryEmMemoria` é usado apenas nos testes unitários; não é um bean do contexto Spring.

O histórico de consultas é lido do `ConsultaRepository`, o mesmo usado pelo módulo de consultas. Por isso as consultas criadas pela tela de consultas aparecem automaticamente na ficha do paciente.

## Tela

`/pacientes.html` é entregue pelo `PaginasHospitalConfig` e opera pela API por meio de `js/pacientes.js`: filtros por nome, CPF e cidade com ordenação, tabela de resultados, formulário completo de cadastro/edição, exclusão com confirmação e painel de histórico de consultas. Nenhum dado é renderizado no servidor.

## Diagrama de classes

```mermaid
classDiagram
    class Paciente {
        -long id
        -String nome
        -String cpf
        -LocalDate dataNascimento
        -String telefone
        -String email
        -String logradouro
        -String numero
        -String bairro
        -String cidade
        -String uf
        -String cep
    }
    class PacienteRepository {
        <<interface>>
        +proximoId() long
        +listar() List
        +buscarPorId(id) Optional
        +salvar(paciente) Paciente
        +excluir(id) void
    }
    class PacienteService {
        +listar(nome, cpf, cidade, ordem) List
        +buscar(id) Paciente
        +listarConsultas(id) List
        +cadastrar(dados) Paciente
        +atualizar(id, dados) Paciente
        +excluir(id) void
    }
    PacienteController --> PacienteService
    PacienteService --> PacienteRepository
    PacienteService --> ConsultaRepository : histórico e vínculos
    PacienteService --> InternacaoRepository : vínculos
    PacienteRepository <|.. PacienteRepositoryJdbc
    PacienteRepository <|.. PacienteRepositoryEmMemoria
```

## Verificação

- `PacienteServiceTest` cobre CRUD, filtros combinados, ordenações, CPF duplicado, validações, histórico e bloqueio de exclusão por vínculo.
- `PacienteApiTest` cobre os contratos HTTP (201 com `Location`, 200, 204, 400, 404 e 409), filtros, atualização e histórico pela API.
- `PacienteViewTest` cobre a entrega de `/pacientes.html`, do JavaScript e do CSS, garantindo que os campos do formulário e as chamadas da API estão presentes.

Execute `mvn test` e abra `http://localhost:5000/pacientes.html` após iniciar a aplicação.
