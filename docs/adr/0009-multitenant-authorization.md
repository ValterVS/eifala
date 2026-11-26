# 0009 — Autorização multi-tenant por vínculo atual com o workspace

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

Usuários são identidades globais e podem atuar em várias empresas, com papéis diferentes em cada uma. Integridade relacional (ADR 0007) impede referências entre workspaces, mas não decide quem pode acessar o quê. O workspace não pode ser escolhido pelo cliente, e permissões revogadas não podem continuar valendo.

## Decisão

- **Identidade global** (`identity.User`) separada do **vínculo** (`workspace.WorkspaceMembership`, chave `(workspace_id, user_id)`), que carrega o papel (`OWNER`, `ADMIN`, `AGENT`) e o status. O vínculo pertence ao módulo `workspace`, que referencia o usuário apenas por id; `identity` depende de `workspace`, nunca o contrário (verificado por ArchUnit).
- **Sem papel global** (nenhum `SUPER_ADMIN`) e sem acesso implícito a outros workspaces.
- **Permissões explícitas por papel** (`WorkspaceRole.permissions()`), sem hierarquia derivada de ordem de enum ou comparação de strings. Só existe hoje a permissão usada por uma operação real (`WORKSPACE_VIEW`); a matriz futura está em [`docs/security.md`](../security.md).
- **Decisão centralizada** em `WorkspaceAccessService.authorize(userId, workspaceId)`, sempre a partir do estado atual no banco: workspace ativo e vínculo ativo. O status do usuário é verificado pelo módulo identity. O resultado é um `WorkspaceAccess` (usuário, workspace, papel, permissões), que **só esse serviço pode criar**.
- O workspace selecionado é guardado na sessão apenas como **preferência**. Controllers recebem `WorkspaceAccess` por um `HandlerMethodArgumentResolver` que reautoriza a seleção em cada requisição; nada do corpo, da query ou de cabeçalhos é usado. Controllers não chamam o serviço de autorização diretamente (ArchUnit).
- Negações não revelam a existência do workspace (mesma resposta 403 para inexistente, alheio ou desativado) e são auditadas.
- **Row-Level Security não foi adotado** nesta etapa; fica como possível defesa adicional (ver `docs/security.md`).
- A FK composta `(workspace_id, assigned_agent_id)` e a coluna gerada `messages.human_agent_author_id` (V3) garantem, no banco, que agentes referenciados pertençam ao workspace. Elas garantem pertencimento relacional, não autorização atual.

## Consequências

- Mudança de papel, desativação de vínculo ou de empresa valem na próxima requisição; o custo é uma leitura de vínculo e de workspace por requisição escopada.
- Futuros casos de uso que alterem dados devem receber `WorkspaceAccess` explicitamente, consultar sempre com `access.workspaceId()` e, quando a URL nomear um workspace, conferir com `requireSameWorkspace`.
- Uma sessão é compartilhada entre abas: trocar de empresa em uma aba muda a seleção das outras. Resolvido pelo [ADR 0011](0011-explicit-workspace-in-urls.md): toda operação empresarial nomeia o workspace na URL.
- A política de "último proprietário" (nunca deixar uma empresa sem `OWNER` ativo) será aplicada pelos casos de uso de administração de membros quando existirem.
