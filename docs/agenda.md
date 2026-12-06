# Agenda de consultas e cirurgias

Consultas agendadas, confirmadas ou em atendimento ocupam a agenda do paciente e do profissional. A consulta ocupa o instante de início, com a precisão de microssegundos da coluna `data_hora`. Uma cirurgia ocupa o intervalo da hora de início até a hora de fim, com o fim exclusivo. Uma consulta no início da cirurgia conflita. Uma consulta exatamente no fim pode ser agendada.

## Integração com a agenda cirúrgica

- O módulo cirúrgico fornece o bean `AgendaCirurgicaRepositorio` (implementação de `AgendaCirurgica`). O método `possuiConflito` consulta as reservas que ocupam o horário informado e pertencem ao paciente **ou** ao profissional. Ele lê a agenda cirúrgica a partir do mesmo banco e da mesma transação das consultas.
- A criação e o reagendamento de cirurgias passam por `AgendaService.reservarCirurgia(pacienteId, profissionalId, inicio, fim, salvarReserva)`. O serviço verifica as consultas no intervalo e chama `salvarReserva` dentro da mesma transação, com a agenda bloqueada. O módulo cirúrgico trata nesse fluxo a disponibilidade da sala, os choques entre cirurgias e a habilitação do profissional.
- Alterações cirúrgicas que liberam horários passam por `AgendaService.alterar`. Em um reagendamento ou cancelamento, a leitura da reserva atual também fica dentro da operação bloqueada. O bloqueio é compartilhado entre as duas modalidades até o fim da transação. Se a operação já participa de uma transação, use o mesmo gerenciador e o isolamento `READ_COMMITTED`.
- `AtendimentoIndisponivelException` representa um conflito de agenda de paciente ou profissional. A API de consultas responde com HTTP 409. O módulo cirúrgico pode aplicar o mesmo tratamento.

O cadastro de procedimentos já realizados continua sendo histórico. As reservas cirúrgicas são fornecidas ao bean `AgendaCirurgica` por `AgendaCirurgicaPadrao` (ver `docs/cirurgias.md`).

## Filtros e ordenação de consultas

`GET /consultas` aceita `pacienteId`, `medicoId`, `data` (`AAAA-MM-DD`), `tipo` e `situacao` como filtros combináveis. Um ID de paciente positivo sem consultas correspondentes retorna uma lista vazia.

A ordenação padrão é `ordem=data-asc`, por data e horário. Com `ordem=prioridade-desc`, as emergências aparecem em ordem Crítica, Alta, Moderada e Baixa, seguidas das demais consultas. Os empates de prioridade são resolvidos por data e horário e, depois, por ID. Use `tipo=EMERGENCIA` para listar somente emergências.

A tela usa a mesma API para atualizar a lista, criar, editar e excluir consultas, registrar observações e alterar a situação. Para as demais opções da tela, a API aceita `data-desc`, `profissional-asc`, `profissional-desc`, `tipo-asc` e `tipo-desc`. Os controles de paginação mantêm os filtros da listagem.

## Dados para histórico e indicadores

- Para o histórico de consultas de um paciente, use `GET /consultas?pacienteId=ID&situacao=CONCLUIDA`. A resposta inclui motivo, observações, modalidade, profissional e data agendada.
- Para os indicadores de consultas, use `situacao=CONCLUIDA` e agrupe por `tipo` ou `medicoId`. Para um período, filtre `dataHora` no consumidor ou consulte cada dia com `data`. `dataHora` representa a hora agendada. O modelo ainda precisa de um campo próprio caso o indicador deva usar a data efetiva da realização.
