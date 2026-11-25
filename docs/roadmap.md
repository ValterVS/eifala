# Roadmap do Ei, fala!

Planejamento incremental. Cada etapa termina com revisão técnica e **aprovação humana** antes de a próxima começar. O roadmap pode ser refinado mediante aprovação.

Legenda: ✅ concluída · 🔄 em revisão · ⏳ planejada

| Etapa | Nome | Status |
|-------|------|--------|
| 0 | Fundação do projeto | ✅ Concluída (aprovada com ressalvas menores, tratadas na Etapa 1) |
| 1 | Modelagem do domínio | ✅ Concluída |
| 2 | Persistência e migrations | 🔄 Em revisão |
| 3 | Autenticação, autorização e isolamento entre empresas | ⏳ Planejada |
| 4 | Interface principal e design system | ⏳ Planejada |
| 5 | Central de atendimento | ⏳ Planejada |
| 6 | Motor de inteligência artificial | ⏳ Planejada |
| 7 | Base de conhecimento, embeddings e RAG | ⏳ Planejada |
| 8 | Integração oficial com WhatsApp | ⏳ Planejada |
| 9 | Atendimento humano | ⏳ Planejada |
| 10 | Automações e qualificação de leads | ⏳ Planejada |
| 11 | Indicadores e monitoramento de custos | ⏳ Planejada |
| 12 | Qualidade, segurança e privacidade | ⏳ Planejada |
| 13 | Publicação e infraestrutura de produção | ⏳ Planejada |
| 14 | Comercialização e onboarding | ⏳ Planejada |

## Etapa 0 — Fundação do projeto

Entregue para revisão em 2026-11-25:

- Monorepo com `backend/`, `web/` e `docs/`.
- Backend Spring Boot 4.2.0 (Java 21) com PostgreSQL, Flyway, Actuator, OpenAPI e testes com Testcontainers.
- Frontend Next.js 16.4.6 com página inicial que exibe o status real da API.
- PostgreSQL 18.7 via Docker Compose.
- Documentação: README, arquitetura, ADRs, roadmap e CLAUDE.md.

## Etapa 1 — Modelagem do domínio

Entregue para revisão em 2026-11-25:

- Verificações complementares da Etapa 0: JDK 21 exigido no build (Maven Enforcer), perfil `local` e Swagger inativos em execução de produção, `.env` não lido fora do perfil `local`, página validada em `npm run dev` (desktop e mobile).
- Domínio em Java puro: `Workspace`, `Contact`, `Channel`, `Conversation` (ciclo de vida completo) e `Message` (texto), com consistência de workspace em memória.
- Testes unitários do domínio e testes arquiteturais com ArchUnit.
- Documentação: [`docs/domain.md`](domain.md) e [ADR 0005](adr/0005-core-domain-model.md).
- Sem persistência, migrations de negócio, API ou autenticação.

## Etapa 2 — Persistência e migrations

Entregue para revisão em 2026-11-25:

- Migration `V1__create_core_domain_tables.sql` com as cinco tabelas, FKs compostas por workspace, CHECKs espelhando o domínio, índices por consulta e triggers de imutabilidade.
- Entidades JPA separadas do domínio, mapeadores explícitos, portas de repositório por agregado e adaptadores Spring Data.
- Concorrência otimista da conversa (`VersionedConversation` + `@Version`).
- Testes: mapeadores, repositórios com PostgreSQL real (Testcontainers), isolamento entre workspaces via SQL direto, schema real, regras arquiteturais de persistência.
- Documentação: [`docs/persistence.md`](persistence.md), ADRs [0006](adr/0006-persistence-model-separation.md) e [0007](adr/0007-relational-tenant-isolation-and-optimistic-locking.md).
- Sem API de negócio, autenticação ou autorização.

## Próximas etapas

Os detalhes de cada etapa serão definidos no início dela, com base no que foi aprendido nas anteriores. Nenhuma etapa é iniciada sem aprovação.
