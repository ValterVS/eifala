# Arquitetura do frontend — Ei, fala!

Next.js 16.4.6 (App Router, Cache Components), React 19.3, TypeScript strict e Tailwind CSS 4. O visual e os componentes estão em [`design-system.md`](design-system.md); a autenticação, em [`authentication.md`](authentication.md); a autorização e o isolamento, em [`security.md`](security.md).

## 1. Organização

```text
web/
├── public/brand/                 # SVGs da marca (logo, símbolo, versões inversas)
├── e2e/                          # Playwright: autenticação, shell, acessibilidade, CSP
└── src/
    ├── proxy.ts                  # CSP com nonce, HSTS (HTTPS) e redirecionamento otimista
    ├── app/
    │   ├── layout.tsx            # fontes, metadados; renderização por requisição (nonce)
    │   ├── globals.css           # tokens do design system
    │   ├── icon.svg              # favicon
    │   ├── page.tsx              # entrada pública (marca + "Entrar")
    │   ├── login/                # tela e formulário de login
    │   ├── select-workspace/     # escolha de empresa e estado vazio
    │   ├── app/page.tsx          # /app: leva à empresa preferida da sessão
    │   ├── app/[workspaceId]/    # área autenticada de UMA empresa (layout = shell)
    │   └── api/auth/*            # BFF: rotas fixas (csrf, login, logout, workspace)
    ├── components/
    │   ├── ui/                   # componentes base (Button, Input, Alert, Popover…)
    │   ├── layout/               # AppShell, Sidebar, WorkspaceSwitcher, AccountMenu, StatusPage
    │   └── brand/                # BrandLogo, BrandSymbol e a geometria da marca
    ├── features/
    │   ├── authentication/       # useLogout
    │   └── workspace/            # rótulos de papéis e permissões, useSwitchWorkspace
    └── lib/
        ├── server/               # somente servidor: backend.ts, bff.ts, session.ts
        ├── client/               # navegador → BFF com CSRF
        ├── navigation.ts         # configuração da navegação
        ├── security-headers.ts   # política CSP
        └── session-cookie.ts     # nome do cookie de sessão por ambiente
```

As URLs `/login`, `/select-workspace` e `/app` foram mantidas. A área autenticada agora fica em `/app/{workspaceId}` (ADR 0011), e `/app` redireciona para lá.

## 2. Server Components e Client Components

- **Server Components por padrão:** páginas e layouts buscam dados no servidor (`lib/server/session.ts`), com o cookie do navegador e sem cache entre requisições. O `cache()` do React só evita repetir a mesma chamada dentro de uma renderização (layout e página).
- **Client Components só para interação:** formulário de login, campo de senha, `AppShell` (recolher sidebar, drawer), `Popover`, `WorkspaceSwitcher`, `AccountMenu` e as listas de seleção.
- **Fronteira:** o servidor passa ao shell só dados serializáveis vindos do backend (`ShellUser`, `ShellWorkspace`, `ShellWorkspaceOption`). Ícones e configuração de navegação são importados direto no cliente. Constantes compartilhadas ficam em módulos sem `"use client"` (por exemplo, `shell-types.ts`).
- Nada de estado global de cliente (Redux, Zustand): os dados vêm da URL e do servidor.

## 3. Layouts, contexto autenticado e ausência de "flash"

`app/app/[workspaceId]/layout.tsx`:
1. Valida o formato do id (UUID). O `proxy.ts` já responde 404 de verdade para ids malformados, sem renderizar nem chamar o backend.
2. Busca, em paralelo, `GET /api/v1/auth/me`, `GET /api/v1/workspaces/{workspaceId}` (autorizado pelo backend contra o vínculo atual) e `GET /api/v1/auth/workspaces`.
3. Trata as respostas:
   - 401 leva a `/login?sessao=encerrada`;
   - 403 da empresa (alheia, inexistente, revogada ou desativada) leva a `/select-workspace?acesso=indisponivel`;
   - falha de rede ou resposta inesperada mostra `StatusPage` sem dados.
4. Só então renderiza o `AppShell`.

O layout **espera** o backend antes de renderizar o shell, então nenhum conteúdo protegido sai antes da validação.

Como `/app/[workspaceId]` tem parâmetro dinâmico, o Next.js serve um "shell" vazio (só `<html>`/`<body>`) e continua a resposta por streaming. Quando o layout decide redirecionar (sessão inválida ou empresa negada), o status HTTP já foi enviado como 200, e o redirecionamento acontece dentro da resposta. Verificamos que esse shell não contém dados nem scripts sem nonce. Os testes E2E confirmam que a página de destino é a correta e que nenhum dado da empresa negada aparece.

Quem chega sem cookie de sessão recebe um 307 real do `proxy.ts`. Isso é conveniência; a validação real é sempre a do backend.

## 4. Navegação

`lib/navigation.ts` é a fonte única:
- **`available`:** páginas reais. Têm `segment` (caminho dentro da empresa) e `requires` (permissão devolvida pelo backend). Hoje só existe Visão geral, que exige `WORKSPACE_VIEW`.
- **`planned`:** módulos do roadmap. Nunca são links. Os marcados com `preview` aparecem na lista discreta "Em breve" (Atendimentos, Contatos, Canais, Base de conhecimento). Os demais ficam registrados sem aparecer.

**Para habilitar um módulo:**
1. Crie `src/app/app/[workspaceId]/<segment>/page.tsx`.
2. No item, mude `status` para `available` e informe `segment` e a permissão real criada no backend.
3. Atualize a matriz de permissões em `docs/security.md`.
4. Adicione o teste E2E.

O item ativo é calculado pelo caminho (`activeItem`) e marcado com `aria-current="page"`.

## 5. Permissões na interface

- O frontend **não tem matriz própria** de papéis e permissões. Ele só lê a lista `permissions` que o backend devolveu para a empresa da URL e decide o que **mostrar**.
- `features/workspace/labels.ts` traduz nomes (`OWNER` vira "Proprietário(a)") e nunca concede nada.
- Esconder um item é apresentação. O backend autoriza toda requisição, inclusive as feitas sem passar pela interface.
- Nada de `localStorage`, `sessionStorage` ou cookie do cliente decide acesso.

## 6. Troca de empresa e várias abas

- O seletor da sidebar e a tela `/select-workspace` chamam `PUT /api/auth/workspace` (BFF com CSRF). O backend autoriza e registra a preferência (auditada). Em seguida o navegador abre `/app/{novoId}`.
- O layout da empresa é chaveado pelo id da URL e renderizado de novo no servidor, então nada da empresa anterior continua na tela.
- Cada aba trabalha na empresa da própria URL. A troca em uma aba não muda as outras, e só `/app` segue a última escolha. Teste E2E "two tabs keep working on their own company".
- 403 na troca resulta em mensagem e lista atualizada; 401 leva ao login.
- **Contrato para as próximas etapas:** rotas de BFF que agirem em nome de uma empresa recebem o `workspaceId` da URL da página e chamam `/api/v1/workspaces/{workspaceId}/...` no backend. Ver [security.md §4.1](security.md#41-workspace-explícito-contrato-para-todas-as-operações-empresariais).

## 7. BFF

Sem mudanças de contrato nesta etapa: rotas fixas em `app/api/auth/*` com `forwardToBackend`, verificação de `Origin`/`Host`/`Sec-Fetch-Site`, JSON de até 8 KB, timeout de 5 s e `no-store`. Desde esta etapa, o BFF encaminha **apenas** o cookie de sessão do ambiente (`lib/session-cookie.ts`) e o `XSRF-TOKEN`. As respostas da API recebem `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`.

## 8. Preferências visuais

O estado da sidebar (recolhida ou expandida) fica no cookie `eifala_sidebar` (`SameSite=Lax`, 1 ano, `Secure` em HTTPS). Ele é lido no servidor para renderizar a largura certa sem "pulo". É só preferência visual: não contém dados pessoais, não autoriza nada e não é encaminhado ao backend.

## 9. Content Security Policy

`proxy.ts` gera um **nonce aleatório de 128 bits por requisição** (Web Crypto) e envia a política na resposta e, via cabeçalho da requisição, ao Next.js, que aplica o nonce aos próprios scripts e estilos.

**Produção** (`next build` + `next start`):

```
default-src 'self';
script-src 'nonce-…' 'strict-dynamic';
style-src 'self' 'nonce-…';
img-src 'self'; font-src 'self'; connect-src 'self'; manifest-src 'self';
media-src 'none'; worker-src 'none'; frame-src 'none'; object-src 'none';
base-uri 'none'; form-action 'self'; frame-ancestors 'none'
[; upgrade-insecure-requests]   ← só quando EIFALA_WEB_ORIGIN é https://
```

| Decisão | Motivo |
|---------|--------|
| Nonce + `'strict-dynamic'` | Só os scripts do próprio Next.js (com o nonce) executam e carregam seus chunks. Script injetado não roda (teste E2E). Não há `unsafe-inline` nem `unsafe-eval` em produção. |
| Renderização por requisição em todas as páginas | Um shell pré-renderizado no build não tem como levar o nonce, e seus scripts seriam bloqueados. Por isso o `layout.tsx` raiz espera a requisição (`connection()`) e declara `instant = false`. **Custo:** sem HTML estático nem cache de CDN para páginas. É aceitável porque quase todas dependem da sessão, e as públicas (`/`, `/login`) são leves. |
| `connect-src 'self'` | O navegador só fala com o BFF; o backend nunca é chamado direto. |
| `img-src`/`font-src 'self'` | Fontes e imagens são servidas pela aplicação (`next/font` baixa no build). |
| Sem `style=""` inline | Atributos de estilo não aceitam nonce. Cores da marca são atributos SVG (`fill`), não estilos inline. |
| HSTS (`max-age=63072000; includeSubDomains`) | Enviado só quando `EIFALA_WEB_ORIGIN` começa com `https://`. Nunca no HTTP local (teste E2E). |

**Desenvolvimento** (`next dev`): acrescenta `'unsafe-eval'` em `script-src` (o React usa `eval` para reconstruir pilhas de erro) e `'unsafe-inline'` em `style-src` (estilos injetados pelo modo de desenvolvimento). **Exceção:** só em desenvolvimento. **Risco:** nenhum em produção, porque o build não inclui essas fontes (teste E2E no build de produção). **Mitigação:** os testes E2E sempre rodam o build de produção.

**Cabeçalhos estáticos** (`next.config.ts`): `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY` (legado, equivale a `frame-ancestors`), `Referrer-Policy: same-origin`, `Cross-Origin-Opener-Policy: same-origin`, `Cross-Origin-Resource-Policy: same-origin`, `Permissions-Policy` (câmera, microfone, geolocalização, pagamento, USB e *topics* desligados) e `Cache-Control: private, no-store` nas páginas autenticadas.

**Verificação:**
- a política é entregue, com nonce diferente a cada resposta;
- todo `<script>` do HTML tem o nonce;
- login, troca de empresa e logout reais rodam sem violação (evento `securitypolicyviolation`);
- um script injetado é bloqueado;
- HSTS está ausente em HTTP.

Testes em `e2e/security-headers.spec.ts`.

**Alternativa futura:** a integridade por hash (SRI) do Next.js ainda é experimental e não cobre os scripts inline de dados (`self.__next_f`), por isso não foi adotada.

## 10. Testes

| Suíte | Cobre |
|-------|-------|
| `e2e/authentication.spec.ts` | login (teclado, erro, campos vazios), sessão, logout pelo menu, reuso de sessão invalidada, proteção de rotas, cookies (nome por ambiente), CSRF, cache, limite de tentativas (desktop e mobile), backend indisponível |
| `e2e/shell.spec.ts` | Visão geral com dados reais, item ativo, ausência de links quebrados e de módulos navegáveis fictícios, link de pular conteúdo, menu da conta (Escape e foco), seletor de empresa, sidebar recolhida e persistida, drawer mobile, formulários em 360 px, troca de empresa, duas abas, empresa sem acesso, nomes longos em 7 resoluções |
| `e2e/accessibility.spec.ts` | axe-core (WCAG 2.0/2.1/2.2 A e AA e *best practices*) em login, erro, seleção, estado vazio, Visão geral, menus abertos, drawer e sidebar recolhida; `prefers-reduced-motion` |
| `e2e/security-headers.spec.ts` | CSP (diretivas, nonce por resposta, nonce em todos os scripts, fluxos sem violação, script injetado bloqueado), demais cabeçalhos, ausência de HSTS em HTTP |

Os testes rodam no build de produção contra o backend real, isolado com Testcontainers (`npm run test:e2e`), em desktop (1440 × 900) e mobile (390 × 844). Screenshots vão para `web/e2e-screenshots/stage-4/`, que o Git ignora.
