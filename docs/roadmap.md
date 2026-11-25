# Roadmap do Ei, fala!

Planejamento incremental. Cada etapa termina com revisão técnica e **aprovação humana** antes de a próxima começar. O roadmap pode ser refinado mediante aprovação.

Legenda: ✅ concluída · 🔄 em revisão · ⏳ planejada

| Etapa | Nome | Status |
|-------|------|--------|
| 0 | Fundação do projeto | 🔄 Em revisão |
| 1 | Modelagem do domínio | ⏳ Planejada |
| 2 | Persistência e migrations | ⏳ Planejada |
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

## Próximas etapas

Os detalhes de cada etapa serão definidos no início dela, com base no que foi aprendido nas anteriores. Nenhuma etapa é iniciada sem aprovação.
