# Finanças API

API REST de finanças pessoais: cada usuário se cadastra, faz login e controla suas próprias receitas e despesas, com resumo de saldo e gastos por categoria.

**Stack:** Java 17 · Spring Boot 3 · Spring Security (JWT) · Spring Data JPA · PostgreSQL · Docker · JUnit/MockMvc

## Rodando

```bash
cp .env.example .env      # edite DB_PASSWORD e JWT_SECRET
docker compose up --build
```

A API sobe em `http://localhost:8080`. Para rodar sem Docker, suba um PostgreSQL, exporte `DB_PASSWORD` e `JWT_SECRET` e use `mvn spring-boot:run`.

Testes (usam H2 em memória, não precisam de banco): `mvn verify`

## Endpoints

| Método | Rota | Auth | Descrição |
| --- | --- | :---: | --- |
| POST | `/api/auth/register` | — | Cria usuário (`nome`, `email`, `senha` com 8+ caracteres) |
| POST | `/api/auth/login` | — | Retorna o token JWT |
| GET | `/api/transacoes?inicio=&fim=` | ✔ | Lista as transações do usuário (datas opcionais, `yyyy-MM-dd`) |
| POST | `/api/transacoes` | ✔ | Cria transação |
| PUT | `/api/transacoes/{id}` | ✔ | Atualiza transação |
| DELETE | `/api/transacoes/{id}` | ✔ | Remove transação |
| GET | `/api/transacoes/resumo?inicio=&fim=` | ✔ | Receitas, despesas, saldo e despesas por categoria |
| GET | `/actuator/health` | — | Health check |

### Exemplo

```bash
curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"nome":"Ana","email":"ana@exemplo.com","senha":"senha-segura-123"}'

TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"ana@exemplo.com","senha":"senha-segura-123"}' | jq -r .token)

curl -X POST localhost:8080/api/transacoes -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"descricao":"Salário","valor":5000.00,"data":"2026-11-05","categoria":"Salário","tipo":"RECEITA"}'

curl localhost:8080/api/transacoes/resumo -H "Authorization: Bearer $TOKEN"
```

## Decisões

- **Um serviço só.** O domínio é pequeno e compartilha dados; dividir em microserviços adicionaria rede, descoberta de serviço e múltiplos bancos sem benefício. Faria sentido separar se, por exemplo, relatórios passassem a ter carga ou time próprios.
- **Isolamento por usuário.** Toda consulta filtra pelo `usuario_id` do token; acessar transação de outro usuário retorna 404.
- **Valores monetários em `BigDecimal`**, nunca `double`.
- **Senhas com BCrypt**, JWT assinado com HS256, segredos fora do código (variáveis de ambiente).
- **Esquema via `ddl-auto=update`** para simplicidade; o próximo passo natural é migrar para Flyway.
