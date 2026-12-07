# Sprint 3 · Quartos e internações

Os repositórios JDBC implementam as interfaces já usadas pelo sistema. Por padrão, o banco H2 armazena
quartos, internações, ocupação e histórico de quartos em `dados/hospital.mv.db`. A configuração em arquivo
permite rodar a frente 4 enquanto o grupo escolhe ou configura o banco comum.

## Executar

Use o JDK 25 e execute na raiz do projeto com `bash mvnw spring-boot:run` no Git Bash, ou
`.\mvnw.cmd spring-boot:run` no PowerShell. A porta do ZIP é 5000.

- Quartos: http://localhost:5000/quartos.html
- Internações: http://localhost:5000/internacoes.html
- Profissionais: http://localhost:5000/profissionais.html

Para usar o banco PostgreSQL do grupo, crie um banco vazio no servidor e configure as variáveis
`HOSPITAL_JDBC_URL` (por exemplo, `jdbc:postgresql://localhost:5432/hospital`),
`HOSPITAL_DB_USUARIO` e `HOSPITAL_DB_SENHA`. O aplicativo cria as tabelas desta frente no banco informado.
O esquema fica em `src/main/resources/db/quartos-internacoes.sql`. As tabelas têm o prefixo `sprint3_`
para facilitar a integração com o esquema do grupo. Os arquivos de dados locais ficam fora do Git.

## Demonstrar

1. Cadastre um profissional na tela de profissionais e anote o ID retornado pela API.
2. Cadastre o paciente pela rota `POST /pacientes`. Por exemplo, use o JSON
   `{"nome":"Paciente do teste","cpf":"12345678909","dataNascimento":"2001-04-15","telefone":"31999999999","email":"teste@example.com","cidade":"Belo Horizonte","uf":"MG"}`
   e anote o ID retornado. O controller existente recebeu a extensão `.java` para habilitar a rota.
3. Cadastre um quarto com uma vaga. Em Internações, informe os IDs, selecione o quarto e registre a entrada.
4. O quarto fica ocupado. A API devolve HTTP 409 com a mensagem de `QuartoSemVagasException` se outro
   paciente tentar ocupar o mesmo quarto. O filtro `GET /quartos?situacao=DISPONIVEL` omite quartos cheios.
5. Dê alta ou transfira para outro quarto com vaga. Abra **Histórico de quartos** para ver o número de
   cada quarto utilizado e as respectivas datas de entrada e saída.
6. Reinicie a aplicação e confira que os quartos, a ocupação e o histórico mantiveram o estado.

Os formulários Thymeleaf enviam as gravações pela API REST quando o JavaScript está disponível. A renderização
e os filtros das páginas usam os mesmos serviços no servidor. Os formulários tradicionais continuam disponíveis
como alternativa quando o navegador está sem JavaScript. Para editar e transferir em uma única operação,
`PUT /internacoes/{id}` aceita também `quartoId`. O histórico sai em `historicoQuartos` no JSON de internação.

## Regras e integração

Entrada, alta e transferência gravam internação, ocupação e histórico em uma transação. As gravações da
frente usam um bloqueio no banco enquanto verificam vagas e internações ativas. Ele evita que duas portas de
entrada disputem a mesma vaga ou abram duas internações ativas para um paciente. A lista de quartos usa
`Predicate` e `Comparator` para receber os critérios sem duplicar consultas no serviço.

Os vínculos de pacientes e profissionais são verificados pelos repositórios desses módulos ao registrar ou editar
a internação. No ZIP, esses cadastros ainda ficam em memória. Depois de reiniciar, as internações e seus históricos
continuam consultáveis e podem receber alta. Para novas internações ou alterações de profissional, os cadastros
usados precisam existir. Os repositórios em memória podem reutilizar IDs após reiniciar. Integre a persistência
de pacientes e profissionais antes de usar esse banco com dados reais entre sessões. As chaves estrangeiras
com essas tabelas dependem do esquema que as outras frentes entregarem.

O número do quarto é guardado no histórico de cada estadia. Renomear ou excluir um quarto sem internações ativas
não altera os registros anteriores. Transferências registram o dia da operação. Uma alta retroativa não pode
ser anterior à entrada no quarto atual.

Para executar os testes desta frente:

```bash
bash mvnw -Dtest='Quarto*Test,Internacao*Test' test
```
