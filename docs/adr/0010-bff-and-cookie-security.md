# 0010 — BFF no Next.js, cookies e proteção CSRF

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

Com sessões no servidor (ADR 0008), o navegador precisa enviar o cookie de sessão ao backend sem que o JavaScript o leia, e toda operação que altera estado precisa de proteção CSRF. O frontend é Next.js; o backend não deve ficar exposto diretamente ao navegador em produção nem configurar CORS.

## Decisão

- **O Next.js é a origem do navegador** e atua como BFF. Route handlers explícitos (`/api/auth/csrf`, `/api/auth/login`, `/api/auth/logout`, `/api/auth/workspace`) encaminham, cada um, **uma única operação fixa** do backend. Não há proxy genérico nem URL fornecida pelo usuário.
- Páginas protegidas leem os dados no servidor (Server Components), repassando apenas os cookies de sessão e CSRF ao backend, sem cache.
- O BFF repassa apenas os cookies permitidos e os cabeçalhos `Accept`, `Content-Type` e `X-XSRF-TOKEN`; repassa todos os `Set-Cookie` do backend; preserva o status HTTP; aplica timeout (5 s), limite de corpo (8 KB) e `Cache-Control: no-store`; e não registra conteúdo das requisições. Não repassa nem confia em `X-Forwarded-*`.
- Requisições que alteram estado só passam pelo BFF com `Origin` igual à origem da aplicação (`EIFALA_WEB_ORIGIN` ou a própria), `Host` correspondente e `Sec-Fetch-Site: same-origin` quando presente.
- **Cookies**
  - Sessão: `__Host-eifala_session`, `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, sem `Domain` e sem `Max-Age`. No perfil `local` (HTTP), o cookie se chama `eifala_session` e não tem `Secure`; nenhum outro ambiente desativa `Secure`.
  - CSRF: `XSRF-TOKEN`, legível por JavaScript (o padrão *double submit* exige), `Secure`, `SameSite=Lax`, `Path=/`.
- **CSRF**: `CookieCsrfTokenRepository` com o tratamento SPA do Spring Security 7 (`csrf().spa()`). O frontend lê o cookie e envia o valor em `X-XSRF-TOKEN`. O token é renovado no login e apagado no logout. `SameSite` é apenas uma defesa adicional.
- O backend continua aplicando sozinho autenticação, CSRF e autorização: acessá-lo diretamente não contorna nada.

## Consequências

- Nenhum identificador de sessão em URL, corpo JSON, log ou armazenamento do navegador.
- O BFF acrescenta um salto de rede por operação.
- **Produção** exige HTTPS de ponta a ponta no domínio da aplicação. O backend não deve ter porta pública (somente rede privada acessível pelo BFF); `EIFALA_WEB_ORIGIN` deve ser configurado com a origem pública. Na ausência de um proxy confiável, o backend não usa o IP do cliente para nenhuma decisão.
- Content Security Policy completa ainda não foi definida (Etapa 12).
