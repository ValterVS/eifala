# 0011 — Workspace explícito na URL de toda operação empresarial

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

O ADR 0009 guarda o workspace selecionado na sessão como preferência e reautoriza essa seleção a cada requisição. A sessão, porém, é uma só para todas as abas do navegador. Se a aba 1 mostra a empresa A e a aba 2 troca para B, qualquer operação da aba 1 que dependa da seleção da sessão seria executada em B sem aviso. Com a central de atendimento (Etapa 5), isso poderia significar responder ao cliente de uma empresa a partir da tela de outra.

## Decisão

- Toda operação sobre dados de uma empresa nomeia a empresa no caminho: `/api/v1/workspaces/{workspaceId}/...`. O `WorkspaceAccessArgumentResolver` autoriza esse id a cada requisição (usuário, empresa e vínculo ativos; papel e permissões lidos do banco). O id do caminho é um pedido, nunca uma autorização.
- A seleção da sessão continua existindo só como preferência: decide para onde `/app` leva. O acesso explícito não lê nem altera essa seleção.
- O frontend coloca a empresa na URL (`/app/{workspaceId}/...`), e cada aba trabalha na empresa da sua URL. Trocar de empresa é uma navegação para outra URL, depois de registrar a preferência com `PUT /api/v1/auth/workspace` (auditado).
- Um teste de contrato (`WorkspaceScopedEndpointContractTests`) falha se algum handler receber `WorkspaceAccess` sem `{workspaceId}` no caminho. A única exceção é o `GET /api/v1/workspaces/current`, somente leitura.
- Ids que não são UUID resultam em 400 sem ecoar o valor. Empresa alheia, inexistente ou desativada recebe o mesmo 403.

## Alternativas consideradas

- **Cabeçalho de "workspace esperado" com 409 em caso de divergência.** Detecta o contexto desatualizado, mas mantém a seleção global como alvo implícito e depende de o cliente sempre enviar o cabeçalho. Foi descartado como mecanismo principal.
- **Uma sessão por aba** (`sessionStorage`). Contraria a regra de não guardar nada da sessão no navegador e quebraria a abertura de links em nova aba.
- **Slug legível na URL.** Desejável para a experiência, mas exige um campo novo, unicidade e regras de renomeação. Fica para uma etapa futura; o UUID funciona e não revela nada além do que o próprio usuário já acessa.

## Consequências

- URLs ficam um pouco mais longas, com o UUID da empresa.
- Cada requisição escopada continua custando uma leitura de vínculo e de workspace, como no ADR 0009.
- Novos controllers escopados devem usar `@RequestMapping("/api/v1/workspaces/{workspaceId}/<recurso>")`. Novas rotas do BFF que alteram estado recebem o `workspaceId` da URL da página, nunca de um estado global do cliente.
- Este ADR complementa o 0009, que continua valendo, e substitui a orientação anterior de usar `requireSameWorkspace` com a seleção da sessão.
