# Domínio do Ei, fala!

Este documento descreve o núcleo do domínio de atendimento **implementado na Etapa 1**: classes Java puras em `backend/src/main/java/br/com/eifala/*/domain`, sem Spring, JPA, Jackson ou SDKs externos. A persistência foi implementada na Etapa 2 **sem alterar o domínio** ([`docs/persistence.md`](persistence.md)). A Etapa 3 acrescentou identidade (`User`), vínculos com empresas (`WorkspaceMembership`) e papéis, e passou a rejeitar o caractere NUL em textos; ainda **não há API HTTP** para contatos, canais, conversas e mensagens. Autenticação e autorização: [`docs/authentication.md`](authentication.md), [`docs/security.md`](security.md). Decisões formais: [ADR 0005](adr/0005-core-domain-model.md).

## 1. Glossário

| Termo | Significado |
|-------|-------------|
| **Workspace** | Empresa ou organização cliente do Ei, fala!. Fronteira de isolamento de dados. |
| **Contato (Contact)** | Pessoa que conversa com um workspace. Pode existir sem nome, telefone ou e-mail conhecidos. |
| **Canal (Channel)** | Instância de canal de comunicação de um workspace (ex.: "WhatsApp Comercial"). |
| **Conversa (Conversation)** | Sessão de atendimento entre um contato e um workspace por meio de um canal. |
| **Mensagem (Message)** | Texto trocado dentro de uma conversa. |
| **Usuário (User)** | Identidade global de uma pessoa com acesso ao Ei, fala!. Não pertence a uma empresa; o acesso vem dos vínculos. |
| **Vínculo (WorkspaceMembership)** | Ligação entre um usuário e uma empresa, com o papel do usuário nela (`OWNER`, `ADMIN`, `AGENT`) e um status. |
| **Agente / atendente** | Usuário com vínculo na empresa que atende conversas. Conversas e mensagens o referenciam pelo id do usuário; o banco exige que exista vínculo no mesmo workspace (Etapa 3). |
| **Atendimento por IA** | Estado em que a conversa é elegível para respostas automáticas. |
| **Fila humana** | Estado em que a conversa aguarda um atendente. |
| **Mensagem produzida** | Mensagem `OUTBOUND` criada pelo sistema (IA ou atendente). **Não** significa enviada nem entregue. |

## 2. Módulos e responsabilidades

| Módulo (pacote) | Conteúdo implementado | Responsabilidade |
|-----------------|----------------------|------------------|
| `shared.domain` | `DomainChecks` | Validações reutilizadas (identificadores, textos, instantes, consistência de workspace). Kernel compartilhado mínimo; não depende de nenhum outro módulo. |
| `identity.domain` | `User`, `UserStatus`, `EmailAddress`, `PasswordPolicy`, `PasswordCredential`, `SecurityEvent` (+ tipo e motivo) | Identidade global, normalização de e-mail, política de senha, credencial separada e eventos de auditoria de segurança. |
| `workspace.domain` | `Workspace`, `WorkspaceStatus`, `WorkspaceMembership`, `WorkspaceRole`, `MembershipStatus`, `WorkspacePermission` | Empresas clientes, seu estado administrativo, vínculos com usuários e permissões por papel. |
| `contact.domain` | `Contact`, `ContactDetails` | Contatos e seus dados pessoais opcionais. |
| `integration.domain` | `Channel`, `ChannelType`, `ChannelStatus` | Apenas o conceito de canal. Nenhuma integração externa. |
| `conversation.domain` | `Conversation`, `ConversationStatus` | Ciclo de vida do atendimento. |
| `messaging.domain` | `Message`, `MessageDirection`, `MessageAuthorType` | Mensagens textuais imutáveis. |

Dependências permitidas (verificadas por ArchUnit em `DomainArchitectureTest`):

```mermaid
flowchart LR
    messaging --> conversation
    messaging --> contact
    conversation --> contact
    conversation --> integration
    identity --> shared
    workspace --> shared
    contact --> shared
    integration --> shared
    conversation --> shared
    messaging --> shared
```

Não há ciclos. O domínio depende apenas de `java.*` e de outros pacotes `..domain..`. `WorkspaceMembership` referencia o usuário só por id, então `workspace.domain` não depende de `identity.domain`.

## 3. Relacionamentos e fronteiras de agregados

Cada entidade é a raiz do seu próprio agregado. Agregados referenciam outros **apenas por identificador**; não há referências de objeto persistentes entre eles. Objetos relacionados são recebidos como parâmetros somente no momento de criar algo, para validar consistência.

```mermaid
erDiagram
    WORKSPACE ||--o{ CONTACT : "workspaceId"
    WORKSPACE ||--o{ CHANNEL : "workspaceId"
    WORKSPACE ||--o{ CONVERSATION : "workspaceId"
    CONTACT ||--o{ CONVERSATION : "contactId"
    CHANNEL ||--o{ CONVERSATION : "channelId"
    CONVERSATION ||--o{ MESSAGE : "conversationId"
    WORKSPACE ||--o{ MESSAGE : "workspaceId"
```

`Message` é um agregado separado de `Conversation` porque uma conversa pode acumular muitas mensagens e elas não participam das invariantes de estado da conversa. Consequentemente, registrar uma mensagem **não** altera `Conversation.updatedAt` (um indicador de "última atividade" fica para etapas futuras).

## 4. Entidades

Todas as entidades: construtores privados, criação por métodos de fábrica (`create`/`start…`/`received…`/`produced…`) e reconstituição por `restore(...)`, que revalida todas as invariantes (usado pelos mapeadores de persistência desde a Etapa 2). Não há setters públicos. Igualdade por `id`.

### Workspace

| Atributo | Obrigatório | Observação |
|----------|-------------|-----------|
| `id` | sim | Imutável |
| `name` | sim | Não vazio; espaços nas extremidades removidos |
| `status` | sim | `ACTIVE` ao criar |
| `createdAt`, `updatedAt` | sim | `updatedAt ≥ createdAt` |

Comportamentos: `create`, `rename`, `deactivate` (exige `ACTIVE`), `reactivate` (exige `INACTIVE`). Repetir uma transição gera `IllegalStateException`. Não há exclusão física. **A desativação é apenas registrada no domínio**; nenhuma requisição ou integração é bloqueada por ela ainda — isso caberá às operações da aplicação.

### Contact

| Atributo | Obrigatório | Observação |
|----------|-------------|-----------|
| `id`, `workspaceId` | sim | Imutáveis |
| `details.displayName`, `details.phoneNumber`, `details.email` | não | Valores em branco viram ausentes (`null`) |
| `createdAt`, `updatedAt` | sim | `updatedAt ≥ createdAt` |

- `updateDetails(ContactDetails, at)` substitui os dados como um todo; nada é inferido nem inventado.
- Validação apenas estrutural: telefone com dígitos e formatação comum (`+`, espaços, `()`, `-`, `.`) e no máximo 15 dígitos (limite E.164); e-mail com um único `@`, sem espaços, até 254 caracteres.
- `toString()` nunca expõe dados pessoais; mensagens de erro não ecoam valores.
- O `id` do contato **não** é um número de WhatsApp. Para resolver remetentes externos com segurança será necessária uma **identidade de contato por canal** (ex.: canal + identificador externo, com unicidade por workspace) — planejada para as Etapas 2 e 8. Deduplicação, unicidade e validação internacional de telefone também ficam para depois.

### Channel

| Atributo | Obrigatório | Observação |
|----------|-------------|-----------|
| `id`, `workspaceId` | sim | Imutáveis |
| `name` | sim | Não vazio; pode ser alterado |
| `type` | sim | `WHATSAPP`, `WEB_CHAT`, `EMAIL`; imutável |
| `status` | sim | `ACTIVE` ao criar |
| `createdAt`, `updatedAt` | sim | `updatedAt ≥ createdAt` |

`ACTIVE` significa **habilitado administrativamente** — não prova conexão com provedor. O canal não guarda tokens, credenciais, números do provedor nem configurações de API.

### Conversation

| Atributo | Obrigatório | Observação |
|----------|-------------|-----------|
| `id`, `workspaceId`, `contactId`, `channelId` | sim | Imutáveis |
| `status` | sim | Alterado somente pelas transições abaixo |
| `assignedAgentId` | condicional | Obrigatório em `HUMAN_HANDLING`; ausente em `AI_HANDLING` e `WAITING_FOR_HUMAN` |
| `createdAt`, `updatedAt` | sim | |
| `closedAt` | condicional | Presente se e somente se `CLOSED` |

#### Transições

```mermaid
stateDiagram-v2
    [*] --> AI_HANDLING: startWithAi
    [*] --> WAITING_FOR_HUMAN: startWaitingForHuman
    AI_HANDLING --> WAITING_FOR_HUMAN: requestHuman
    WAITING_FOR_HUMAN --> HUMAN_HANDLING: assignAgent(agentId)
    HUMAN_HANDLING --> HUMAN_HANDLING: transferTo(outro agentId)
    HUMAN_HANDLING --> AI_HANDLING: returnToAi
    AI_HANDLING --> CLOSED: close
    WAITING_FOR_HUMAN --> CLOSED: close
    HUMAN_HANDLING --> CLOSED: close
    CLOSED --> [*]
```

| De \ Operação | `requestHuman` | `assignAgent` | `transferTo` | `returnToAi` | `close` |
|---------------|:-:|:-:|:-:|:-:|:-:|
| `AI_HANDLING` | → `WAITING_FOR_HUMAN` | ✗ | ✗ | ✗ | → `CLOSED` |
| `WAITING_FOR_HUMAN` | ✗ | → `HUMAN_HANDLING` | ✗ | ✗ | → `CLOSED` |
| `HUMAN_HANDLING` | ✗ | ✗ | → `HUMAN_HANDLING` | → `AI_HANDLING` | → `CLOSED` |
| `CLOSED` | ✗ | ✗ | ✗ | ✗ | ✗ |

✗ = `IllegalStateException`, sem nenhuma alteração no objeto.

Regras adicionais:
- `transferTo` para o agente já atribuído é rejeitado (`IllegalArgumentException`).
- `returnToAi` remove a atribuição ativa.
- `close` registra `closedAt` (igual ao novo `updatedAt`). **Política de atribuição no encerramento:** `assignedAgentId` mantém o agente responsável no momento do encerramento (ausente se não havia atendimento humano). É um retrato do último responsável, não uma trilha de auditoria — histórico de atribuições será responsabilidade do módulo `audit`.
- `CLOSED` é terminal e não pode ser reaberto; uma nova sessão é uma nova conversa. Reabertura poderá ser avaliada no futuro (por exemplo, dentro de uma janela de tempo) se houver necessidade de produto.
- A conversa não verifica se o canal está ativo ao iniciar; essa política será definida pela aplicação junto com as integrações.

**Elegibilidade de IA:** `isAiHandling()` retorna `true` apenas em `AI_HANDLING`. É elegibilidade de domínio; não substitui controle de concorrência, autorização nem a reverificação do estado no momento do envio.

### Message

| Atributo | Obrigatório | Observação |
|----------|-------------|-----------|
| `id`, `workspaceId`, `conversationId` | sim | `workspaceId` e `conversationId` vêm da conversa |
| `direction` | sim | Determinada pela autoria |
| `authorType` | sim | |
| `authorId` | condicional | Obrigatório para `CONTACT` e `HUMAN_AGENT`; ausente para `AI` |
| `content` | sim | Texto não vazio, **preservado exatamente** (sem trim) |
| `occurredAt`, `recordedAt` | sim | Ver seção 6 |

| Fábrica | Direção | Autoria | `authorId` | Pré-condições |
|---------|---------|---------|-----------|---------------|
| `receivedFromContact` | `INBOUND` | `CONTACT` | id do contato | Contato no mesmo workspace **e** participante da conversa; conversa aberta |
| `producedByAi` | `OUTBOUND` | `AI` | ausente | `conversation.isAiHandling()` |
| `producedByAgent` | `OUTBOUND` | `HUMAN_AGENT` | id do agente | Conversa em `HUMAN_HANDLING` e agente igual ao atribuído |

Combinações incompatíveis de direção e autoria são rejeitadas também na reconstituição (`restore`). `restore` não reavalia o estado da conversa, pois mensagens antigas permanecem válidas depois que a conversa muda.

Mensagens são imutáveis: todos os campos são `final` e não há operações de alteração. Apenas texto é suportado; mídia, anexos, templates, edição, exclusão, status de envio/entrega/leitura e identificadores externos do WhatsApp estão fora do escopo.

**Produzida ≠ entregue:** uma mensagem `OUTBOUND` representa algo produzido pelo sistema. Envio e entrega ao destinatário dependem do canal e serão rastreados em etapas futuras (Etapa 8).

## 5. Identificação

- Todos os identificadores são `java.util.UUID` **v4** (`UUID.randomUUID()`), gerados fora do domínio (pela aplicação) e recebidos pelas fábricas.
- Identificadores são obrigatórios; `null` e o UUID nulo (`00000000-0000-0000-0000-000000000000`) são rejeitados.
- **Identificadores não são mecanismo de autorização.** Conhecer um UUID não concede acesso.
- UUID v7 (ordenável por tempo) poderá ser avaliado se houver necessidade comprovada de desempenho de índice ou ordenação. Não há gerador próprio nem biblioteca externa para isso.

## 6. Datas e horários

- Todos os instantes são `java.time.Instant` (UTC). Não se usa `LocalDateTime`.
- O domínio **nunca chama `Instant.now()`**: todo instante é recebido explicitamente (`at`, `createdAt`, `occurredAt`, `recordedAt`). A aplicação obterá o horário de um `java.time.Clock` injetado, o que torna os testes determinísticos.
- Transições exigem `at ≥ updatedAt` (instantes iguais são aceitos). `updatedAt ≥ createdAt`. Em conversas fechadas, `createdAt ≤ closedAt ≤ updatedAt`.
- **Mensagens:**
  - `occurredAt`: quando a mensagem aconteceu na origem (para recebidas, o horário informado pelo canal; para produzidas, quando foram geradas).
  - `recordedAt`: quando o Ei, fala! registrou a mensagem; não pode ser anterior à criação da conversa.
  - Mensagens **fora de ordem ou atrasadas são aceitas**: `occurredAt` pode ser arbitrariamente anterior a `recordedAt` e a outras mensagens. Ordenação para exibição é responsabilidade de quem consulta.
  - Tolerância a diferença de relógio: `occurredAt` pode ser posterior a `recordedAt` em no máximo **5 minutos** (`Message.MAX_CLOCK_SKEW`). Além disso, o valor é considerado inconsistente.

## 6.1 Identidade e vínculos (Etapa 3)

### User
- `id` obrigatório e imutável; `email` (`EmailAddress`) imutável nesta etapa; `displayName` obrigatório, até 100 pontos de código; `status` `ACTIVE`/`INACTIVE`; `createdAt`/`updatedAt` coerentes.
- `EmailAddress`: remove espaços das pontas e converte para minúsculas (`Locale.ROOT`); aceita só ASCII imprimível com um `@`; até 254 caracteres. Nunca aparece em mensagens de erro nem em `toString()`.
- `deactivate` exige `ACTIVE` e `reactivate` exige `INACTIVE`. Usuário inativo não autentica e perde as sessões.
- Credenciais não fazem parte de `User`: `PasswordCredential` guarda apenas o hash codificado, com algoritmo identificado, e nunca o imprime.
- `PasswordPolicy`: normaliza com NFKC; aceita de 12 a 128 pontos de código; não impõe regras de composição; nunca trunca.

### WorkspaceMembership
- Identidade `(workspaceId, userId)`, imutável. É criado ativo por `grant(workspaceId, userId, role, at)`.
- `changeRole` só vale para vínculos ativos e com papel diferente; o papel anterior deixa de valer.
- `deactivate`/`reactivate` controlam o acesso. Vínculos não são excluídos, porque o histórico de conversas e mensagens os referencia.
- `permissions()` devolve as permissões do papel quando ativo e nenhuma quando inativo. Quem chama também precisa verificar se o workspace está ativo, o que `WorkspaceAccessService` faz.
- `WorkspaceRole.permissions()` lista as permissões explicitamente por papel, sem hierarquia implícita. Hoje existe apenas `WORKSPACE_VIEW`.
- A política do "último proprietário" depende de outros vínculos; por isso fica nos futuros casos de uso de administração de membros ([`security.md`](security.md#política-do-último-proprietário)).

## 7. Isolamento entre empresas (estratégia inicial)

- `Workspace` é a fronteira de isolamento. `Contact`, `Channel`, `Conversation` e `Message` têm `workspaceId` obrigatório e imutável.
- Consistência em memória, centralizada em `DomainChecks.requireSameWorkspace`:
  - `Conversation.start…` exige contato e canal do mesmo workspace e herda o `workspaceId` deles.
  - `Message` herda `workspaceId` e `conversationId` da conversa; mensagens de contato exigem contato do mesmo workspace e participante da conversa.
- Não há contexto de tenant em `ThreadLocal`.

### Limitações (importante)

- **A presença de `workspaceId`, isoladamente, não garante isolamento real.** As verificações acima só valem quando os objetos relacionados são carregados corretamente e passados ao domínio.
- `restore(...)` aceita identificadores crus; ele não consegue verificar se os objetos referenciados pertencem ao mesmo workspace.
- Um `workspaceId` recebido de fora (por exemplo, numa requisição) **não é prova de autorização**.
- **Etapa 2 (implementado):** chaves estrangeiras compostas impedem no PostgreSQL associações entre workspaces distintos, inclusive para objetos criados com `restore(...)`; repositórios sempre filtram por workspace. Ver [`docs/persistence.md`](persistence.md#10-isolamento-entre-workspaces).
- **Etapa 3 (implementado):** o workspace de uma requisição vem da sessão autenticada e é reautorizado contra o vínculo atual (`WorkspaceAccess`); agentes referenciados precisam ser membros do mesmo workspace (FKs compostas). Ver [`docs/security.md`](security.md).

## 8. Erros

- `IllegalArgumentException`: argumento inválido (ausente, em branco, formato inválido, workspace divergente, instante inconsistente).
- `IllegalStateException`: operação incompatível com o estado atual (transição inválida, conversa encerrada, autoria incompatível com o estado da conversa).
- Mensagens em inglês, nomeando o campo, **sem incluir valores** (conteúdo de mensagens, telefones, e-mails).
- Toda operação valida argumentos e estado antes de alterar qualquer campo: uma operação rejeitada não produz alteração parcial.
- Não há hierarquia de exceções personalizadas no domínio. Na API, as exceções de aplicação viram Problem Details sem expor mensagens internas (Etapa 3).
- Textos (`requireText`, `requireNonBlank`, `optionalText`) rejeitam o caractere NUL (U+0000), que o PostgreSQL não armazena em `TEXT`. Correção da Etapa 3: antes, um objeto válido no domínio falhava só ao ser persistido.

## 9. Decisões adiadas

| Tema | Etapa prevista |
|------|----------------|
| Mapeamento para tabelas, migrations, FKs compostas por workspace, concorrência otimista (versão) | Implementado na Etapa 2 |
| Usuários/atendentes, papéis, autorização por workspace, efeito da desativação de workspace nas operações | Implementado na Etapa 3 |
| Administração de membros (convites, mudança de papel, desativação) e política do último proprietário | futura |
| Indicador de última atividade da conversa, ordenação de mensagens para exibição | 5 |
| Política de mensagem recebida após encerramento (nova conversa automática), reabertura | 5/8 |
| Identidade de contato por canal, deduplicação, identificadores externos de mensagem, idempotência de webhooks, status de envio/entrega | 8 |
| Mídia, anexos e templates | 8+ |
| Trilha de auditoria de transições e atribuições | 12 (a Etapa 3 cobre só eventos de segurança) |
| Eventos de domínio | Quando houver consumidor real |
