# Finanças API

API REST de finanças pessoais: cada usuário se cadastra, faz login e controla suas próprias receitas e despesas, com resumo de saldo e gastos por categoria.

**Stack:** Java 17 · Spring Boot 3 · Spring Security (JWT) · Spring Data JPA · PostgreSQL · Flyway · OpenAPI/Swagger · Docker · JUnit/MockMvc

## Rodando

```bash
cp .env.example .env      # edite DB_PASSWORD e JWT_SECRET
docker compose up --build
```

A API sobe em `http://localhost:8080`. Para rodar sem Docker, suba um PostgreSQL, exporte `DB_PASSWORD` e `JWT_SECRET` e use `mvn spring-boot:run`.

Documentação interativa (Swagger UI): `http://localhost:8080/swagger-ui.html` — clique em *Authorize* e cole o token do login. Em produção, desligue com `DOCS_ENABLED=false`.

Testes (usam H2 em memória, não precisam de banco, e rodam as migrações Flyway): `mvn verify`

## Endpoints

| Método | Rota | Auth | Descrição |
| --- | --- | :---: | --- |
| POST | `/api/auth/register` | — | Cria usuário (`nome`, `email`, `senha` com 8+ caracteres) |
| POST | `/api/auth/login` | — | Retorna o token JWT |
| GET | `/api/transacoes?inicio=&fim=&tipo=&categoria=` | ✔ | Lista as transações do usuário. Todos os filtros são opcionais: datas `yyyy-MM-dd`, `tipo` = `RECEITA`/`DESPESA`, `categoria` sem diferenciar maiúsculas |
| POST | `/api/transacoes` | ✔ | Cria transação |
| PUT | `/api/transacoes/{id}` | ✔ | Atualiza transação |
| DELETE | `/api/transacoes/{id}` | ✔ | Remove transação |
| GET | `/api/transacoes/resumo?inicio=&fim=` | ✔ | Receitas, despesas, saldo e despesas por categoria |
| GET | `/api/transacoes/resumo/mensal?ano=` | ✔ | Receitas, despesas e saldo dos 12 meses do ano (padrão: ano corrente) |
| GET | `/actuator/health` | — | Health check |
| GET | `/v3/api-docs`, `/swagger-ui.html` | — | Especificação OpenAPI e Swagger UI |

Erros seguem o formato `{"erro": "mensagem"}` (e `campos` quando é validação). Período com `inicio` depois de `fim`, `tipo`/data/`ano` inválidos retornam 400.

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

curl "localhost:8080/api/transacoes?tipo=DESPESA&categoria=alimentação" -H "Authorization: Bearer $TOKEN"

curl "localhost:8080/api/transacoes/resumo/mensal?ano=2026" -H "Authorization: Bearer $TOKEN"
```

## Decisões

- **Um serviço só.** O domínio é pequeno e compartilha dados; dividir em microserviços adicionaria rede, descoberta de serviço e múltiplos bancos sem benefício. Faria sentido separar se, por exemplo, relatórios passassem a ter carga ou time próprios.
- **Isolamento por usuário.** Toda consulta filtra pelo `usuario_id` do token; acessar transação de outro usuário retorna 404.
- **Valores monetários em `BigDecimal`**, nunca `double`.
- **Senhas com BCrypt**, JWT assinado com HS256, segredos fora do código (variáveis de ambiente). O token é validado por assinatura, expiração **e emissor**.
- **Esquema versionado com Flyway** (`src/main/resources/db/migration`). O Hibernate roda com `ddl-auto=validate` e falha na subida se as entidades divergirem do banco. Bancos criados antes do Flyway (via `ddl-auto=update`) são adotados automaticamente (`baseline-on-migrate`), sem rodar a V1. Mudanças de esquema agora são novos arquivos `V2__...sql`, `V3__...sql`.
- **Totais calculados no banco.** Resumos usam `SUM`/`GROUP BY` em vez de carregar todas as transações em memória, então o custo não cresce com o histórico do usuário.
- **Restrições também no banco**: chave estrangeira, `valor > 0` e `tipo` válido, além da validação da API.

## Próximos passos

- Paginação em `GET /api/transacoes` (hoje devolve a lista inteira; mudar o formato é uma quebra de contrato, então vale versionar a rota).
- Limite de tentativas no login (rate limiting) e refresh token.
- Orçamento mensal por categoria, comparando o planejado com o gasto do `resumo`.
- Normalização de categorias (tabela própria) para evitar "Alimentação" e "alimentacao" como categorias diferentes.
