# 0004 — Estratégia inicial de persistência

- **Status:** Aceito
- **Data:** 2026-11-25

## Contexto

O produto precisa de dados relacionais consistentes (empresas, contatos, conversas, mensagens), isolamento entre empresas e, futuramente, busca vetorial para a base de conhecimento (RAG). É desejável evitar múltiplos bancos enquanto a escala não exigir.

## Decisão

- **PostgreSQL** como banco único da aplicação.
- **Flyway** é o único responsável pelo schema. Migrations ficam em `backend/src/main/resources/db/migration` com o padrão `V<n>__<description>.sql`. Migrations aplicadas nunca são editadas; correções geram novas migrations.
- **Hibernate apenas valida** o schema (`spring.jpa.hibernate.ddl-auto=validate`). Geração automática de schema é proibida.
- `spring.jpa.open-in-view=false`: acesso a dados acontece dentro da camada de aplicação, com transações explícitas.
- Localmente, o banco roda via Docker Compose (`postgres:18.7`), acessível apenas em `127.0.0.1`. Testes de integração usam Testcontainers com a mesma imagem.
- Nenhuma tabela de negócio é criada na Etapa 0. A primeira migration real virá na Etapa 2.
- **pgvector:** quando a Etapa 7 exigir embeddings, a imagem será trocada por `pgvector/pgvector` na mesma versão major do PostgreSQL e a extensão será habilitada por migration. Um banco vetorial separado só será considerado se houver necessidade medida.
- **Isolamento entre empresas (planejado, Etapa 3):** banco e schema compartilhados, com coluna de identificação da empresa (`workspace_id`) em toda tabela de dados de cliente, filtragem obrigatória na camada de aplicação e avaliação de Row-Level Security do PostgreSQL como defesa adicional.

## Consequências

- Um único banco simplifica backup, transações e operação.
- O schema é reproduzível e auditável pelo histórico de migrations.
- Durante a Etapa 0 o Flyway registra o aviso "No migrations found", que é esperado.
- A estratégia de isolamento por coluna exige disciplina e testes específicos; isso será tratado como requisito de segurança na Etapa 3.
