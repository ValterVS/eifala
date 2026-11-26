# Persistência do Ei, fala!

Persistência relacional **implementada na Etapa 2** para os agregados do domínio (`Workspace`, `Contact`, `Channel`, `Conversation`, `Message`) e **estendida na Etapa 3** com identidade, vínculos, auditoria de segurança e sessões (seção 12). Decisões formais: [ADR 0006](adr/0006-persistence-model-separation.md) (separação de modelos) e [ADR 0007](adr/0007-relational-tenant-isolation-and-optimistic-locking.md) (isolamento relacional e concorrência otimista). Regras de negócio: [`docs/domain.md`](domain.md).

> Integridade relacional **não é** autorização. A autorização (Etapa 3) está em [`docs/security.md`](security.md).

## 1. Estratégia

- PostgreSQL 18.7, schema evoluído **somente** por Flyway (`db/migration/V1` a `V5`; a V1 já aplicada nunca é editada). Hibernate em `ddl-auto=validate`. Sem `clean`, sem `baseline-on-migrate`.
- **Modelos separados:** classes de domínio (Java puro, inalteradas) ↔ entidades JPA (infraestrutura) ↔ mapeadores explícitos em Java puro. Nenhuma anotação de framework no domínio.
- **Portas e adaptadores:** cada módulo declara contratos de repositório em `application.port` (interfaces Java) e os implementa em `infrastructure.persistence`.
- O banco replica as invariantes que conseguem ser expressas por constraints, como defesa em profundidade contra código que contorne o domínio.

## 2. Organização dos pacotes

```text
br.com.eifala
├── shared
│   ├── domain/DomainChecks
│   ├── application/PageQuery, AggregateNotFoundException
│   └── infrastructure/persistence/PersistenceInstants
├── workspace | contact | integration | conversation | messaging
│   ├── domain/                         (Etapa 1, inalterado)
│   ├── application/port/<X>Repository  (contrato público do módulo)
│   │   └── VersionedConversation       (somente conversation)
│   └── infrastructure/persistence/     (tudo package-private)
│       ├── <X>JpaEntity                (@Entity)
│       ├── <X>JpaRepository            (Spring Data, interface marcadora Repository)
│       ├── <X>Mapper                   (domínio ↔ entidade)
│       └── <X>RepositoryAdapter        (@Repository, implementa a porta)
```

Dependências: `infrastructure → application.port → domain`. Entidades JPA, repositórios Spring Data e adaptadores são **package-private**: outros módulos só enxergam a porta. Verificado por `PersistenceArchitectureTest` (ArchUnit).

Não foram criados serviços de aplicação: não há casos de uso nesta etapa.

## 3. Tabelas

```mermaid
erDiagram
    workspaces ||--o{ contacts : "workspace_id"
    workspaces ||--o{ channels : "workspace_id"
    workspaces ||--o{ conversations : "workspace_id"
    workspaces ||--o{ messages : "workspace_id"
    contacts ||--o{ conversations : "(workspace_id, contact_id)"
    channels ||--o{ conversations : "(workspace_id, channel_id)"
    conversations ||--o{ messages : "(workspace_id, conversation_id)"

    workspaces {
        uuid id PK
        text name
        varchar status
        timestamptz created_at
        timestamptz updated_at
    }
    contacts {
        uuid id PK
        uuid workspace_id FK
        text display_name "nullable"
        text phone_number "nullable"
        varchar email "nullable, 254"
        timestamptz created_at
        timestamptz updated_at
    }
    channels {
        uuid id PK
        uuid workspace_id FK
        text name
        varchar type
        varchar status
        timestamptz created_at
        timestamptz updated_at
    }
    conversations {
        uuid id PK
        uuid workspace_id FK
        uuid contact_id FK
        uuid channel_id FK
        varchar status
        uuid assigned_agent_id "nullable, sem FK"
        timestamptz created_at
        timestamptz updated_at
        timestamptz closed_at "nullable"
        bigint version
    }
    messages {
        uuid id PK
        uuid workspace_id FK
        uuid conversation_id FK
        varchar direction
        varchar author_type
        uuid author_id "nullable"
        uuid contact_author_id "gerada"
        text content
        timestamptz occurred_at
        timestamptz recorded_at
    }
```

### Tipos

| Uso | Tipo | Observação |
|-----|------|-----------|
| Identificadores | `UUID` | Gerados pela aplicação (UUID v4) |
| Instantes | `TIMESTAMPTZ` | Microssegundos (ver seção 6) |
| Enums | `VARCHAR(16/32)` + `CHECK` | Nunca ordinais |
| Nomes, telefone, conteúdo | `TEXT` | O domínio não define limite de tamanho; `VARCHAR(n)` rejeitaria valores válidos no domínio |
| E-mail | `VARCHAR(254)` | Mesmo limite do domínio |
| Versão | `BIGINT` | Concorrência otimista |

### Chaves e unicidade

| Tabela | PK | UNIQUE | FKs |
|--------|----|--------|-----|
| `workspaces` | `id` | — | — |
| `contacts` | `id` | `(workspace_id, id)` | `workspace_id → workspaces` |
| `channels` | `id` | `(workspace_id, id)` | `workspace_id → workspaces` |
| `conversations` | `id` | `(workspace_id, id)`, `(workspace_id, id, contact_id)` | `workspace_id → workspaces`; `(workspace_id, contact_id) → contacts(workspace_id, id)`; `(workspace_id, channel_id) → channels(workspace_id, id)` |
| `messages` | `id` | — | `workspace_id → workspaces`; `(workspace_id, conversation_id) → conversations(workspace_id, id)`; `(workspace_id, conversation_id, contact_author_id) → conversations(workspace_id, id, contact_id)` |

Sem unicidade de nome de workspace, telefone ou e-mail (empresas e contatos podem repetir esses dados). Nenhuma FK usa `ON DELETE CASCADE` (verificado em teste).

### CHECK constraints

| Tabela | Constraint | Regra |
|--------|-----------|-------|
| todas com nome/conteúdo | `*_not_blank` | Contém ao menos um caractere que não seja espaço ASCII (`[^ \t\n\r\f\v]`) |
| `workspaces`, `channels` | `*_status`, `ck_channels_type` | Valores válidos dos enums |
| todas | `*_updated_after_created` | `updated_at >= created_at` |
| `contacts` | `ck_contacts_phone_number_format` | Mesmo formato estrutural do domínio: `+`opcional, dígitos e `( ) - . espaço`, 1–15 dígitos |
| `contacts` | `ck_contacts_email_format` | Um `@`, sem espaços |
| `conversations` | `ck_conversations_agent_matches_status` | `HUMAN_HANDLING` exige agente; `AI_HANDLING`/`WAITING_FOR_HUMAN` sem agente; `CLOSED` livre (último responsável) |
| `conversations` | `ck_conversations_closed_at_matches_status` | `closed_at` presente se e somente se `CLOSED` |
| `conversations` | `ck_conversations_closed_at_bounds` | `created_at ≤ closed_at ≤ updated_at` |
| `conversations`, `messages` | `*_not_nil` | Agente/autor não pode ser o UUID nulo |
| `conversations` | `ck_conversations_version_not_negative` | `version >= 0` |
| `messages` | `ck_messages_direction_matches_author` | `CONTACT ⇒ INBOUND`; `AI`/`HUMAN_AGENT ⇒ OUTBOUND` |
| `messages` | `ck_messages_author_id_presence` | `author_id` ausente se e somente se `AI` |
| `messages` | `ck_messages_clock_skew` | `occurred_at ≤ recorded_at + 5 min` (igual a `Message.MAX_CLOCK_SKEW`); mensagens atrasadas são aceitas |

Os CHECKs de "não vazio" consideram apenas espaços ASCII, propositalmente **mais permissivos** que o domínio (que usa `Character.isWhitespace`): o banco nunca rejeita um valor válido no domínio.

### Triggers

| Trigger | Efeito |
|---------|--------|
| `tr_contacts/channels/conversations_workspace_immutable` | Rejeita `UPDATE` que altere `workspace_id` (transferência de propriedade), mesmo para linhas não referenciadas |
| `tr_messages_immutable` | Rejeita qualquer `UPDATE` em `messages` |

Ambos levantam `integrity_constraint_violation` (SQLSTATE 23000), traduzido pelo Spring para `DataIntegrityViolationException`.

### Índices

| Índice | Consulta beneficiada |
|--------|---------------------|
| `uq_*_workspace_id_id` (únicos) | Alvo das FKs compostas e `findByWorkspaceIdAndId` |
| `ix_contacts_workspace_created` `(workspace_id, created_at, id)` | `ContactRepository.findByWorkspaceId` (ordenada) |
| `ix_channels_workspace_created` | `ChannelRepository.findByWorkspaceId` |
| `ix_conversations_workspace_created` | `ConversationRepository.findByWorkspaceId` |
| `ix_conversations_workspace_status_created` `(workspace_id, status, created_at, id)` | `findByWorkspaceIdAndStatus` (ex.: fila humana) |
| `ix_conversations_workspace_contact`, `ix_conversations_workspace_channel` | Verificação das FKs compostas ao alterar contatos/canais e futuras consultas por contato/canal |
| `ix_messages_workspace_conversation_occurred` `(workspace_id, conversation_id, occurred_at, id)` | Histórico ordenado da conversa; também cobre as FKs para `conversations` |

Os índices foram escolhidos a partir das consultas implementadas; **não houve medição de desempenho**, e nenhum ganho é afirmado.

## 4. Garantias do banco × aplicação

| Garantido pelo PostgreSQL | Depende da aplicação/domínio |
|---------------------------|------------------------------|
| Referências nunca cruzam workspaces (FKs compostas) | Transições válidas de estado da conversa (o banco só valida estados, não a sequência) |
| `workspace_id` imutável; mensagens imutáveis | `at ≥ updated_at` nas transições |
| Estado × agente × `closed_at` coerentes | Mensagem de IA só em `AI_HANDLING`; de atendente só do agente atribuído (depende do estado no momento da criação) |
| Direção × autoria × `author_id` coerentes | `recorded_at ≥ conversation.created_at` (exigiria consulta a outra tabela) |
| Mensagem `CONTACT` vem do contato da conversa (`fk_messages_contact_author`) | Agente existe e pertence ao workspace (não há tabela de usuários) |
| Enums, formatos básicos, tolerância de relógio | Tipo do canal e IDs de contato/canal imutáveis (mapeados como `updatable=false`; sem trigger) |
| Unicidade de IDs (sem sobrescrita) | Autorização de qualquer espécie |

## 5. Mapeamento

- Mapeadores estáticos e package-private (`<X>Mapper`): `toEntity`, `toDomain` e `copyMutableState`.
- Leitura **sempre** via `restore(...)` do domínio, que revalida as invariantes; nenhum UUID é gerado na leitura; não há reflexão sobre campos privados.
- `Message.restore` não reavalia o estado atual da conversa: mensagens antigas continuam legíveis após encerramento ou mudança de estado (testado).
- Criação de objetos (fábricas do domínio) é distinta de reconstituição (`restore` nos mapeadores).
- Entidades usam IDs escalares para outros agregados: sem `@ManyToOne`/`@OneToMany`, sem EAGER, sem cascade, sem `orphanRemoval`. A conversa não carrega mensagens.
- Colunas imutáveis mapeadas com `updatable = false`; `MessageJpaEntity` é `@Immutable`.
- A coluna gerada `messages.contact_author_id` não é mapeada (existe apenas para integridade).

## 6. Precisão temporal

`TIMESTAMPTZ` guarda microssegundos; `Instant` pode ter nanossegundos. Os mapeadores **truncam** para microssegundos (`PersistenceInstants.toStoredPrecision`) ao gravar, em vez de deixar o PostgreSQL arredondar. Truncar é monotônico, então relações como `updated_at ≥ created_at` e a tolerância de relógio continuam válidas após a gravação. A semântica de negócio não muda; um objeto relido pode diferir do original apenas abaixo de 1 µs. Recomenda-se que a aplicação use um `Clock` com precisão de microssegundos quando houver casos de uso.

## 7. Contratos de repositório

| Porta | Operações |
|-------|-----------|
| `WorkspaceRepository` | `create`, `findById`, `update` |
| `ContactRepository` | `create`, `findByWorkspaceIdAndId`, `findByWorkspaceId(PageQuery)`, `update` |
| `ChannelRepository` | `create`, `findByWorkspaceIdAndId`, `findByWorkspaceId(PageQuery)`, `update` |
| `ConversationRepository` | `create → version`, `findByWorkspaceIdAndId → VersionedConversation`, `findByWorkspaceId`, `findByWorkspaceIdAndStatus`, `update(conversation, expectedVersion) → version` |
| `MessageRepository` | `record`, `findByWorkspaceIdAndId`, `findByWorkspaceIdAndConversationId(PageQuery)` |

- Toda leitura de agregado de tenant exige `workspaceId`; não há busca só por ID nem listagem global. Os repositórios Spring Data estendem a interface marcadora `Repository` (não `JpaRepository`), então **não herdam** `findAll`, `save` ou `delete`.
- Listagens são paginadas (`PageQuery`: página ≥ 0, tamanho 1–200) e ordenadas de forma determinística: `created_at, id` (contatos, canais, conversas) e `occurred_at, id` (mensagens; desempate pela ordem de bytes do UUID no PostgreSQL).
- **Criação nunca sobrescreve:** usa `EntityManager.persist` (nunca `merge`/upsert). Um ID existente — no mesmo ou em outro workspace — falha com `DataIntegrityViolationException` e o registro original permanece intacto.
- **Atualização preserva o workspace:** o adaptador localiza a linha por `(workspaceId do objeto, id)`. Um objeto reconstituído com o ID de outro workspace resulta em `AggregateNotFoundException` (o mesmo erro de "não existe", para não revelar dados de outra empresa) e nada é alterado.
- Mensagens não têm operação de atualização nem exclusão. Não há exclusão física para nenhum agregado.

## 8. Transações

- Adaptadores são `@Transactional` (propagação `REQUIRED`): cada chamada abre sua transação ou participa da transação do chamador. Leituras usam `readOnly = true`.
- Escritas fazem `flush()` dentro do método, para que violações de constraint apareçam na própria chamada (e não apenas no commit). Exceções não são capturadas nem silenciadas.
- Operações que envolverem vários agregados (por exemplo, registrar mensagem e mudar o estado da conversa) precisarão de fronteiras transacionais definidas por **serviços de aplicação** em etapas futuras.

## 9. Concorrência otimista (Conversation)

Cenário: dois atendentes assumem a mesma conversa ao mesmo tempo. A versão fica fora do domínio:

1. A leitura retorna `VersionedConversation(conversation, version)`.
2. `update(conversation, expectedVersion)` carrega a linha e rejeita se a versão armazenada for diferente da esperada (proteção contra estado lido em outra transação).
3. O `@Version` do Hibernate grava com `UPDATE … WHERE id = ? AND version = ?` (proteção contra commit concorrente entre a verificação e o flush).

Ambas as falhas resultam em `OptimisticLockingFailureException`. Testes: leitura desatualizada em transações independentes (o agente A permanece; o B é rejeitado) e transações intercaladas com `REQUIRES_NEW` (rejeitada pelo `@Version`).

`Workspace`, `Contact` e `Channel` **não** têm versão nesta etapa: suas alterações são administrativas e pouco concorrentes, e a última gravação prevalece. Pode-se adicionar `version` depois com uma migration simples, se surgir necessidade.

**Limites:** a versão protege apenas alterações persistidas da conversa. Ela não impede, sozinha, mensagens duplicadas nem corridas entre uma resposta da IA e a atribuição a um atendente (a IA pode ter lido `AI_HANDLING` antes da mudança). Isso exigirá verificação de estado e versão dentro da mesma transação nos futuros casos de uso, além de idempotência nas integrações.

## 10. Isolamento entre workspaces

Implementado nesta etapa (camada de dados):
- FKs compostas com `workspace_id` impedem referências cruzadas, mesmo por SQL direto ou por objetos reconstituídos com `restore` (testado em `TenantIsolationTests`).
- `workspace_id` imutável por trigger; contratos de leitura exigem `workspaceId`; atualizações localizam pela combinação `(workspace_id, id)`.

Etapa 3:
- Agentes referenciados por conversas (`assigned_agent_id`) e por mensagens humanas (`human_agent_author_id`) precisam ter vínculo no mesmo workspace (FKs compostas para `workspace_memberships`).
- Autorização na aplicação: o workspace vem da sessão e é reautorizado a cada requisição ([`docs/security.md`](security.md)).

Ainda **não** implementado: Row-Level Security do PostgreSQL (avaliação futura; riscos em `docs/security.md`).

## 11. Limitações e decisões adiadas

| Tema | Situação |
|------|----------|
| Política de canal ativo ao iniciar conversa | Decisão da camada de aplicação |
| Mensagem recebida após encerramento | Resolução de sessão futura (Etapas 5/8); mensagens atrasadas não devem ser perdidas silenciosamente |
| Tolerância de 5 min de relógio | Revisitar com as integrações externas (Etapa 8); domínio e banco mudam juntos |
| Última atividade da conversa | Registrar mensagem não altera `updated_at` da conversa; conceito futuro para a central (Etapa 5) |
| Unicidade de conversa aberta por contato/canal | Política não definida; nenhuma constraint criada |
| Identidade de contato por canal, IDs externos de mensagem, idempotência de webhooks, status de entrega | Etapa 8 |
| Versão em Workspace/Contact/Channel | Avaliar se houver concorrência real |
| Exclusão/anonimização (LGPD) | Etapa 12; o trigger de imutabilidade de mensagens precisará de um caminho controlado para anonimização |
| Row-Level Security | Avaliação futura (riscos de pool de conexões e privilégios em `docs/security.md`) |
| Índice para "conversas de um atendente" | Criar junto com a consulta real (Etapa 5); as FKs de agente não precisam dele, pois vínculos nunca mudam de identidade nem são excluídos |
| E-mails internacionalizados como login | Não suportados; `users.email` aceita só ASCII imprimível em minúsculas |
| Paginação por cursor (keyset) para históricos longos | Avaliar com volume real |

## 12. Identidade, vínculos, auditoria e sessões (Etapa 3)

| Migration | Conteúdo |
|-----------|----------|
| `V2__create_identity_tables.sql` | `users` (e-mail único e normalizado, `ck_users_email_format`, nome até 100 caracteres), `user_credentials` (hash que nomeia o algoritmo, separado do usuário), `workspace_memberships` (PK `(workspace_id, user_id)`, FKs para `workspaces` e `users`, CHECKs de papel e status, trigger `tr_workspace_memberships_identity_immutable`, índice `ix_workspace_memberships_user`) |
| `V3__enforce_agent_membership_constraints.sql` | Verifica antes os dados existentes e, se houver agente sem vínculo, falha com mensagem explícita sem alterar nada. Cria `fk_conversations_assigned_agent` `(workspace_id, assigned_agent_id) → workspace_memberships(workspace_id, user_id)`; a coluna gerada `messages.human_agent_author_id` (o `author_id` quando `author_type = 'HUMAN_AGENT'`); e `fk_messages_human_agent_author` |
| `V4__create_security_audit_events.sql` | `security_audit_events` com CHECKs de tipo, motivo e presença de usuário/workspace; FK para `users`; trigger `tr_security_audit_events_immutable`; índices por instante e por usuário |
| `V5__create_spring_session_tables.sql` | `SPRING_SESSION` e `SPRING_SESSION_ATTRIBUTES`, cópia do script oficial do Spring Session JDBC 4.2.0. O `ON DELETE CASCADE` dos atributos é o único cascade do schema e não toca dados de negócio |

```mermaid
erDiagram
    users ||--o| user_credentials : "user_id"
    users ||--o{ workspace_memberships : "user_id"
    workspaces ||--o{ workspace_memberships : "workspace_id"
    workspace_memberships ||--o{ conversations : "(workspace_id, assigned_agent_id)"
    workspace_memberships ||--o{ messages : "(workspace_id, human_agent_author_id)"
    users ||--o{ security_audit_events : "user_id (opcional)"
```

**Pertencimento × autorização atual.** As FKs garantem só que o agente **é ou foi** membro do workspace. Elas não olham o status do vínculo, para que conversas encerradas e mensagens antigas continuem válidas depois que um vínculo é desativado (teste `deactivatingAMembershipPreservesHistoricalMessagesAndClosedConversations`). Verificar se o vínculo está ativo e se o agente pode agir agora cabe aos casos de uso que criarem novas atribuições ou mensagens. A FK também impede excluir um vínculo usado pelo histórico.

**Atualização de bancos existentes.** O teste `MigrationUpgradeTests` aplica a V1 em um schema isolado, insere dados e migra até a versão mais recente, com dois resultados:
- dados compatíveis: preservados;
- agente sem vínculo: a V3 falha com a mensagem "Cannot enforce agent membership: N conversation(s) and M message(s) ...", e nada é apagado nem alterado. O schema fica na V2 até os dados serem corrigidos.

**Repositórios.**
- `UserRepository`: `create`, `findById`, `findByEmail`, `update`.
- `CredentialRepository`: `create`, `findByUserId`.
- `WorkspaceMembershipRepository`: `create`, `findByWorkspaceIdAndUserId`, `findAccessibleByUserId(userId, PageQuery)`, `update`.
- `SecurityAuditLog`: `append` em transação própria, `deleteOccurredBefore`.

Não existem listagens globais de usuários nem de vínculos. A unicidade de e-mail e de vínculo é garantida pelo PostgreSQL, inclusive sob concorrência.

