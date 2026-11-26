<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->

## Ei, fala! — regras do frontend

Leia `../CLAUDE.md`, `../docs/design-system.md` e `../docs/frontend-architecture.md` antes de mudar a interface.

- Use os tokens semânticos de `src/app/globals.css` e os componentes de `src/components/ui` e `src/components/layout`; não repita hexadecimais nem estilos arbitrários.
- Server Components por padrão; Client Components só para interação. Dados do backend só pelo servidor (`src/lib/server`), nunca com `NEXT_PUBLIC_`.
- Páginas empresariais em `src/app/app/[workspaceId]/...`, com a empresa explícita na URL; registre-as em `src/lib/navigation.ts`.
- A CSP usa nonce por requisição: nada de atributo `style=""` renderizado no servidor, scripts inline ou origens externas sem revisar `src/lib/security-headers.ts`.
- Nada de dados, indicadores ou botões fictícios. A autorização é do backend; a interface só reflete as permissões devolvidas.
- Valide em desktop e mobile com `npm run test:e2e` (inclui axe-core e CSP), inspecione screenshots em `e2e-screenshots/stage-4/` e faça commits incrementais.
