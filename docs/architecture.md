# Arquitetura do Ei, fala!

> Toda boa conexão começa com uma conversa.

Este documento descreve a arquitetura **implementada** e a arquitetura **planejada**. Cada seção indica claramente o que já existe no código. Decisões formais estão em [`docs/adr/`](adr/README.md).

## 1. Visão geral

O Ei, fala! é uma plataforma de atendimento inteligente para pequenas e médias empresas brasileiras: centraliza conversas com clientes (inicialmente via WhatsApp Cloud API oficial), automatiza respostas com IA fundamentada na base de conhecimento de cada empresa e permite transferência para atendimento humano.

```text
 Navegador ──► eifala-web (Next.js) ──► eifala-backend (Spring Boot) ──► PostgreSQL
                 Server Components        monólito modular               (Flyway)
                                               │
                                               └─► (futuro) WhatsApp Cloud API, provedores de LLM/embeddings, Gmail API
```

| Componente | Estado atual (Etapa 2) |
|------------|-------------------|
| `eifala-backend` | **Implementado:** aplicação Spring Boot, endpoint de identificação, health checks, OpenAPI (perfil local), conexão PostgreSQL, Flyway configurado; núcleo do domínio em Java puro (workspace, contato, canal, conversa, mensagem) e sua persistência (migration V1, repositórios, isolamento relacional entre workspaces) — ainda sem API de negócio nem autenticação. |
| `eifala-web` | **Implementado:** página inicial mínima que consulta o backend em tempo real. |
| PostgreSQL | **Implementado:** Docker Compose local com volume persistente e health check. Tabelas `workspaces`, `contacts`, `channels`, `conversations`, `messages` (Flyway V1). |
| Integrações externas | **Planejado.** Nenhuma integração existe. |

## 2. Monólito modular

O backend é um único artefato implantável, organizado por módulos de negócio (ver [ADR 0002](adr/0002-modular-monolith.md)).

### Implementado

```text
br.com.eifala
├── EifalaBackendApplication   # ponto de entrada
├── platform                   # preocupações técnicas transversais (Spring)
│   ├── ApiInfoController      # GET /api/v1/info
│   └── OpenApiConfiguration   # metadados OpenAPI
├── shared/domain              # DomainChecks (validações comuns do domínio)
├── workspace/domain           # Workspace, WorkspaceStatus
├── contact/domain             # Contact, ContactDetails
├── integration/domain         # Channel, ChannelType, ChannelStatus
├── conversation/domain        # Conversation, ConversationStatus
└── messaging/domain           # Message, MessageDirection, MessageAuthorType
```

Cada módulo de negócio também tem `application/port` (contratos de repositório) e `infrastructure/persistence` (entidades JPA, mapeadores e adaptadores, todos package-private) — ver [`docs/persistence.md`](persistence.md). Os pacotes `*/domain` são Java puro (sem Spring, JPA ou Jackson). Regras, invariantes e diagramas: [`docs/domain.md`](domain.md). As fronteiras e a ausência de ciclos são verificadas por ArchUnit (`DomainArchitectureTest`).

### Módulos planejados

Cada módulo é criado como pacote `br.com.eifala.<module>` **somente na etapa em que recebe código real**. A coluna "Estado" indica o que já existe.

| Módulo | Pacote | Responsabilidade | Estado |
|--------|--------|------------------|--------|
| Identity | `identity` | Autenticação, usuários, credenciais, sessões/tokens | Planejado (Etapa 3) |
| Workspace | `workspace` | Empresas (tenants), membros, papéis, configurações | Domínio implementado; membros/papéis na Etapa 3 |
| Contact | `contact` | Contatos, clientes e leads | Domínio implementado; leads na Etapa 10 |
| Conversation | `conversation` | Ciclo de vida das conversas, atribuição, status | Domínio implementado |
| Messaging | `messaging` | Mensagens, envio/recebimento, normalização por canal | Domínio (texto) implementado; envio na Etapa 8 |
| Knowledge | `knowledge` | Base de conhecimento, documentos, chunks, embeddings | Planejado (Etapa 7) |
| AI | `ai` | Orquestração de LLM, prompts, persona, abstração de provedores | Planejado (Etapa 6) |
| Integration | `integration` | Canais; adaptadores de WhatsApp, Gmail e webhooks | Conceito de canal implementado; adaptadores na Etapa 8 |
| Automation | `automation` | Fluxos, qualificação de leads, coleta de dados | 10 |
| Analytics | `analytics` | Indicadores de atendimento e custos de IA | 11 |
| Audit | `audit` | Trilha de auditoria de operações relevantes | 3, 12 |

### Responsabilidades das camadas (dentro de cada módulo)

Camadas são introduzidas conforme a necessidade, sem pacotes vazios:

- **Web/API:** controllers REST, DTOs de entrada/saída, validação (Bean Validation). Não contém regra de negócio.
- **Aplicação:** casos de uso, transações, orquestração entre domínio e portas externas, verificação de autorização e de escopo da empresa.
- **Domínio:** entidades, value objects e regras de negócio, sem dependência de frameworks web.
- **Aplicação (portas):** implementado como `application/port` — interfaces de repositório; ainda não há serviços de aplicação.
- **Persistência/Infra:** implementado como `infrastructure/persistence` — entidades JPA, mapeadores explícitos e adaptadores; privados ao módulo.

Regras entre módulos: comunicação por API pública do módulo ou eventos de aplicação; nunca acesso direto a repositórios de outro módulo.

## 3. Frontend

- Next.js 16 (App Router) com Cache Components e Partial Prerendering.
- **Implementado:** a página inicial é um shell estático (nome, descrição, slogan) com o status da API transmitido por requisição (`<Suspense>` + `connection()`), obtido em `src/lib/backend-status.ts` por uma chamada real a `GET /api/v1/info` com timeout de 3 s.
- A chamada ocorre **no servidor Next.js**: o navegador não conhece o endereço da API e não há CORS configurado no backend.
- **Planejado:** design system e interface principal (Etapa 4), central de atendimento (Etapa 5). A estratégia de autenticação web (BFF com cookies `HttpOnly` vs. tokens) será decidida na Etapa 3.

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

**Planejado (Etapa 3):**
- O escopo da empresa virá da identidade autenticada, nunca de parâmetros enviados livremente pelo cliente.
- Row-Level Security do PostgreSQL será avaliado como segunda camada de defesa.

Integridade relacional não é autorização: **o isolamento multi-tenant completo ainda não está implementado.**

## 6. Integrações futuras (planejado)

- **WhatsApp Cloud API oficial (Etapa 8):** webhooks com validação de assinatura, processamento **idempotente** (deduplicação por ID da mensagem do provedor) e resposta rápida ao webhook com processamento posterior.
- **Provedores de LLM e embeddings (Etapas 6–7):** acessados por uma abstração própria do módulo `ai`, permitindo trocar ou combinar provedores; registro de tokens e custo por empresa para controle de gastos (Etapa 11).
- **Gmail API com OAuth (futuro):** tokens armazenados cifrados, escopos mínimos.
- **Deploy (Etapa 13):** Vercel para o frontend e AWS para backend e banco. Nada disso está configurado.

Filas distribuídas, Redis, Kafka e Kubernetes não são utilizados. Serão considerados apenas mediante necessidade medida.

## 7. Segurança e privacidade

### Implementado

- Credenciais apenas por variáveis de ambiente; `.env` não é versionado; `.env.example` contém somente valores ilustrativos.
- Actuator expõe **apenas** `health` (com `liveness`/`readiness`), sem detalhes de componentes fora do perfil local. Endpoints como `env`, `beans`, `configprops`, `heapdump` não são expostos — verificado por teste automatizado.
- Swagger/OpenAPI **desativado por padrão**; habilitado apenas no perfil `local`.
- O endpoint `/api/v1/info` retorna somente nome, descrição e versão do produto.
- PostgreSQL local publicado apenas em `127.0.0.1`.

### Planejado

- Spring Security com autenticação e autorização por papel e por empresa (Etapa 3).
- LGPD: minimização de dados pessoais, base legal por finalidade, política de retenção, exportação e exclusão de dados do titular, mascaramento de dados pessoais em logs, cuidado ao enviar dados pessoais a provedores de IA (Etapa 12).
- Auditoria de operações sensíveis (módulo `audit`).
- Cifragem de segredos de integração (tokens de WhatsApp/Gmail) em repouso.

## 8. Observabilidade

- **Implementado:** health checks do Actuator (`/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`) e logs padrão do Spring Boot.
- **Planejado:** logs estruturados com identificador de correlação por requisição e por conversa, métricas de atendimento e custos de IA (Etapa 11).

## 9. Decisões e limitações iniciais

- Não há autenticação: o backend não deve ser exposto publicamente nesta etapa.
- Não há API de negócio nem autorização: os repositórios existem, mas nenhum caso de uso os expõe.
- `assigned_agent_id` e `author_id` de atendentes não têm FK (não existe tabela de usuários).
- O build do backend exige JDK 21 (Maven Enforcer).
- O perfil `local` lê o `.env` da raiz automaticamente; outros ambientes devem fornecer variáveis de ambiente reais.
- Não há CI configurado (previsto para etapas posteriores com GitHub Actions).
- Não há testes de frontend automatizados; Playwright será introduzido quando houver fluxos de interface relevantes.
