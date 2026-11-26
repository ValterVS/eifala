# Arquitetura do Ei, fala!

> Toda boa conexão começa com uma conversa.

Este documento descreve a arquitetura **implementada** e a arquitetura **planejada**. Cada seção indica claramente o que já existe no código. Decisões formais estão em [`docs/adr/`](adr/README.md).

## 1. Visão geral

O Ei, fala! é uma plataforma de atendimento inteligente para pequenas e médias empresas brasileiras: centraliza conversas com clientes (inicialmente via WhatsApp Cloud API oficial), automatiza respostas com IA fundamentada na base de conhecimento de cada empresa e permite transferência para atendimento humano.

```text
 Navegador ──► eifala-web (Next.js, BFF) ──► eifala-backend (Spring Boot) ──► PostgreSQL
              cookies HttpOnly + CSRF      Spring Security, sessões JDBC     (Flyway)
                                               │
                                               └─► (futuro) WhatsApp Cloud API, provedores de LLM/embeddings, Gmail API
```

| Componente | Estado atual (Etapa 3) |
|------------|-------------------|
| `eifala-backend` | **Implementado:** aplicação Spring Boot, endpoint de identificação, health checks, OpenAPI (perfil local), Flyway; domínio em Java puro (workspace, contato, canal, conversa, mensagem, usuário, vínculo) e sua persistência; autenticação por sessão (Spring Security + Spring Session JDBC), CSRF, autorização por vínculo com o workspace, auditoria de segurança, provisionamento local. Ainda sem APIs de atendimento. |
| `eifala-web` | **Implementado:** página inicial com status da API; BFF (`/api/auth/*`); telas de login, seleção de empresa e área autenticada mínima. |
| PostgreSQL | **Implementado:** Docker Compose local com volume persistente e health check. Migrations V1–V5: domínio de atendimento, identidade e vínculos, FKs de agentes, auditoria de segurança e sessões. |
| Integrações externas | **Planejado.** Nenhuma integração existe. |

## 2. Monólito modular

O backend é um único artefato implantável, organizado por módulos de negócio (ver [ADR 0002](adr/0002-modular-monolith.md)).

### Implementado

```text
br.com.eifala
├── EifalaBackendApplication   # ponto de entrada
├── platform                   # preocupações técnicas transversais (Spring)
│   ├── ApiInfoController      # GET /api/v1/info
│   ├── OpenApiConfiguration   # metadados OpenAPI
│   ├── ClockConfiguration     # Clock da aplicação, agendamento
│   └── web/                   # Problem Details (ApiProblems, ApiExceptionHandler)
├── shared/domain              # DomainChecks (validações comuns do domínio)
├── identity
│   ├── domain                 # User, EmailAddress, PasswordPolicy, PasswordCredential, SecurityEvent
│   ├── application            # WorkspaceSelection, SecurityAudit, LoginAttemptLimiter, AccountProvisioning, UserProfiles
│   ├── infrastructure/security      # Spring Security, sessões, CSRF, cookies, resolver de WorkspaceAccess
│   ├── infrastructure/provisioning  # comando administrativo local (perfil provision)
│   └── presentation           # AuthController (/api/v1/auth/*)
├── workspace/domain           # Workspace, WorkspaceStatus, WorkspaceMembership, WorkspaceRole, WorkspacePermission
├── workspace/application      # WorkspaceAccessService, WorkspaceAccess, CurrentWorkspaceQuery
├── workspace/presentation     # CurrentWorkspaceController (/api/v1/workspaces/current)
├── contact/domain             # Contact, ContactDetails
├── integration/domain         # Channel, ChannelType, ChannelStatus
├── conversation/domain        # Conversation, ConversationStatus
└── messaging/domain           # Message, MessageDirection, MessageAuthorType
```

Cada módulo de negócio também tem `application/port` (contratos de repositório) e `infrastructure/persistence` (entidades JPA, mapeadores e adaptadores, todos package-private) — ver [`docs/persistence.md`](persistence.md). Os pacotes `*/domain` são Java puro (sem Spring, JPA ou Jackson). Regras, invariantes e diagramas: [`docs/domain.md`](domain.md). As fronteiras e a ausência de ciclos são verificadas por ArchUnit (`DomainArchitectureTest`, `PersistenceArchitectureTest`, `SecurityArchitectureTest`).

Dependência entre módulos: `identity → workspace` (identity autoriza consultando vínculos); `workspace` nunca depende de `identity`. Spring Security fica confinado a `identity.infrastructure` e `identity.presentation`. Autenticação e autorização: [`docs/authentication.md`](authentication.md) e [`docs/security.md`](security.md).

### Módulos planejados

Cada módulo é criado como pacote `br.com.eifala.<module>` **somente na etapa em que recebe código real**. A coluna "Estado" indica o que já existe.

| Módulo | Pacote | Responsabilidade | Estado |
|--------|--------|------------------|--------|
| Identity | `identity` | Autenticação, usuários, credenciais, sessões, auditoria de segurança | Implementado (Etapa 3) |
| Workspace | `workspace` | Empresas (tenants), membros, papéis, configurações | Implementado (workspace, vínculos, papéis, autorização); administração de membros futura |
| Contact | `contact` | Contatos, clientes e leads | Domínio implementado; leads na Etapa 10 |
| Conversation | `conversation` | Ciclo de vida das conversas, atribuição, status | Domínio implementado |
| Messaging | `messaging` | Mensagens, envio/recebimento, normalização por canal | Domínio (texto) implementado; envio na Etapa 8 |
| Knowledge | `knowledge` | Base de conhecimento, documentos, chunks, embeddings | Planejado (Etapa 7) |
| AI | `ai` | Orquestração de LLM, prompts, persona, abstração de provedores | Planejado (Etapa 6) |
| Integration | `integration` | Canais; adaptadores de WhatsApp, Gmail e webhooks | Conceito de canal implementado; adaptadores na Etapa 8 |
| Automation | `automation` | Fluxos, qualificação de leads, coleta de dados | 10 |
| Analytics | `analytics` | Indicadores de atendimento e custos de IA | 11 |
| Audit | `audit` | Trilha de auditoria de operações relevantes | Auditoria de segurança inicial em `identity` (Etapa 3); trilha geral na Etapa 12 |

### Responsabilidades das camadas (dentro de cada módulo)

Camadas são introduzidas conforme a necessidade, sem pacotes vazios:

- **Web/API:** controllers REST, DTOs de entrada/saída, validação (Bean Validation). Não contém regra de negócio.
- **Aplicação:** casos de uso, transações, orquestração entre domínio e portas externas, verificação de autorização e de escopo da empresa.
- **Domínio:** entidades, value objects e regras de negócio, sem dependência de frameworks web.
- **Aplicação (portas):** implementado como `application/port` — interfaces de repositório; serviços de aplicação existem em `identity.application` e `workspace.application` (Etapa 3).
- **Apresentação:** implementado como `<module>/presentation` — controllers e DTOs; recebem o contexto autorizado (`WorkspaceAccess`) já resolvido e nunca acessam repositórios ou entidades JPA (ArchUnit).
- **Persistência/Infra:** implementado como `infrastructure/persistence` — entidades JPA, mapeadores explícitos e adaptadores; privados ao módulo.

Regras entre módulos: comunicação por API pública do módulo ou eventos de aplicação; nunca acesso direto a repositórios de outro módulo.

## 3. Frontend

- Next.js 16 (App Router) com Cache Components e Partial Prerendering.
- **Implementado:** a página inicial é um shell estático (nome, descrição, slogan) com o status da API transmitido por requisição (`<Suspense>` + `connection()`), obtido em `src/lib/backend-status.ts` por uma chamada real a `GET /api/v1/info` com timeout de 3 s.
- A chamada ocorre **no servidor Next.js**: o navegador não conhece o endereço da API e não há CORS configurado no backend.
- **Implementado (Etapa 3):** BFF (`/api/auth/csrf`, `/login`, `/logout`, `/workspace`), telas `/login`, `/select-workspace` e `/app` (dados obtidos no servidor a cada requisição, sem cache), `proxy.ts` para redirecionamento otimista, testes Playwright. Ver [ADR 0010](adr/0010-bff-and-cookie-security.md).
- **Implementado (Etapa 4):**
  - identidade visual, design system com tokens semânticos e componentes acessíveis próprios;
  - shell autenticado em `/app/{workspaceId}`, com a empresa explícita na URL ([ADR 0011](adr/0011-explicit-workspace-in-urls.md)), sidebar e drawer, seletor de empresa e menu de conta;
  - CSP com nonce por requisição (todas as páginas renderizadas por requisição).
  - Ver [`docs/design-system.md`](design-system.md), [`docs/frontend-architecture.md`](frontend-architecture.md) e ADRs [0012](adr/0012-design-system-and-ui-dependencies.md) e [0013](adr/0013-nonce-content-security-policy.md).
- **Planejado:** central de atendimento (Etapa 5), que usará o painel principal do shell em várias colunas.

## 4. Persistência

Ver [ADR 0004](adr/0004-persistence-strategy.md).

- **Implementado:** PostgreSQL 18.7, Flyway como dono do schema, Hibernate em modo `validate`, `open-in-view` desativado, pool Hikari configurável por variável de ambiente.
- **Implementado (Etapa 2):** migration `V1__create_core_domain_tables.sql`, entidades JPA separadas do domínio, mapeadores explícitos, repositórios por agregado e concorrência otimista na conversa. Detalhes: [`docs/persistence.md`](persistence.md), ADRs [0006](adr/0006-persistence-model-separation.md) e [0007](adr/0007-relational-tenant-isolation-and-optimistic-locking.md).
- **Planejado:** pgvector para embeddings (Etapa 7).

## 5. Isolamento entre empresas

Modelo multi-tenant com banco e schema compartilhados.

**Implementado:**
- Etapa 1 (domínio, em memória): `workspaceId` obrigatório e imutável; conversas e mensagens rejeitam objetos de outro workspace.
- Etapa 2 (banco): `workspace_id` em todas as tabelas de tenant, FKs compostas que impedem referências entre workspaces, `workspace_id` imutável por trigger, contratos de leitura que exigem `workspaceId` e atualizações localizadas por `(workspace_id, id)`. Provado com SQL direto em `TenantIsolationTests`.

- Etapa 3 (aplicação): o workspace vem da sessão autenticada e é reautorizado contra o vínculo atual a cada requisição (`WorkspaceAccess`); agentes referenciados por conversas e mensagens precisam ser membros do mesmo workspace (FKs compostas). Provado por `WorkspaceIsolationTests` e `AgentMembershipIntegrityTests`. Ver [`docs/security.md`](security.md).
- Etapa 4 (contrato): toda operação empresarial nomeia a empresa no caminho (`/api/v1/workspaces/{workspaceId}/...`), autorizada a cada requisição; a seleção da sessão é só preferência, e abas diferentes nunca operam na empresa errada ([ADR 0011](adr/0011-explicit-workspace-in-urls.md)).

**Planejado:** Row-Level Security como defesa adicional (avaliação; riscos documentados em `docs/security.md`). As futuras APIs de atendimento devem receber o mesmo contexto autorizado.

## 6. Integrações futuras (planejado)

- **WhatsApp Cloud API oficial (Etapa 8):** webhooks com validação de assinatura, processamento **idempotente** (deduplicação por ID da mensagem do provedor) e resposta rápida ao webhook com processamento posterior.
- **Provedores de LLM e embeddings (Etapas 6–7):** acessados por uma abstração própria do módulo `ai`, permitindo trocar ou combinar provedores; registro de tokens e custo por empresa para controle de gastos (Etapa 11).
- **Gmail API com OAuth (futuro):** tokens armazenados cifrados, escopos mínimos.
- **Deploy (Etapa 13):** Vercel para o frontend e AWS para backend e banco. Nada disso está configurado.

Filas distribuídas, Redis, Kafka e Kubernetes não são utilizados. Serão considerados apenas mediante necessidade medida.

## 7. Segurança e privacidade

### Implementado

- Autenticação por sessão no servidor, cookies `HttpOnly`/`Secure`/`SameSite=Lax` (configuração validada na inicialização), CSRF, Argon2id, limitação de tentativas, auditoria de segurança, padrão restritivo em todas as rotas ([`docs/authentication.md`](authentication.md), [`docs/security.md`](security.md)).
- Content Security Policy estrita com nonce por requisição, `frame-ancestors 'none'`, `Permissions-Policy`, COOP/CORP e HSTS em HTTPS ([`docs/frontend-architecture.md`](frontend-architecture.md#9-content-security-policy)).
- Credenciais apenas por variáveis de ambiente; `.env` não é versionado; `.env.example` contém somente valores ilustrativos.
- Actuator expõe **apenas** `health` (com `liveness`/`readiness`), sem detalhes de componentes fora do perfil local. Endpoints como `env`, `beans`, `configprops`, `heapdump` não são expostos — verificado por teste automatizado.
- Swagger/OpenAPI **desativado por padrão**; habilitado apenas no perfil `local`.
- O endpoint `/api/v1/info` retorna somente nome, descrição e versão do produto.
- PostgreSQL local publicado apenas em `127.0.0.1`.

### Planejado

- LGPD: minimização de dados pessoais, base legal por finalidade, política de retenção, exportação e exclusão de dados do titular, mascaramento de dados pessoais em logs, cuidado ao enviar dados pessoais a provedores de IA (Etapa 12).
- Auditoria de operações sensíveis (módulo `audit`).
- Cifragem de segredos de integração (tokens de WhatsApp/Gmail) em repouso.

## 8. Observabilidade

- **Implementado:** health checks do Actuator (`/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`) e logs padrão do Spring Boot.
- **Planejado:** logs estruturados com identificador de correlação por requisição e por conversa, métricas de atendimento e custos de IA (Etapa 11).

## 9. Decisões e limitações iniciais

- O backend não deve ser exposto publicamente: em produção, somente o BFF o acessa (requisitos em `docs/security.md`).
- Não há APIs de atendimento; os repositórios de contatos, canais, conversas e mensagens ainda não são expostos.
- Não há cadastro público, recuperação de senha, convites nem MFA.
- O build do backend exige JDK 21 (Maven Enforcer).
- O perfil `local` lê o `.env` da raiz automaticamente; outros ambientes devem fornecer variáveis de ambiente reais.
- Não há CI configurado (previsto para etapas posteriores com GitHub Actions).
- Testes de frontend: Playwright para os fluxos de autenticação (desktop e mobile), com backend isolado via Testcontainers.
