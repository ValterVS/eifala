# 0001 — Monorepo para backend, frontend e documentação

- **Status:** Aceito
- **Data:** 2026-11-25

## Contexto

O Ei, fala! tem um backend (Java/Spring Boot), um frontend (Next.js), infraestrutura local e documentação. O desenvolvimento é feito por uma equipe pequena, em etapas incrementais, e as mudanças frequentemente atravessam backend e frontend ao mesmo tempo (contratos de API, telas que consomem novos endpoints).

## Decisão

Manter tudo em um único repositório Git (`eifala`):

- `backend/` — API Spring Boot (`eifala-backend`).
- `web/` — aplicação Next.js (`eifala-web`).
- `docs/` — arquitetura, roadmap e ADRs.
- `compose.yaml` e `.env.example` na raiz — infraestrutura local compartilhada.

Cada aplicação mantém sua própria ferramenta de build (Maven Wrapper e npm). Não será usado orquestrador de monorepo (Nx, Turborepo etc.) enquanto não houver necessidade concreta.

O diretório `infra/` previsto no planejamento só será criado quando houver conteúdo real (por exemplo, scripts de inicialização do banco ou infraestrutura de produção na Etapa 13).

## Consequências

- Uma única revisão/commit pode alterar contrato e consumidor de forma atômica.
- Documentação e decisões ficam versionadas junto ao código.
- O CI (etapa futura) precisará de filtros por caminho para não executar builds desnecessários.
- Se backend e frontend passarem a ter ciclos de deploy ou equipes independentes, a decisão poderá ser revista.
