# Roadmap do Ei, fala!

Planejamento incremental. Cada etapa termina com revisão técnica e **aprovação humana** antes de a próxima começar. O roadmap pode ser refinado mediante aprovação.

Legenda: ✅ concluída · 🔄 em revisão · ⏳ planejada

| Etapa | Nome | Status |
|-------|------|--------|
| 0 | Fundação do projeto | ✅ Concluída (aprovada com ressalvas menores, tratadas na Etapa 1) |
| 1 | Modelagem do domínio | ✅ Concluída |
| 2 | Persistência e migrations | ✅ Concluída |
| 3 | Autenticação, autorização e isolamento entre empresas | ✅ Concluída (aprovada com ressalvas menores, tratadas na Etapa 4) |
| 4 | Identidade visual, design system e interface principal | 🔄 Em revisão |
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

## Etapa 3 — Autenticação, autorização e isolamento entre empresas

Entregue para revisão em 2026-11-26:

- Correção prévia: o domínio passou a rejeitar o caractere NUL (U+0000), que o PostgreSQL não armazena em `TEXT`.
- Identidade global (`User`, credencial separada com Argon2id), vínculos `WorkspaceMembership` com papéis por empresa (`OWNER`, `ADMIN`, `AGENT`) e permissões explícitas.
- Migrations V2 (usuários, credenciais, vínculos), V3 (FKs compostas de agentes em conversas e mensagens), V4 (auditoria de segurança) e V5 (Spring Session JDBC).
- Autenticação por sessão no servidor (Spring Security + Spring Session JDBC): cookies `HttpOnly`, CSRF, expiração por inatividade (30 min) e absoluta (12 h), logout efetivo, revalidação do usuário a cada requisição, limitação de tentativas de login e auditoria.
- Seleção e reautorização de workspace a cada requisição; `GET /api/v1/workspaces/current`.
- Provisionamento inicial por comando administrativo local.
- BFF no Next.js e telas mínimas de login, seleção de empresa e área autenticada; testes Playwright (desktop e mobile).
- Documentação: [`docs/authentication.md`](authentication.md), [`docs/security.md`](security.md), ADRs [0008](adr/0008-server-side-session-authentication.md), [0009](adr/0009-multitenant-authorization.md) e [0010](adr/0010-bff-and-cookie-security.md).
- Sem cadastro público, recuperação de senha, convites, MFA, login social, JWT ou APIs de atendimento.

## Etapa 4 — Identidade visual, design system e interface principal

Entregue para revisão em 2026-11-26:

- Verificações complementares da Etapa 3:
  - validação dos cookies na inicialização (produção nunca usa `Secure=false`; `__Host-` sempre com `Secure`) e um único nome de cookie de sessão por ambiente no frontend;
  - testes de compatibilidade da normalização NFKC;
  - limitações do limite de tentativas documentadas, com o cenário E2E isolado por projeto (desktop e mobile);
  - contrato de **workspace explícito** (`/api/v1/workspaces/{workspaceId}`, `/app/{workspaceId}`) para que abas diferentes nunca operem na empresa errada ([ADR 0011](adr/0011-explicit-workspace-in-urls.md)).
- Identidade visual inicial (proposta sujeita à aprovação): símbolo de balão com exclamação, logotipo vetorial, favicon, paleta e tokens semânticos, tipografia Manrope + Inter.
- Componentes acessíveis próprios (botões, campos, alertas, avatar, popover, drawer nativo) e shell autenticado com:
  - sidebar recolhível, seletor de empresa e menu de conta;
  - trilha de navegação e Visão geral só com dados reais;
  - lista discreta de módulos "Em breve".
- Redesenho das telas de login e de seleção de empresa.
- Content Security Policy com nonce por requisição e cabeçalhos de segurança ([ADR 0013](adr/0013-nonce-content-security-policy.md)).
- Testes E2E de navegação, troca de empresa em duas abas, responsividade em 7 resoluções, acessibilidade (axe-core) e CSP.
- Documentação: [`docs/design-system.md`](design-system.md), [`docs/frontend-architecture.md`](frontend-architecture.md), ADRs [0011](adr/0011-explicit-workspace-in-urls.md), [0012](adr/0012-design-system-and-ui-dependencies.md) e [0013](adr/0013-nonce-content-security-policy.md).
- Sem central de atendimento, APIs de negócio, IA, integrações, tema escuro completo ou landing page comercial.

## Próximas etapas

Os detalhes de cada etapa serão definidos no início dela, com base no que foi aprendido nas anteriores. Nenhuma etapa é iniciada sem aprovação.
