# 0013 — Content Security Policy com nonce por requisição

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

O frontend é a única superfície do Ei, fala! exposta ao navegador e lida com sessões autenticadas. Até a Etapa 3 não havia CSP. O Next.js 16 com Cache Components pré-renderiza um "shell" estático das páginas. Scripts nesse shell não podem levar um nonce gerado por requisição e seriam bloqueados por uma política estrita. A integridade por hash (SRI) do Next.js é experimental e não cobre os scripts inline de dados.

## Decisão

- `proxy.ts` gera um nonce aleatório (128 bits) por requisição de página e envia a política no cabeçalho da resposta e da requisição. O Next.js aplica o nonce aos seus scripts e estilos.
- **Política de produção:**
  - `script-src 'nonce-…' 'strict-dynamic'` e `style-src 'self' 'nonce-…'`;
  - `default-src`, `img-src`, `font-src`, `connect-src`, `form-action` e `manifest-src` restritos a `'self'`;
  - `object-src`, `base-uri`, `frame-ancestors`, `frame-src`, `worker-src` e `media-src` em `'none'`;
  - `upgrade-insecure-requests` só em HTTPS;
  - sem `unsafe-inline`, `unsafe-eval` nem curingas.
- **Todas as páginas são renderizadas por requisição:** o layout raiz espera a requisição (`connection()`) e declara `instant = false`, então nenhum shell estático sem nonce é servido.
- **Desenvolvimento** (`next dev`) acrescenta `'unsafe-eval'` em scripts e `'unsafe-inline'` em estilos, exigências do modo de desenvolvimento do React e do Next.js. Os testes E2E sempre usam o build de produção.
- **HSTS** só é enviado quando a origem pública configurada (`EIFALA_WEB_ORIGIN`) é HTTPS.
- Respostas JSON do BFF recebem `default-src 'none'; frame-ancestors 'none'`.

## Consequências

- **Proteção:** scripts injetados não executam (verificado em teste E2E); fluxos reais rodam sem violações.
- **Custo:**
  - não há HTML estático nem cache de páginas em CDN;
  - cada página é renderizada no servidor;
  - é aceitável porque quase todas as páginas dependem da sessão e já eram dinâmicas.
- **Restrições para o código:**
  - nenhum componente pode usar atributo `style=""` renderizado no servidor;
  - scripts de terceiros precisam do nonce;
  - origens externas exigem revisão desta política.
- Se o Next.js oferecer hashes estáveis para scripts inline, a renderização por requisição pode ser reavaliada.
