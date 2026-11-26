# Autenticação e sessões — Ei, fala!

Este documento descreve a autenticação **implementada na Etapa 3**: identidade, senhas, sessões, cookies, CSRF, BFF, seleção de workspace e provisionamento. Autorização, isolamento, auditoria e requisitos de produção estão em [`security.md`](security.md). Decisões: [ADR 0008](adr/0008-server-side-session-authentication.md), [ADR 0009](adr/0009-multitenant-authorization.md), [ADR 0010](adr/0010-bff-and-cookie-security.md).

## 1. Visão geral

```mermaid
flowchart LR
    B[Navegador] -- "cookies HttpOnly (sessão) + XSRF-TOKEN" --> N["Next.js (BFF)<br/>/login, /select-workspace, /app<br/>/api/auth/*"]
    N -- "somente operações fixas,<br/>cookies permitidos, X-XSRF-TOKEN" --> S["Spring Boot<br/>Spring Security + Spring Session JDBC"]
    S --> P[(PostgreSQL<br/>users, user_credentials,<br/>workspace_memberships,<br/>spring_session*, security_audit_events)]
```

- O Spring Boot é a autoridade de autenticação, autorização e validação do workspace. O Next.js não decide acesso: ele repassa cookies e redireciona conforme as respostas do backend.
- Não há JWT. A sessão vive no servidor (PostgreSQL), e o navegador guarda apenas um identificador opaco em cookie `HttpOnly`.

## 2. Identidade global e credenciais

| Conceito | Onde | Regras |
|----------|------|--------|
| `User` (`identity.domain`) | tabela `users` | id UUID imutável; e-mail normalizado (sem espaços nas pontas, minúsculas, somente ASCII imprimível, até 254 caracteres) e **único globalmente** (`uq_users_email`); nome de exibição obrigatório, até 100 caracteres (pontos de código Unicode, mesmo limite no banco); status `ACTIVE`/`INACTIVE` com transições controladas; datas coerentes. |
| `PasswordCredential` (`identity.domain`) | tabela `user_credentials` | separada de `User`; guarda só o hash codificado, que nomeia o algoritmo (`{argon2}...`, verificado por CHECK); `toString()` omite o hash. |

- A unicidade do e-mail é garantida pelo PostgreSQL, inclusive sob criação concorrente (teste com 8 threads simultâneas: exatamente uma criação).
- Endereços internacionalizados (com acentos) ainda não são aceitos como login.
- Nenhum DTO, resposta, log ou evento de auditoria contém senha ou hash (verificado em testes e por ArchUnit: a camada de apresentação não acessa credenciais).

## 3. Política de senha

| Regra | Valor | Motivo |
|-------|-------|--------|
| Algoritmo | **Argon2id** (`Argon2PasswordEncoder` do Spring Security, com Bouncy Castle 1.87) | Recomendado pela OWASP; resistente a GPU/ASIC. |
| Parâmetros | memória 19 MiB, 2 iterações, paralelismo 1, sal de 16 bytes, hash de 32 bytes | Perfil mínimo recomendado pela OWASP; ~50 ms por verificação nesta máquina. |
| Evolução | `DelegatingPasswordEncoder` com id `argon2`; o hash guarda algoritmo e parâmetros | Parâmetros podem subir depois; hashes antigos continuam verificáveis. |
| Normalização | Unicode **NFKC** antes de validar, gerar o hash e verificar (`NormalizingPasswordEncoder`) | A mesma senha visível sempre gera a mesma entrada, qualquer que seja o teclado (NIST SP 800-63B). |
| Comprimento | **12 a 128** pontos de código após normalização | Mínimo razoável para senha única; máximo limita custo. Argon2 não trunca, e a aplicação nunca trunca. |
| Composição | sem regras arbitrárias (maiúsculas, símbolos etc.) | NIST SP 800-63B. Espaços e qualquer caractere são aceitos, exceto NUL. |
| Entrada no login | e-mail até 320 e senha até 1024 caracteres (Bean Validation) | Limita o trabalho por requisição. |

**Equivalência Unicode (intencional).** Com NFKC, sequências canonicamente equivalentes (por exemplo, `ç` pré-composto e `c` + cedilha combinante) e formas de compatibilidade (letras de largura total, ligaduras como `ﬁ`) viram a mesma entrada do hash. Maiúsculas/minúsculas e acentos **não** são igualados: `Conceição` e `Conceicao` são senhas diferentes. A escolha evita que a mesma senha visível falhe por causa do teclado ou do sistema operacional.

**Mesma estratégia em todos os caminhos.** O provisionamento grava o hash de `PasswordPolicy.requireAcceptable(senha)`, que já vem normalizado, e o `NormalizingPasswordEncoder` normaliza de novo. A NFKC é idempotente, então nada muda. O login passa pelo mesmo encoder. Uma senha digitada no login com mais de 128 pontos de código é verificada por inteiro e nunca casa com uma senha gravada, porque nenhuma senha gravada passa de 128.

**Compatibilidade com credenciais existentes.** O teste `PasswordAuthenticationTest.existingHashesKeepVerifying` guarda um hash gerado pelo esquema atual e exige que ele continue sendo aceito. Qualquer mudança futura de normalização ou de parâmetros que invalide senhas existentes quebra esse teste. Mudanças de parâmetros devem usar um novo identificador no `DelegatingPasswordEncoder` e rehash no login, nunca uma troca silenciosa.

O BCrypt foi descartado porque limita a entrada a 72 bytes. Pendência antes do lançamento público: checagem de senhas vazadas (por exemplo, com `CompromisedPasswordChecker`, API k-anônima).

## 4. Login

```mermaid
sequenceDiagram
    autonumber
    participant B as Navegador
    participant N as Next.js (BFF)
    participant S as Spring Boot
    participant DB as PostgreSQL
    B->>N: GET /api/auth/csrf
    N->>S: GET /api/v1/auth/csrf
    S-->>B: Set-Cookie XSRF-TOKEN (repassado)
    B->>N: POST /api/auth/login {email, password} + X-XSRF-TOKEN
    N->>N: valida Origin/Host/Sec-Fetch-Site, tamanho e JSON
    N->>S: POST /api/v1/auth/login (cookies permitidos + X-XSRF-TOKEN)
    S->>S: CsrfFilter valida o token
    S->>S: limite de tentativas (por e-mail normalizado)
    S->>DB: busca usuário e credencial
    S->>S: Argon2id (também para conta inexistente)
    S->>S: status do usuário (depois da senha)
    S->>DB: invalida sessão anterior, cria nova, grava SecurityContext
    S->>S: renova token CSRF
    S->>DB: auditoria LOGIN_SUCCEEDED / LOGIN_FAILED
    S-->>N: 200 {id, displayName, email, currentWorkspace} + Set-Cookie
    N-->>B: mesmo status, Set-Cookie repassados, no-store
```

- Implementado com `AuthenticationManager` + `DaoAuthenticationProvider`, `HttpSessionSecurityContextRepository` e `CsrfAuthenticationStrategy`, ou seja, peças do Spring Security. O controller apenas orquestra (`SessionLoginService`).
- **Sem enumeração de contas:** senha errada, e-mail inexistente, e-mail malformado e conta inativa recebem a mesma resposta 401 (`"E-mail ou senha inválidos."`). Para conta inexistente o provider faz uma verificação Argon2 de um hash fictício; para conta inativa, o status só é verificado depois da senha. Assim o tempo de resposta não distingue os casos (teste unitário `PasswordAuthenticationTest` conta as verificações de senha).
- **Fixação de sessão:** qualquer sessão enviada no login é invalidada, e uma nova é criada sem copiar atributos. Um identificador plantado por atacante nunca é adotado (teste).
- Se o usuário tiver exatamente um workspace acessível, ele é selecionado automaticamente, passando pelas mesmas verificações e pela auditoria da seleção manual.

### Limitação de tentativas

- Até 5 falhas por identificador de conta normalizado em janela deslizante de 15 minutos. Na 6ª, a resposta é **429** com `Retry-After`, sem verificar a senha. Vale igualmente para contas inexistentes, então não revela nada.
- O bloqueio é **temporário**: termina quando a falha mais antiga sai da janela. Login bem-sucedido zera o contador.
- Na memória fica só o SHA-256 do identificador, nunca o e-mail. No máximo 10.000 identificadores são rastreados; quando o limite é atingido, os expirados saem primeiro e depois o menos recente.
- **Limitações conhecidas** (nenhuma delas é corrigida nesta fase; todas estão aqui para não serem esquecidas):
  - **Limite por conta, não por origem.** A chave é apenas o e-mail normalizado. Isso protege cada conta contra adivinhação de senha, mas não freia um atacante que tenta uma senha em muitas contas (*password spraying*).
  - **Bloqueio provocado por terceiros.** Quem souber o e-mail de alguém pode errar a senha 5 vezes de propósito e bloquear o login daquela pessoa por até 15 minutos, mesmo com a senha correta. O bloqueio é temporário e não muda a conta, mas é uma forma de negação de serviço direcionada.
  - **Local à instância.** O estado fica na memória: cada instância conta separadamente, e um reinício zera tudo.
  - **Sem proteção distribuída.** Não há armazenamento compartilhado do contador (Redis está fora do escopo aprovado).
  - **Sem IP de origem confiável.** O IP do cliente não é usado, porque atrás do BFF o backend só vê o servidor Next.js, e `X-Forwarded-For` não é confiável sem um proxy de borda que o reescreva.
- **Necessário antes de abrir ao público:** proteção na borda (WAF ou rate limit do provedor) por IP confiável, um limite distribuído quando houver mais de uma instância e, para reduzir o bloqueio por terceiros, um desafio progressivo (por exemplo, CAPTCHA) em vez de bloqueio rígido. MFA também diminui o valor de adivinhar senhas.
- **Testes E2E:** cada projeto do Playwright (desktop e mobile) usa sua própria conta de teste para o cenário de bloqueio (`limite-desktop@…` e `limite-mobile@…`), então o cenário roda nos dois sem esperar a janela de 15 minutos e sem afrouxar o limite.

## 5. Sessões

| Aspecto | Implementação |
|---------|---------------|
| Criação | Spring Security, apenas no login; o identificador é um UUID aleatório do Spring Session, em Base64 no cookie |
| Persistência | `spring_session` / `spring_session_attributes` (migration V5, script oficial do Spring Session JDBC 4.2.0) |
| Inatividade | **30 min** (`EIFALA_SESSION_IDLE_TIMEOUT`), aplicada pelo Spring Session (`MAX_INACTIVE_INTERVAL`) |
| Duração absoluta | **12 h** desde o login (`EIFALA_SESSION_ABSOLUTE_TIMEOUT`), aplicada pelo `SessionValidationFilter` com base no atributo `eifala.authenticatedAt` e no `Clock` da aplicação |
| Revalidação a cada requisição | usuário ainda existe e está `ACTIVE`; senão a sessão é invalidada e o evento `SESSION_INVALIDATED` é auditado |
| Conteúdo | `SPRING_SECURITY_CONTEXT` (principal `SessionUser` com **apenas o id do usuário**), `eifala.authenticatedAt` (Long) e `eifala.selectedWorkspaceId` (String). Nenhum papel, e-mail ou nome |
| Serialização | Java, com desserialização restrita por `ObjectInputFilter` a uma lista de classes permitidas, profundidade e tamanho máximos (`RestrictedSessionDeserializer`) |
| Limpeza | `spring.session.jdbc.cleanup-cron` a cada 5 minutos remove sessões expiradas e seus atributos |
| Logout | `LogoutFilter` do Spring Security: audita `LOGOUT`, invalida a sessão (linha removida do banco), expira o cookie (`Max-Age=0`) e apaga o token CSRF |
| Lembrar-me | não implementado |

Os testes de expiração são determinísticos e não esperam o tempo passar:
- **Inatividade:** o `LAST_ACCESS_TIME` é recuado 31 minutos direto no banco.
- **Duração absoluta:** um `MutableClock` substitui o `Clock` da aplicação e é avançado 11 h 59 min (sessão ainda válida) e depois mais 1 min (sessão invalidada).

## 6. Cookies

| Cookie | Atributos (produção) | Local (perfil `local`, HTTP) |
|--------|----------------------|------------------------------|
| `__Host-eifala_session` | `HttpOnly; Secure; SameSite=Lax; Path=/`; sem `Domain` (exclusivo do host); sem `Max-Age` (dura até fechar o navegador) | `eifala_session`, sem `Secure` |
| `XSRF-TOKEN` | `Secure; SameSite=Lax; Path=/`; legível por JavaScript (necessário para o *double submit*) | sem `Secure` |

- O cookie é definido pelo `CookieSerializer` explícito na configuração de segurança, para que testes (sem servidor embutido) e produção usem exatamente as mesmas regras.
- O identificador de sessão nunca aparece em URL (`tracking-modes: cookie`), corpo JSON, log, `localStorage` ou `sessionStorage` (verificado nos testes E2E).
- Somente o perfil `local` desativa `Secure`, porque desenvolvimento roda em HTTP.
- **Validação na inicialização** (`CookieSecuritySettings`): o backend não sobe se `eifala.security.cookies.secure=false` for usado fora do perfil `local`, se um nome com prefixo `__Host-` ou `__Secure-` vier sem `Secure` (o navegador recusaria o cookie e todo login falharia em silêncio) ou se o nome não for um token válido de cookie.
- **Mesmo nome nas duas pontas:** o frontend usa um único nome de cookie de sessão por ambiente (`web/src/lib/session-cookie.ts`). É `__Host-eifala_session` no build de produção (`next start`, inclusive nos testes E2E) e `eifala_session` no `next dev`, e pode ser alterado por `EIFALA_SESSION_COOKIE_NAME`. O BFF encaminha só esse cookie e o `proxy.ts` só considera esse cookie, então um `eifala_session` plantado num ambiente de produção é ignorado.

## 7. CSRF

- O `CsrfFilter` do Spring Security está ativo para todo método que altera estado, inclusive login e logout. Não há desativação global nem exceções de rota.
- Usa `CookieCsrfTokenRepository` com o tratamento SPA (`csrf().spa()`): o servidor emite o cookie `XSRF-TOKEN`, e o frontend devolve o valor no cabeçalho `X-XSRF-TOKEN`.
- **Obtenção:** `GET /api/auth/csrf` no BFF. **Renovação:** no login (`CsrfAuthenticationStrategy`) e no logout (`CsrfLogoutHandler`). O cliente tenta uma segunda vez com token novo se receber o problema `csrf`.
- Token ausente ou incorreto resulta em **403** `urn:eifala:problem:csrf`.
- O BFF também recusa origens estranhas antes de repassar (403 `origin-rejected`). `SameSite=Lax` é defesa adicional, nunca a única.
- O token CSRF é um valor legível, e o identificador de sessão é `HttpOnly`: são coisas distintas.

## 8. BFF (Next.js)

- Rotas: `GET /api/auth/csrf`, `POST /api/auth/login`, `POST /api/auth/logout`, `PUT /api/auth/workspace`. Cada uma encaminha uma operação fixa (`web/src/lib/server/bff.ts`).
- Encaminha apenas o cookie de sessão do ambiente (`__Host-eifala_session` em produção, `eifala_session` em desenvolvimento local) e o `XSRF-TOKEN`, e os cabeçalhos `Accept`, `Content-Type` e `X-XSRF-TOKEN`.
- Para operações que alteram estado, exige:
  - `Origin` igual à origem da aplicação (`EIFALA_WEB_ORIGIN`, ou a própria origem se a variável não estiver definida);
  - `Host` correspondente;
  - `Sec-Fetch-Site: same-origin`, quando presente.
- Limita o corpo a 8 KB, aceitando somente JSON. Aplica timeout de 5 s. Preserva status e corpo. Repassa todos os `Set-Cookie`. Responde sempre com `Cache-Control: no-store, private`. Não registra o conteúdo das requisições.
- **Páginas protegidas** (`/app`, `/select-workspace`) consultam o backend no servidor, com os cookies do usuário e sem cache, dentro de `<Suspense>`:
  - 401 redireciona para `/login?sessao=encerrada`;
  - workspace negado redireciona para `/select-workspace`;
  - falha de rede mostra "Serviço indisponível".
- O `proxy.ts` redireciona com 307 quem não tem cookie de sessão, antes de renderizar qualquer coisa. É conveniência, não barreira de segurança.
- Os cabeçalhos `Cache-Control: private, no-store` nas páginas autenticadas, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff` e `Referrer-Policy: same-origin` são definidos em `next.config.ts`.
- `EIFALA_API_URL` (endereço interno do backend) é lido apenas no servidor. Não existe variável `NEXT_PUBLIC_*`.

## 9. Seleção de workspace

```mermaid
sequenceDiagram
    autonumber
    participant B as Navegador
    participant N as Next.js
    participant S as Spring Boot
    B->>N: PUT /api/auth/workspace {workspaceId} + X-XSRF-TOKEN
    N->>S: PUT /api/v1/auth/workspace
    S->>S: usuário da sessão (nunca do corpo)
    S->>S: usuário ACTIVE?
    S->>S: workspace existe e ACTIVE?
    S->>S: vínculo existe e ACTIVE?
    alt autorizado
        S->>S: guarda o id na sessão (preferência)
        S-->>B: 200 {id, name, role, permissions} + WORKSPACE_SELECTED
    else negado
        S-->>B: 403 workspace-access-denied (mesma resposta para inexistente) + WORKSPACE_ACCESS_DENIED
    end
```

- `GET /api/v1/auth/workspaces` lista apenas workspaces ativos com vínculo ativo do usuário autenticado.
- O id enviado pelo cliente é só um pedido. O id guardado na sessão é **reautorizado em toda requisição** que precisa de workspace. Se o acesso foi revogado, a seleção é removida, a requisição recebe 403 e o evento é auditado.
- Uma seleção negada não altera a seleção anterior, que continua sendo reautorizada a cada uso.
- **Abas:** a sessão é compartilhada entre as abas do navegador. Por isso a seleção é só uma preferência, que decide para onde `/app` leva. As páginas trabalham com a empresa **explícita na URL** (`/app/{workspaceId}`), e o backend autoriza esse id a cada requisição (`GET /api/v1/workspaces/{workspaceId}`). Trocar de empresa em uma aba não muda o que as outras exibem nem o alvo das operações delas. Contrato completo: [security.md §4.1](security.md#41-workspace-explícito-contrato-para-todas-as-operações-empresariais).
- Sem workspace acessível, a interface mostra "Nenhuma empresa disponível", e as rotas escopadas respondem 403 `workspace-not-selected`.

## 10. Endpoints implementados

| Método e caminho | Acesso | Resposta |
|------------------|--------|----------|
| `GET /api/v1/info` | público | identificação da API |
| `GET /actuator/health` (e `/liveness`, `/readiness`) | público | status, sem detalhes |
| `GET /api/v1/auth/csrf` | público | 204 + cookie `XSRF-TOKEN` |
| `POST /api/v1/auth/login` | público + CSRF | 200 `{id, displayName, email, currentWorkspace}` · 400 · 401 · 403 (CSRF) · 429 |
| `POST /api/v1/auth/logout` | CSRF | 204 (sessão invalidada) |
| `GET /api/v1/auth/me` | sessão | 200 `{id, displayName, email, currentWorkspace}` · 401 |
| `GET /api/v1/auth/workspaces` | sessão | 200 `[{id, name, role}]` |
| `PUT /api/v1/auth/workspace` | sessão + CSRF | 200 `{id, name, role, permissions}` · 400 · 403 |
| `GET /api/v1/workspaces/{workspaceId}` | sessão + vínculo ativo com **esse** workspace + `WORKSPACE_VIEW` (independe da seleção) | 200 `{id, name, createdAt, role, permissions}` · 400 (id inválido) · 401 · 403 |
| `GET /api/v1/workspaces/current` | sessão + workspace selecionado autorizado + `WORKSPACE_VIEW` | 200 `{id, name, createdAt, role, permissions}` · 401 · 403 |
| Swagger (`/v3/api-docs`, `/swagger-ui`) | somente perfil `local` | fora dele: 401 sem sessão, 404 com sessão |

Qualquer outra rota exige autenticação (padrão restritivo). Os erros seguem Problem Details (`application/problem+json`, `type` com o prefixo `urn:eifala:problem:`) e não expõem stack traces, SQL, nomes de constraint nem caminhos internos.

## 11. Provisionamento inicial

Não existe cadastro público nem endpoint de bootstrap. A primeira conta (usuário, empresa e vínculo `OWNER`) é criada por um **comando administrativo local**, executado de propósito por quem administra o ambiente:
- roda somente com o perfil `provision`, sem servidor web, e termina ao concluir;
- a operação é transacional: tudo ou nada;
- um e-mail já existente é recusado sem alterar nada (código de saída 1). Não há sobrescrita de senha nem de permissões;
- não existem credenciais padrão;
- a senha **nunca** é passada na linha de comando. Ela é digitada duas vezes, sem eco, no console; sem console disponível, é lida de um arquivo temporário (`--eifala.provision.password-file`) que o operador apaga em seguida;
- senha e hash nunca são impressos nem registrados em log.

```powershell
# Windows (PowerShell), na pasta backend, com JAVA_HOME apontando para o JDK 21 e o banco local em execução
.\mvnw.cmd -q package -DskipTests
java -jar target\eifala-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local,provision `
  --eifala.provision.email=responsavel@empresa.com.br `
  --eifala.provision.display-name="Nome da Pessoa" `
  --eifala.provision.workspace-name="Nome da Empresa"
```

```bash
# Linux/macOS (ou Windows Terminal/PowerShell); no Git Bash (mintty) o console Java não fica disponível:
# use "winpty java ..." ou --eifala.provision.password-file=<arquivo temporário>
./mvnw -q package -DskipTests
java -jar target/eifala-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local,provision \
  --eifala.provision.email=responsavel@empresa.com.br \
  --eifala.provision.display-name="Nome da Pessoa" \
  --eifala.provision.workspace-name="Nome da Empresa"
```

Em ambientes não locais, troque `local` pelo perfil do ambiente e forneça as variáveis `EIFALA_DB_*`. Os testes criam usuários e empresas próprios, com senhas aleatórias, sem depender deste comando.

## 12. Configuração

| Variável / propriedade | Padrão | Uso |
|------------------------|--------|-----|
| `EIFALA_SESSION_IDLE_TIMEOUT` | `30m` | expiração por inatividade |
| `EIFALA_SESSION_ABSOLUTE_TIMEOUT` | `12h` | duração máxima desde o login |
| `EIFALA_SESSION_COOKIE_NAME` | `__Host-eifala_session` (`eifala_session` no perfil `local`) | nome do cookie de sessão |
| `eifala.security.cookies.secure` | `true` (`false` só no perfil `local`) | `Secure` dos cookies de sessão e CSRF |
| `eifala.security.login-rate-limit.*` | 5 falhas / 15 min / 10.000 contas | limitação de tentativas |
| `eifala.security.audit.*` | retenção 180 dias; 120 falhas de login registradas por minuto | auditoria |
| `EIFALA_API_URL` (web) | `http://localhost:8080` | endereço interno do backend (somente servidor) |
| `EIFALA_WEB_ORIGIN` (web) | origem da própria requisição | origem pública esperada nas operações que alteram estado |
| `EIFALA_SESSION_COOKIE_NAME` (web) | `__Host-eifala_session` no build de produção; `eifala_session` no `next dev` | nome do cookie de sessão que o BFF encaminha; deve coincidir com o do backend |

## 13. Fora do escopo desta etapa

Cadastro público, convites por e-mail, recuperação de senha, confirmação de e-mail, autenticação multifator, login social, "lembrar-me" e JWT/OAuth para clientes externos **não** estão implementados. Ver a lista de pendências antes do lançamento em [`security.md`](security.md#11-antes-do-lançamento-público).
