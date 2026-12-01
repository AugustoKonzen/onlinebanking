# Online Banking API

API REST de um banco digital para cadastro de contas, transferência de valores e consulta de movimentações. Uma transferência concluída gera notificação para a conta de origem e para a conta de destino.

## Pré-requisitos

- JDK 21
- Docker, com o Docker Compose

## Como rodar

Na raiz do projeto:

```bash
docker compose up -d
```

Espere o MySQL ficar saudável (`docker compose ps` mostra `healthy`) e suba a API:

```bash
./mvnw spring-boot:run
```

No Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

| Serviço | Endereço |
| --- | --- |
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI | http://localhost:8080/v3/api-docs |
| PHPMyAdmin | http://localhost:8081 |

Credenciais locais do MySQL, as mesmas do `docker-compose.yml`:

- Banco: `onlinebanking`
- Usuário: `banking`
- Senha: `banking`
- Root: `root` / `root`

O Flyway aplica o schema e o seed na primeira subida. O Hibernate apenas valida o mapeamento (`ddl-auto=validate`).

### Contas iniciais

Cada conta já tem um login. A senha das três é `senha123`.

| Usuário | Conta | Saldo |
| --- | --- | --- |
| ana | 1, Ana | 1000.00 |
| bruno | 2, Bruno | 500.00 |
| carla | 3, Carla | 250.00 |

O cadastro e o login são públicos. Os demais endpoints exigem o cabeçalho `Authorization: Bearer <token>`. No Swagger, o botão Authorize recebe esse token. O cliente consulta saldo e extrato da própria conta e só debita a partir dela. `GET /api/accounts` lista id e nome das contas, sem saldo, para escolher o destino.

### Exemplos

Entrar como Ana:

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"ana","password":"senha123"}'
```

A resposta traz `token` e `accountId`. Use o token nas chamadas seguintes.

Cadastrar uma conta. Isso também cria o usuário:

```bash
curl -X POST http://localhost:8080/api/accounts \
  -H "Content-Type: application/json" \
  -d '{"name":"Diego","initialBalance":100.00,"username":"diego","password":"senha123"}'
```

Transferir 25.00 da Ana para o Bruno. A origem tem de ser a conta do token:

```bash
curl -X POST http://localhost:8080/api/transfers \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer TOKEN" \
  -H "Idempotency-Key: demo-ana-bruno-25" \
  -d '{"fromAccountId":1,"toAccountId":2,"amount":25.00}'
```

Repetir a mesma chamada devolve a transferência original, sem debitar de novo. A mesma chave com outro valor ou outras contas responde `409`. Debitar a conta de outro cliente responde `403`.

Saldo e extrato da Ana:

```bash
curl http://localhost:8080/api/accounts/me \
  -H "Authorization: Bearer TOKEN"

curl "http://localhost:8080/api/accounts/1/movements?page=0&size=20" \
  -H "Authorization: Bearer TOKEN"
```

No PowerShell:

```powershell
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login `
  -ContentType "application/json" `
  -Body '{"username":"ana","password":"senha123"}'

Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/transfers `
  -Headers @{ "Idempotency-Key" = "demo-ana-bruno-25"; "Authorization" = "Bearer $($login.token)" } `
  -ContentType "application/json" `
  -Body '{"fromAccountId":1,"toAccountId":2,"amount":25.00}'
```

As notificações ficam na tabela `notifications` e também são registradas no log da aplicação.

## Testes

Docker precisa estar em execução. O teste de concorrência sobe um MySQL descartável com Testcontainers e não usa o banco do Compose.

```bash
./mvnw test
```

```powershell
.\mvnw.cmd test
```

## Decisões de design

- **MySQL e Flyway.** O schema vive em `src/main/resources/db/migration`. `V1` cria as tabelas e `V2` insere as contas iniciais com ids fixos. Trocar o banco no futuro é configuração e uma nova migração, não reescrita do domínio.
- **Dinheiro em `BigDecimal` / `DECIMAL(19,2)`.** Valores com mais de duas casas decimais são recusados. O saldo da conta é atualizado na mesma transação em que se gravam dois lançamentos, um débito e um crédito. O saldo atende a leitura rápida; o extrato (`ledger_entries`) atende a auditoria.
- **Lock pessimista ordenado.** As duas contas são lidas com `SELECT ... FOR UPDATE` sempre na ordem crescente de id, em isolamento `READ COMMITTED`. Lançamentos e notificações também gravam na ordem de id, porque a foreign key do InnoDB bloqueia a conta pai. Transferências cruzadas (A→B e B→A) esperam em vez de entrar em deadlock, e débitos simultâneos da mesma conta não deixam o saldo negativo. Se o InnoDB ainda vitimar a transação, ela é reexecutada até três vezes. O `CHECK (balance >= 0)` no MySQL é a última barreira.
- **Idempotência.** `Idempotency-Key` é obrigatória e única. A chave repetida com o mesmo payload devolve `200` e a transferência já persistida. Um insert concorrente da mesma chave esbarra na constraint única, a transação desfaz o que chegou a fazer e a API responde com a transferência vencedora.
- **Notificação depois do commit.** A transferência publica `TransferCompletedEvent` dentro da transação. O listener usa `@TransactionalEventListener(AFTER_COMMIT)` e só então dispara o envio assíncrono. Falha de notificação não desfaz o dinheiro. Origem e destino recebem um registro em `notifications`.
- **Erros em Problem Details (RFC 9457).** Saldo insuficiente responde `422`. Conta inexistente responde `404`. Payload inválido responde `400`. Token ausente ou senha errada responde `401`. Acesso à conta de outro cliente responde `403`.
- **Autenticação.** Cada conta tem um usuário e a senha fica com BCrypt. `POST /api/auth/login` devolve um JWT HS256 válido por 2 horas, com o id da conta no claim `accountId`. O cadastro em `POST /api/accounts` continua público e já cria esse login. Com o token, o cliente só vê o próprio saldo, só lê o próprio extrato e só transfere a partir da própria conta. A listagem expõe id e nome para informar o destino, sem o saldo dos outros.

Fila externa de notificação e conciliação ficam fora deste escopo.
