# Architecture Decision Records (ADR)

Registro das decisões arquiteturais efetivamente tomadas no Ei, fala!.

Cada ADR descreve contexto, decisão e consequências. ADRs aceitos não são editados para mudar a decisão: uma nova decisão gera um novo ADR que substitui o anterior.

| Nº | Título | Status |
|----|--------|--------|
| [0001](0001-monorepo.md) | Monorepo para backend, frontend e documentação | Aceito |
| [0002](0002-modular-monolith.md) | Monólito modular no backend | Aceito |
| [0003](0003-technology-stack.md) | Stack tecnológica inicial | Aceito |
| [0004](0004-persistence-strategy.md) | Estratégia inicial de persistência | Aceito |
| [0005](0005-core-domain-model.md) | Modelo de domínio central em Java puro | Aceito |
| [0006](0006-persistence-model-separation.md) | Persistência com modelos separados, portas e adaptadores | Aceito |
| [0007](0007-relational-tenant-isolation-and-optimistic-locking.md) | Isolamento relacional entre workspaces e concorrência otimista da conversa | Aceito |
| [0008](0008-server-side-session-authentication.md) | Autenticação por sessões no servidor (Spring Security + Spring Session JDBC) | Aceito |
| [0009](0009-multitenant-authorization.md) | Autorização multi-tenant por vínculo atual com o workspace | Aceito |
| [0010](0010-bff-and-cookie-security.md) | BFF no Next.js, cookies e proteção CSRF | Aceito |
| [0011](0011-explicit-workspace-in-urls.md) | Workspace explícito na URL de toda operação empresarial | Aceito |
| [0012](0012-design-system-and-ui-dependencies.md) | Design system próprio com tokens semânticos e dependências mínimas de interface | Aceito |
| [0013](0013-nonce-content-security-policy.md) | Content Security Policy com nonce por requisição | Aceito |

Modelo para novos ADRs: copie a estrutura de um existente (Status, Data, Contexto, Decisão, Consequências) e numere sequencialmente.
