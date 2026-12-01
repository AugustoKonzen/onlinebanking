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

| ID | Nome | Saldo |
| --- | --- | --- |
| 1 | Ana | 1000.00 |
| 2 | Bruno | 500.00 |
| 3 | Carla | 250.00 |

### Exemplos

Cadastrar uma conta:

```bash
curl -X POST http://localhost:8080/api/accounts \
  -H "Content-Type: application/json" \
  -d '{"name":"Diego","initialBalance":100.00}'
```

Transferir 25.00 da Ana para o Bruno:

```bash
curl -X POST http://localhost:8080/api/transfers \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-ana-bruno-25" \
  -d '{"fromAccountId":1,"toAccountId":2,"amount":25.00}'
```

Repetir a mesma chamada devolve a transferência original, sem debitar de novo. A mesma chave com outro valor ou outras contas responde `409`.

Extrato da Ana:

```bash
curl "http://localhost:8080/api/accounts/1/movements?page=0&size=20"
```

No PowerShell, o equivalente da transferência:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/transfers `
  -Headers @{ "Idempotency-Key" = "demo-ana-bruno-25" } `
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
- **Erros em Problem Details (RFC 9457).** Saldo insuficiente responde `422`. Conta inexistente responde `404`. Payload inválido responde `400`.

Autenticação, fila externa de notificação e conciliação ficam fora deste escopo.
