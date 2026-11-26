# Segurança — Ei, fala!

Visão de segurança **implementada até a Etapa 3**: autorização, isolamento entre empresas, revogação de acesso, auditoria, LGPD e requisitos de produção. Autenticação, sessões, cookies, CSRF e BFF estão em [`authentication.md`](authentication.md).

> A existência destes controles e dos testes não torna a plataforma pronta para produção nem para comercialização pública. Veja a [seção 11](#11-antes-do-lançamento-público).

## 1. Camadas de proteção

A segurança é composta, nesta ordem, por:
1. identidade autenticada (sessão no servidor);
2. vínculo ativo com a empresa;
3. contexto de workspace autorizado;
4. permissões verificadas no backend;
5. consultas restritas ao workspace;
6. integridade relacional no PostgreSQL;
7. testes de isolamento.

Nenhuma camada depende do frontend: o Next.js apenas encaminha. Acessar o Spring Boot diretamente passa pelas mesmas verificações, e os testes de isolamento chamam o backend diretamente.

No navegador, a Content Security Policy com nonce por requisição e os cabeçalhos de segurança (Etapa 4, [ADR 0013](adr/0013-nonce-content-security-policy.md)) reduzem o impacto de uma eventual injeção de script. São defesa em profundidade, nunca substituem as camadas acima.

## 2. Usuários, empresas e vínculos

```mermaid
erDiagram
    USERS ||--o| USER_CREDENTIALS : "tem (separado)"
    USERS ||--o{ WORKSPACE_MEMBERSHIPS : participa
    WORKSPACES ||--o{ WORKSPACE_MEMBERSHIPS : possui
    WORKSPACE_MEMBERSHIPS ||--o{ CONVERSATIONS : "atendente atribuído (workspace_id, assigned_agent_id)"
    WORKSPACE_MEMBERSHIPS ||--o{ MESSAGES : "autor humano (workspace_id, human_agent_author_id)"
    USERS {
        uuid id PK
        varchar email UK "normalizado, global"
        text display_name
        varchar status "ACTIVE | INACTIVE"
    }
    USER_CREDENTIALS {
        uuid user_id PK, FK
        text password_hash "{argon2}..."
    }
    WORKSPACE_MEMBERSHIPS {
        uuid workspace_id PK, FK
        uuid user_id PK, FK
        varchar role "OWNER | ADMIN | AGENT"
        varchar status "ACTIVE | INACTIVE"
    }
```

- Um usuário pode participar de várias empresas, e uma empresa pode ter vários usuários. Existe um vínculo por par, e o par nunca muda: um trigger impede alterar `workspace_id`/`user_id`.
- O papel é específico de cada empresa: o mesmo usuário pode ser `OWNER` em uma e `AGENT` em outra.
- Vínculos **não são excluídos**: o acesso é revogado com `INACTIVE`. Conversas e mensagens históricas continuam referenciando o atendente, e a FK impede apagar um vínculo usado pelo histórico.
- Não existe papel global (`SUPER_ADMIN`) nem acesso implícito a outras empresas.

### Política do último proprietário

Nenhuma operação administrativa poderá deixar uma empresa sem `OWNER` ativo. Rebaixar, desativar ou (no futuro) remover o último proprietário ativo deve ser recusado no caso de uso, dentro da transação, com bloqueio dos vínculos da empresa (`SELECT ... FOR UPDATE`) para evitar corrida entre dois administradores.

**Limitação atual:** ainda não existem casos de uso nem APIs de administração de membros, então a política está apenas documentada. O provisionamento sempre cria o primeiro `OWNER`.

## 3. Papéis e permissões

As permissões são listadas explicitamente por papel em `WorkspaceRole.permissions()`. Não há hierarquia implícita por ordem de enum nem comparação de texto. Só existe no código a permissão usada por uma operação real.

**Implementada:**

| Permissão | OWNER | ADMIN | AGENT | Usada por |
|-----------|:-----:|:-----:|:-----:|-----------|
| `WORKSPACE_VIEW` | ✓ | ✓ | ✓ | `GET /api/v1/workspaces/current` |

**Matriz preliminar** (permissões entram no código junto com a operação que as exige):

| Permissão futura | OWNER | ADMIN | AGENT | Observação |
|------------------|:-----:|:-----:|:-----:|------------|
| `WORKSPACE_MANAGE` (dados, desativação) | ✓ | dados básicos | — | desativar a empresa: só OWNER |
| `MEMBERS_MANAGE` | ✓ | ✓ (exceto conceder/retirar OWNER) | — | política do último proprietário |
| `CHANNELS_MANAGE` | ✓ | ✓ | — | |
| `CONVERSATIONS_VIEW` | ✓ | ✓ | ✓ | |
| `CONVERSATIONS_HANDLE` | ✓ | ✓ | ✓ | assumir/transferir/responder |
| `KNOWLEDGE_MANAGE` | ✓ | ✓ | — | |
| `AI_SETTINGS_MANAGE` | ✓ | ✓ | — | |
| `ANALYTICS_VIEW` | ✓ | ✓ | — | |
| Faturamento e exclusão da empresa | ✓ | — | — | exclusivos de OWNER |

## 4. Fluxo de autorização

```mermaid
flowchart TD
    R[Requisição] --> F1{Sessão válida?<br/>inatividade 30 min, absoluta 12 h}
    F1 -- não --> U401[401]
    F1 -- sim --> F2{Usuário existe e ACTIVE?}
    F2 -- não --> INV[invalida sessão + SESSION_INVALIDATED] --> U401
    F2 -- sim --> A{Rota pública/autenticada<br/>ou escopada?}
    A -- autenticada --> OK[Controller]
    A -- escopada --> E{"{workspaceId} no caminho?"}
    E -- sim --> M{Workspace ACTIVE e<br/>vínculo ACTIVE no banco?}
    E -- "não (só /workspaces/current)" --> W{Workspace selecionado<br/>na sessão?}
    W -- não --> NS[403 workspace-not-selected]
    W -- sim --> M
    M -- não --> D[WORKSPACE_ACCESS_DENIED<br/>403 workspace-access-denied]
    M -- sim --> C[WorkspaceAccess<br/>userId, workspaceId, papel, permissões]
    C --> P{access.require(permissão)}
    P -- não --> PD[403 permission-denied]
    P -- sim --> UC[Caso de uso consulta só access.workspaceId]
```

- `WorkspaceAccess` só pode ser criado por `WorkspaceAccessService`, pois o construtor é restrito ao pacote. Controllers o recebem por argumento resolvido a partir da sessão e não chamam o serviço diretamente (regras ArchUnit).
- O workspace nunca vem do cliente: `workspaceId`, `userId` ou `role` enviados no corpo, na query ou em cabeçalhos (`X-Workspace-Id`, `X-Tenant-Id`, `X-User-Id`) são ignorados (testes 4–6).
- Com `{workspaceId}` no caminho, o resolver autoriza **esse** workspace (seção 4.1). A chamada `access.requireSameWorkspace(id)` no controller fica como verificação redundante.
- 404 versus 403: negações de workspace respondem sempre 403 com a mesma mensagem, quer o workspace exista, pertença a outra empresa ou esteja desativado. A existência não é revelada. Recursos de outras empresas em APIs futuras devem responder 404, como os repositórios já fazem.

### 4.1 Workspace explícito (contrato para todas as operações empresariais)

**Problema.** A sessão é uma só para todas as abas do navegador. Se a aba 1 mostra a empresa A e a aba 2 troca a seleção para B, uma operação disparada na aba 1 e resolvida pela seleção da sessão seria executada **silenciosamente em B**.

**Contrato (obrigatório a partir desta etapa):**
1. **Toda operação sobre dados de uma empresa nomeia a empresa no caminho:** `/api/v1/workspaces/{workspaceId}/...`. Isso vale para leituras e, principalmente, para operações que alteram estado.
2. O backend autoriza esse `{workspaceId}` **a cada requisição**, contra a identidade autenticada e o vínculo atual (usuário, empresa e vínculo `ACTIVE`, papel e permissões lidos do banco). A negação é auditada (`WORKSPACE_ACCESS_DENIED`) e responde 403 igual para empresa alheia, inexistente ou desativada.
3. O id no caminho é **um pedido, não uma autorização**. Ids no corpo, na query ou em cabeçalhos continuam ignorados.
4. A seleção guardada na sessão é **só uma preferência**: decide para onde `/app` leva depois do login. Ela nunca define o alvo de uma operação, e o acesso explícito não lê nem altera essa seleção.
5. O frontend carrega a empresa na URL: `/app/{workspaceId}/...`. Cada aba fica na empresa da própria URL, e links e formulários dentro dela apontam para a mesma empresa. Trocar de empresa numa aba não muda o que as outras abas exibem nem o alvo das operações delas.
6. A única rota escopada pela sessão é `GET /api/v1/workspaces/current`, somente leitura, mantida por compatibilidade.

**Como é garantido:**
- `WorkspaceAccessArgumentResolver`: quando o mapeamento do handler declara `{workspaceId}`, o `WorkspaceAccess` é criado para esse workspace por `SelectedWorkspaceSession.authorizeExplicit` (via `WorkspaceSelection.reauthorize`, que audita negações). Sem a variável, o resolver usa a seleção da sessão. Um id que não é UUID resulta em 400 `invalid-input`, sem ecoar o valor.
- `WorkspaceScopedEndpointContractTests` percorre todos os handlers registrados e falha se algum receber `WorkspaceAccess` sem `{workspaceId}` no caminho, com exceção de `GET /api/v1/workspaces/current`. Verifiquei que o teste falha quando a exceção é removida.
- `WorkspaceIsolationTests` (seção 5, cenários 16–22) inclui o caso das duas abas: a seleção muda para B e a leitura explícita de A continua devolvendo A com o papel de A, sem alterar a seleção.
- **Contexto desatualizado:** quando o acesso à empresa da URL é revogado, a próxima requisição da aba recebe 403, e a página leva o usuário para `/select-workspace?acesso=indisponivel` com uma mensagem. Não existe estado empresarial no cliente que possa sobreviver à troca.

**Para as próximas etapas:** cada novo controller escopado usa `@RequestMapping("/api/v1/workspaces/{workspaceId}/<recurso>")` e recebe `WorkspaceAccess`. Cada nova rota do BFF que altera estado em nome de uma empresa recebe o `workspaceId` da URL da página, nunca de um estado global do cliente.

## 5. Isolamento entre empresas: evidências

`WorkspaceIsolationTests` (24 testes) usam sessões reais, cookies reais e linhas reais no PostgreSQL. Os dois workspaces independentes têm:
- um usuário exclusivo de A;
- um usuário exclusivo de B;
- um usuário OWNER em A e AGENT em B;
- um vínculo inativo;
- um usuário inativo;
- um membro de empresa desativada.

| # | Cenário | Resultado verificado |
|---|---------|----------------------|
| 1, 15 | Usuário de A lista e acessa | só A; `/workspaces/current` devolve A com papel real |
| 2 | Seleção explícita de A | 200 com permissões |
| 3 | Seleção de B sem vínculo | 403, auditado `NO_MEMBERSHIP`; seleção anterior intacta |
| — | B inexistente × B alheio | respostas idênticas |
| 4 | Sessão de B com `userId`/`role`/`X-User-Id` de A | 403; `/me` continua sendo B |
| 5, 6 | `workspaceId` de B no corpo, na query e em cabeçalhos | ignorado: continua A |
| 7 | Membro de A e B | OWNER em A, AGENT em B |
| 8 | Vínculo inativo | não listado; seleção 403 (`MEMBERSHIP_INACTIVE`) |
| 9 | Vínculo desativado após seleção | próxima requisição 403; `/me` sem workspace |
| 10 | Empresa desativada após seleção | próxima requisição 403 (`WORKSPACE_INACTIVE`) |
| 11 | Papel alterado de OWNER para AGENT | próxima requisição já mostra AGENT |
| 12 | Agente | permissões apenas `WORKSPACE_VIEW`, nada administrativo |
| 13 | Sem autenticação | 401 em todas as rotas |
| 14 | Requisição direta ao backend sem CSRF | 403; seleção não muda |
| 16 | Duas abas: seleção muda para B, a aba 1 lê `/workspaces/{A}` | A com papel OWNER; seleção continua B |
| 17 | `/workspaces/{B}` sem nenhuma seleção | 200; seleção continua vazia |
| 18 | `/workspaces/{B}` sem vínculo × id inexistente | 403 idênticos, auditado `NO_MEMBERSHIP`; seleção própria intacta |
| 19 | `/workspaces/{A}` com `workspaceId` de B na query, no corpo e em cabeçalho | o caminho prevalece: A |
| 20 | Papel alterado e depois vínculo desativado, acessando `/workspaces/{A}` | o novo papel vale na hora; depois 403 (`MEMBERSHIP_INACTIVE`); B continua acessível |
| 21 | `/workspaces/{id}` com empresa desativada ou vínculo inativo | 403 |
| 22 | `/workspaces/{id}` sem sessão ou com id inválido | 401, ou 400 sem ecoar o valor |

A integridade relacional da Etapa 2 continua testada (`TenantIsolationTests`, `AgentMembershipIntegrityTests`). A camada de aplicação tem testes sem Spring (`WorkspaceAccessServiceTest`).

## 6. Revogação de acesso

| Evento | Efeito | Quando |
|--------|--------|--------|
| Logout | sessão removida do banco, cookie expirado | imediato |
| Usuário desativado | todas as sessões dele são invalidadas na próxima requisição; login recusado | próxima requisição |
| Vínculo desativado | acesso à empresa negado; seleção removida | próxima requisição |
| Empresa desativada | idem, para todos os membros | próxima requisição |
| Papel alterado | novas permissões valem | próxima requisição |
| Inatividade (30 min) / duração absoluta (12 h) | sessão rejeitada | na expiração |

Papéis e permissões nunca são lidos da sessão: a sessão guarda só o id do usuário.

## 7. Auditoria de segurança

Tabela `security_audit_events` (V4). É somente inserção: um trigger impede `UPDATE`, e a gravação usa transação própria (`REQUIRES_NEW`), então falhas de login não se perdem com o rollback da operação.

| Evento | Quando | Dados |
|--------|--------|-------|
| `LOGIN_SUCCEEDED` | login aceito | usuário |
| `LOGIN_FAILED` | credenciais recusadas ou bloqueio por tentativas | usuário **somente se a conta existe**; motivo `BAD_CREDENTIALS`, `UNKNOWN_ACCOUNT`, `USER_INACTIVE` ou `RATE_LIMITED` |
| `LOGOUT` | logout | usuário |
| `WORKSPACE_SELECTED` | seleção autorizada (inclusive automática no login) | usuário, workspace |
| `WORKSPACE_ACCESS_DENIED` | seleção ou reautorização negada | usuário, workspace solicitado, motivo |
| `SESSION_INVALIDATED` | duração absoluta, usuário inativo ou inexistente | usuário, motivo |

- **Nunca** são registrados senhas, hashes, cookies, tokens CSRF, identificadores de sessão, corpos de requisição, conteúdo de mensagens, e-mails digitados nem IPs. O formato da tabela impede (teste verifica as colunas), e as mesmas regras do domínio valem por CHECK.
- **Volume:** falhas de login, únicas que um anônimo dispara à vontade, têm orçamento de 120 registros por minuto por instância. O excedente é contado e reportado no log da aplicação, sem dados pessoais. Os demais eventos sempre são gravados.
- **Retenção preliminar:** 180 dias. Um job diário (`SecurityAuditRetention`) apaga eventos mais antigos. A política definitiva será revista com a LGPD (Etapa 12).
- Não há painel de auditoria nesta etapa.

## 8. Endpoints e respostas

O padrão é restritivo: somente `/api/v1/info`, health checks, `GET /api/v1/auth/csrf` e `POST` de login/logout são públicos. Swagger é público apenas no perfil `local`. Todo o resto exige sessão. Não há `permitAll` amplo em `/api/**`, e uma rota nova nasce protegida (teste `unknownApiRoutesAreNotPublicByOmission`).

| Status | Uso |
|--------|-----|
| 400 | entrada inválida (sem ecoar valores) |
| 401 | sem autenticação ou credenciais inválidas (sem redirecionamento HTML, sem `WWW-Authenticate`) |
| 403 | CSRF, origem recusada, workspace negado, permissão insuficiente |
| 404 | rota inexistente para usuário autenticado; recursos de outras empresas (repositórios) |
| 409 | conflito de integridade ou concorrência |
| 429 | limite de tentativas de login (`Retry-After`) |
| 500 | erro inesperado, genérico, com detalhes só no log |

Actuator expõe somente `health`. `env`, `beans`, `configprops`, `heapdump` etc. não existem (401 sem sessão, 404 com sessão).

## 9. LGPD e imutabilidade de mensagens

O trigger `tr_messages_immutable` continua impedindo qualquer `UPDATE` em `messages`. Não há bypass genérico, não foi concedida permissão para desabilitar triggers, e não existe exclusão em massa.

**Estratégia futura (não implementada):**
- **Anonimização controlada:** uma função `SECURITY DEFINER` específica, por exemplo `anonymize_message(id, motivo)`, que substitui o conteúdo por um marcador e grava a operação em auditoria, executada por um papel de banco dedicado. O trigger passaria a permitir apenas essa transição, identificada por uma variável de sessão definida pela própria função, nunca por um "desliga trigger".
- **Eliminação legítima** (pedido do titular): fluxo próprio, com autorização específica (permissão exclusiva, possivelmente dupla aprovação), registro em auditoria e efeito também em backups e réplicas, conforme a política.
- **Retenção:** prazos por finalidade (conversas, auditoria, sessões), com rotinas de expurgo documentadas.
- **Auditoria de operações excepcionais:** quem, quando, por quê e sobre qual titular, sem copiar o conteúdo removido.

Nada disso constitui conformidade integral com a LGPD.

## 10. Row-Level Security (não implementado)

O PostgreSQL RLS pode virar uma **segunda camada** no futuro: políticas `USING (workspace_id = current_setting('eifala.workspace_id')::uuid)`. Ele **não substitui** a autorização da aplicação. Riscos a tratar antes de adotar:
- **Pool de conexões:** o tenant teria de ser definido com `SET LOCAL` em cada transação; um `SET` sem `LOCAL` vazaria para a próxima requisição que reutilizasse a conexão.
- **Operações sem transação** ou fora do fluxo normal (jobs, migrations, limpeza de sessões) precisariam de papéis próprios.
- **Privilégios:** o usuário da aplicação não pode ser dono das tabelas nem ter `BYPASSRLS`; seriam necessários papéis separados para migrations (Flyway) e para a aplicação.
- **Operações administrativas e entre empresas** (provisionamento, suporte, relatórios agregados) exigiriam papéis e políticas explícitos.
- Custo de desempenho das políticas e complexidade de diagnóstico.

## 11. Antes do lançamento público

Obrigatório antes de disponibilizar o sistema publicamente:
- **Rede e transporte:**
  - HTTPS em todos os acessos, com HSTS no domínio público;
  - backend sem porta pública, acessível apenas pelo BFF em rede privada;
  - `EIFALA_WEB_ORIGIN` configurado.
- **Abuso e fluxos de conta:**
  - limitação de tentativas distribuída e proteção na borda (WAF/rate limit com IP confiável);
  - recuperação de senha segura, convites por e-mail, confirmação de e-mail e cadastro, se houver, todos com proteção contra abuso;
  - autenticação multifator, no mínimo para OWNER e ADMIN;
  - checagem de senhas vazadas.
- **Administração de membros:**
  - casos de uso de administração de membros com a política do último proprietário;
  - revogação explícita de todas as sessões de um usuário, por exemplo ao trocar a senha.
- **Proteções web:** a CSP com nonce já existe (Etapa 4). Falta ativar `EIFALA_WEB_ORIGIN` com `https://`, que liga HSTS e `upgrade-insecure-requests`, e revisar a política quando houver qualquer origem externa (por exemplo, mídia do WhatsApp ou CDN).
- **Operação e conformidade:**
  - monitoramento e alertas sobre os eventos de auditoria;
  - revisão de retenção e da LGPD (base legal, direitos do titular, anonimização);
  - gestão de segredos em produção, sem `.env` em servidores;
  - verificação contínua de dependências (OWASP Dependency-Check/OSV, `npm audit`) em CI;
  - teste de intrusão independente.
