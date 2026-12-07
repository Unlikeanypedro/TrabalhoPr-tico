# Sistema Hospitalar — Trabalho Prático

Sistema de gestão hospitalar em Spring Boot, com telas Thymeleaf e API REST para pacientes, profissionais, consultas, internações, cirurgias e quartos.

## Integrantes

- Crispim Bruno
- Dimitry Silva Gonzales Alves
- João Paulo
- Pedro Oliveira
- Samuel Ferreira

## Tecnologias

- Java 25 e Spring Boot 4.1.1
- Maven (use o wrapper `./mvnw`)
- Thymeleaf para as telas
- Spring JDBC com H2 em modo PostgreSQL (`MODE=PostgreSQL`) para desenvolvimento local e testes
- Supabase (PostgreSQL) como banco de produção/remoto

## Banco de dados — por que Supabase/PostgreSQL

O sistema foi projetado para rodar com **H2 local** (modo padrão, sem necessidade de configuração) e com **PostgreSQL via Supabase** como alternativa de produção. A escolha do Supabase se justifica pelos seguintes motivos:

1. **Compatibilidade com o SQL usado no projeto:** todos os scripts em `src/main/resources/db/*.sql` usam apenas recursos padrão do PostgreSQL (sequências, `ON CONFLICT DO NOTHING`, `FOR UPDATE`, `SELECT EXISTS`), portanto o código Java não precisa ser alterado para mudar de H2 para PostgreSQL.
2. **Banco gerenciado e gratuito:** o plano gratuito do Supabase oferece PostgreSQL gerenciado com backups automáticos, eliminando a necessidade de instalar e manter um banco local.
3. **Conexão por IPv4 via Session pooler:** o Session pooler do Supabase funciona em IPv4 na porta 5432, compatível com a maioria das redes (incluindo redes residenciais e da PUC), sem necessidade de add-on pago de IPv4.
4. **Segurança:** as credenciais são passadas exclusivamente por variáveis de ambiente (`HOSPITAL_JDBC_URL`, `HOSPITAL_DB_USUARIO`, `HOSPITAL_DB_SENHA`), nunca versionadas no repositório.
5. **Pool de conexões limitado:** o plano gratuito tem poucas conexões simultâneas; o aplicativo limita o pool via `spring.datasource.hikari.maximum-pool-size` (padrão 5, configurável por `HOSPITAL_DB_POOL`).
6. **SSL obrigatório:** a conexão JDBC exige `sslmode=require`, garantindo criptografia em trânsito.
7. **RLS (Row Level Security):** é possível ativar políticas de nível de linha no Supabase para restringir o acesso público às tabelas via Data API, enquanto o sistema continua se conectando diretamente pelo JDBC como usuário `postgres`.

## Como executar

### Modo local (padrão — H2)

```bash
./mvnw spring-boot:run
```

A aplicação sobe em **http://localhost:5000** usando um banco H2 em arquivo na pasta `./dados/hospital`. Na primeira execução, quando o banco está vazio, a aplicação cria automaticamente dados de demonstração.

No Windows, use `mvnw.cmd`.

### Modo Supabase (PostgreSQL)

Defina as três variáveis de ambiente antes de executar (exemplo no PowerShell, apenas para a sessão atual):

```powershell
$env:HOSPITAL_JDBC_URL="jdbc:postgresql://aws-X-sa-east-1.pooler.supabase.com:5432/postgres?sslmode=require"
$env:HOSPITAL_DB_USUARIO="postgres.<project-ref>"
$env:HOSPITAL_DB_SENHA="sua-senha-do-banco"
```

No IntelliJ/VS Code, adicione essas variáveis na configuração de execução (Run/Debug Configuration). Também é possível definir o tamanho do pool de conexões:

```powershell
$env:HOSPITAL_DB_POOL="5"
```

Depois rode:

```bash
./mvnw spring-boot:run
```

A senha nunca deve ser versionada. Não coloque nenhuma senha, host real ou project-ref no repositório.

Para gerar o jar:

```bash
./mvnw clean package
java -jar target/demo-0.0.1-SNAPSHOT.jar
```

## Dados

O banco fica em `./dados/hospital` (H2 em arquivo) no modo local. No modo Supabase, as tabelas são criadas no PostgreSQL remoto. Na primeira execução, quando a tabela de pacientes está vazia, a aplicação cria automaticamente pacientes, profissionais, quartos, consultas, uma internação e cirurgias de demonstração.

- Para desligar a carga inicial: `./mvnw spring-boot:run -Dspring-boot.run.arguments=--hospital.dados-iniciais=false`
- Para começar do zero no modo local: pare a aplicação e apague `dados/hospital.mv.db` (e os demais arquivos `dados/hospital.*`).

## Telas

| Tela | Caminho | O que faz |
| --- | --- | --- |
| Painel | `/index.html` | Resumo (pacientes, consultas do dia, internações ativas, cirurgias, ocupação), indicadores por período, próximas consultas e internações ativas |
| Pacientes | `/pacientes.html` | Cadastro, edição, exclusão, filtros e histórico de consultas |
| Profissionais | `/profissionais.html` | Cadastro por categoria, filtros e registros vinculados |
| Consultas | `/consultas.html` | Agenda, filtros, criação/edição, atendimento, situação e observações |
| Internações | `/internacoes.html` | Registro, edição, transferência de quarto, alta, filtros por período e ordenação |
| Cirurgias | `/cirurgias.html` | Agendamento, edição, cancelamento e conclusão de cirurgias |
| Quartos | `/quartos.html` | Cadastro, capacidade, ocupação, situação e ordenação (número, andar ou vagas livres) |
| Histórico médico | `/historico.html` | Ficha do paciente com consultas, internações, observações, filtro por período, impressão e exportação CSV |

## API REST

| Recurso | Base | Operações |
| --- | --- | --- |
| Pacientes | `/pacientes` | `GET`, `GET /{id}`, `GET /{id}/consultas`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| Profissionais | `/profissionais` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` e sub-recursos de consultas, encaminhamentos e procedimentos |
| Consultas | `/consultas` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}`, `PATCH /{id}/situacao`, `PATCH /{id}/observacoes` |
| Internações | `/internacoes` | `GET` (filtros e `ordem`, ver `docs/internacoes.md`), `GET /{id}`, `POST`, `PUT /{id}`, `PATCH /{id}/transferencia`, `PATCH /{id}/alta` |
| Cirurgias | `/cirurgias` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `PATCH /{id}/cancelar`, `PATCH /{id}/realizar` |
| Quartos | `/quartos` | `GET` (filtros e `ordem`: `numero-asc`, `numero-desc`, `andar` ou `vagas`), `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| Indicadores | `/indicadores` | `GET` (período opcional com `inicio` e `fim`, ver `docs/indicadores.md`) |

Erros da API retornam JSON `{"mensagem": "..."}` com status 400 (dados inválidos), 404 (recurso inexistente) ou 409 (conflito de regra de negócio, como horário ocupado ou exclusão com vínculos).

As consultas ocupam o instante de início; as cirurgias ocupam o intervalo `[início, fim)` e são verificadas nos dois sentidos com a agenda de consultas. Cirurgias exigem um profissional da categoria **Cirurgião** e não podem sobrepor sala, paciente ou cirurgião.

## Testes

```bash
./mvnw clean test
```

Os testes cobrem serviços, persistência JDBC, contratos HTTP e entrega/conteúdo das telas. Use sempre `clean` ao rodar a suíte completa: a compilação incremental do Maven pode deixar classes sintéticas antigas em `target/`.

## Documentação

- `docs/pacientes.md`
- `docs/profissionais.md`
- `docs/agenda.md` (consultas e integração com cirurgias)
- `docs/internacoes.md`
- `docs/cirurgias.md`
- `docs/historico.md`
- `docs/indicadores.md`

Os diagramas de classes e os cartões CRC do trabalho estão em `docs/`.
