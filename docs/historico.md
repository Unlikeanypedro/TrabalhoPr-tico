# Histórico médico

Tela Thymeleaf em `/historico.html` que reúne, para um paciente selecionado, os dados cadastrais, as consultas, as internações e as informações relevantes registradas nos demais módulos.

## Funcionamento

1. A página sempre carrega a lista de pacientes cadastrados no `PacienteService`.
2. O paciente é escolhido no formulário (`GET /historico.html?pacienteId={id}`); sem o parâmetro, a página apenas orienta a seleção. Os parâmetros opcionais `inicio` e `fim` (`AAAA-MM-DD`) filtram o período: consultas pela data agendada e internações por sobreposição com o intervalo. Data inicial posterior à final retorna 400.
3. Com o paciente selecionado, a tela exibe:
   - **Dados do paciente**: nome, CPF formatado (`000.000.000-00`), data de nascimento, telefone, e-mail, endereço, cidade/UF e CEP. Campos vazios aparecem como `—`.
   - **Consultas**: todas as consultas do paciente, da mais recente para a mais antiga, com data, horário, profissional (nome e especialidade), tipo, situação e motivo.
   - **Internações**: todas as internações do paciente, da mais recente para a mais antiga, com entrada, alta prevista, alta efetiva, número do quarto, profissional responsável e situação.
   - **Informações relevantes**: observações registradas nas consultas e nas internações, ordenadas da mais recente para a mais antiga. Cada linha de observação de internação vira um item; a data usada é a da alta efetiva, quando existir, ou a da entrada.
4. Paciente inexistente retorna 404; identificador inválido retorna 400.
5. A tela oferece **Imprimir** (usa os estilos `@media print`, escondendo menu, filtros e botões) e **Exportar CSV** (`GET /historico.html/csv?pacienteId=&inicio=&fim=`), com BOM UTF-8 e separador `;` para abrir no Excel. O CSV exige `pacienteId` (400 sem ele) e contém os dados do paciente e as linhas de consultas e internações do período.

Nada é gravado pela tela: ela é somente leitura e usa os repositórios dos módulos de pacientes, consultas e internações. Por isso, qualquer consulta ou internação criada pelas telas/API aparece automaticamente no histórico.

## Consultas usadas

| Operação | Origem |
| --- | --- |
| Listar pacientes | `PacienteService.listar()` |
| Buscar paciente | `PacienteService.buscar(id)` |
| Consultas do paciente | `PacienteService.listarConsultas(id)` |
| Internações do paciente | `InternacaoService.listar(pacienteId, null, null, null)` |
| Nomes dos profissionais | `ProfissionalService.listar(null, null, null)` |
| Exportação CSV | `GET /historico.html/csv` |

## Diagrama de classes

```mermaid
classDiagram
    class HistoricoViewController {
        +historico(pacienteId, model) String
    }
    class PacienteService {
        +listar() List
        +buscar(id) Paciente
        +listarConsultas(id) List
    }
    class InternacaoService {
        +listar(pacienteId, profissionalId, quartoId, situacao) List
    }
    class ProfissionalService {
        +listar(nome, categoria, especialidade) List
    }
    class HistoricoViewController.InformacaoRelevante {
        +LocalDate data
        +String texto
    }
    HistoricoViewController --> PacienteService
    HistoricoViewController --> InternacaoService
    HistoricoViewController --> ProfissionalService
```

## Verificação

`HistoricoViewTest` cobre:

- entrega de `/historico.html` sem paciente selecionado, com a lista de pacientes no `select`;
- renderização dos dados do paciente, da consulta, da internação e das informações relevantes;
- filtro por período, presença dos botões de impressão/exportação e conteúdo do CSV;
- retorno 404 para paciente inexistente e 400 para período inválido ou CSV sem paciente.

Execute `mvn test` e abra `http://localhost:5000/historico.html` após iniciar a aplicação.
