# CLAUDE.md — Ei, fala!

Documento permanente de orientação para sessões do Claude Code neste repositório. **Leia este arquivo inteiro antes de qualquer implementação.**

## 1. Identidade oficial

| Item | Valor |
|------|-------|
| Nome comercial | **Ei, fala!** (exatamente esta grafia em interfaces, documentos e apresentações) |
| Nome técnico | `eifala` (identificadores sem espaços/pontuação) |
| Repositório / diretório | `eifala` |
| Package Java | `br.com.eifala` |
| Maven groupId / artifactId | `br.com.eifala` / `eifala-backend` |
| Frontend | `eifala-web` |
| Banco de dados | `eifala` |
| Projeto Docker Compose | `eifala` |
| Slogan preliminar | Toda boa conexão começa com uma conversa. |

Não use nomes provisórios. Não presuma que domínios de internet estejam registrados.

## 2. Visão do produto

Plataforma comercial de atendimento inteligente com IA para pequenas e médias empresas brasileiras, de qualquer segmento, com evolução para SaaS. Recursos planejados: atendimento automatizado com IA fundamentada na base de conhecimento de cada empresa; WhatsApp Cloud API oficial e outros canais; central de conversas e atendimento humano; contatos e leads; automações e qualificação; indicadores e custos de IA; múltiplas empresas com isolamento de dados; LGPD. Detalhes: `README.md` e `docs/architecture.md`.

## 3. Estado e roadmap

- Etapa atual e status: `docs/roadmap.md`. **Mantenha-o atualizado conforme o progresso real.**
- **Nunca avance para a próxima etapa sem aprovação humana explícita.**
- Ao concluir uma etapa, apresente o relatório e aguarde revisão.

## 4. Stack adotada

- **Backend:** Java 21, Spring Boot 4.2.0 (starters modulares, Jackson 3), Maven Wrapper, Spring Web MVC, Spring Data JPA, Bean Validation, Actuator, Flyway, springdoc-openapi 3.2.1, PostgreSQL driver, Spring Security 7.2 + Spring Session JDBC 4.2 (sessões no servidor, sem JWT), Bouncy Castle 1.87 (Argon2id).
- **Testes backend:** JUnit 5, AssertJ, Mockito, Spring Boot Test (`MockMvcTester`), Testcontainers 2.x (`postgres:18.7`), ArchUnit 1.5.1 (somente teste). Testes de persistência usam `@PersistenceIntegrationTest` (contexto compartilhado, sem `@Transactional`, IDs aleatórios por teste — nunca H2 nem mocks para provar integridade). Testes de segurança usam `@SecurityIntegrationTest` + `BrowserClient` (cookies e CSRF reais sobre MockMvc, `MutableClock` para tempo) — nunca apenas mocks de `SecurityContext` para provar isolamento.
- **Build:** o Maven Enforcer exige JDK 21 — o build falha com outro JDK.
- **Frontend:** Next.js 16.4.6 (App Router, Cache Components, Turbopack), React 19.3, TypeScript strict, Tailwind CSS 4, ESLint 9, npm, lucide-react (ícones), Manrope + Inter via `next/font` (autoservidas), Playwright 1.65 + `@axe-core/playwright` (E2E com Google Chrome do sistema; backend isolado via `spring-boot:test-run` + Testcontainers).
- **Infra local:** Docker Compose com `postgres:18.7`.
- **Futuro:** pgvector, provedores de LLM/embeddings (sem acoplamento a um único provedor), WhatsApp Cloud API, Gmail API (OAuth), GitHub Actions, Vercel (web), AWS (backend).

Versões e justificativas: `docs/adr/0003-technology-stack.md`. Verifique versões estáveis antes de adicionar ou atualizar dependências; não use snapshot/milestone/RC sem autorização.

**Next.js 16:** leia `web/AGENTS.md` e consulte a documentação da versão instalada em `web/node_modules/next/dist/docs/` antes de escrever código de frontend — APIs diferem de versões antigas.

## 5. Estrutura do projeto

```text
backend/   API Spring Boot — package br.com.eifala
           platform/ (Spring, transversal)
           <module>/domain/ (Java puro) · <module>/application/port/ (contratos)
           <module>/infrastructure/persistence/ (JPA, mapeadores, adaptadores — package-private)
           <module>/application/ (serviços de aplicação) · <module>/presentation/ (controllers, DTOs)
           identity/infrastructure/security/ (Spring Security — único lugar com Spring Security, junto de identity.presentation)
           resources/db/migration/ (Flyway V1–V5)
web/       Next.js — src/app (rotas; área autenticada em app/[workspaceId]; BFF em src/app/api/auth), src/components/{ui,layout,brand},
           src/features, src/lib/server (somente servidor), src/lib/client, src/proxy.ts (CSP), public/brand, e2e/ (Playwright)
docs/      architecture.md, domain.md, persistence.md, authentication.md, security.md, design-system.md,
           frontend-architecture.md, roadmap.md, adr/
compose.yaml, .env.example, CLAUDE.md, README.md
```

Não crie diretórios vazios nem módulos sem código real.

## 6. Diretrizes arquiteturais

- **Monólito modular** (ADR 0002). Módulos de negócio como pacotes `br.com.eifala.<module>`: identity, workspace, contact, conversation, messaging, knowledge, ai, integration, automation, analytics, audit. `br.com.eifala.platform` contém apenas preocupações técnicas transversais.
- Crie um módulo somente quando a etapa implementar código real nele. **Sem classes vazias, interfaces sem implementação ou abstrações prematuras.**
- Módulos não acessam repositórios/entidades internas de outros módulos; usam API pública do módulo ou eventos.
- Camadas (web, aplicação, domínio, persistência) só quando houver código que as justifique. Controllers sem regra de negócio.
- **Domínio (ver `docs/domain.md` e ADR 0005):**
  - Pacotes `br.com.eifala.<module>.domain` dependem só de `java.*` e de outros pacotes de domínio. Sem anotações Spring/JPA/Jackson. Verificado por `DomainArchitectureTest` (ArchUnit); ao criar um módulo de domínio, atualize o mapa de dependências permitidas nesse teste.
  - Dependências atuais: `conversation → contact, integration`; `messaging → conversation, contact`; todos → `shared`. Sem ciclos.
  - Construtores privados, fábricas (`create`/`start…`/`produced…`) e `restore(...)` que revalida invariantes. Sem setters públicos; sem `BaseEntity`.
  - Agregados se referenciam por ID; objetos relacionados só entram nas fábricas para validar consistência.
  - IDs UUID v4 gerados fora do domínio; `null` e UUID nulo rejeitados.
  - `Instant` (UTC) sempre recebido como parâmetro — nunca `Instant.now()` no domínio; a aplicação usará `Clock`.
  - `IllegalArgumentException` (argumento) / `IllegalStateException` (estado); mensagens em inglês sem dados pessoais; validar tudo antes de alterar (sem alteração parcial); `toString()` sem dados pessoais nem conteúdo de mensagens.
  - `workspaceId` obrigatório e imutável; use `DomainChecks.requireSameWorkspace` para consistência. Isso não substitui integridade no banco nem autorização.
- **Persistência:** schema exclusivamente via Flyway (`db/migration/V<n>__<description>.sql`); `ddl-auto=validate`; `open-in-view=false`; nunca editar migration já aplicada (V1–V5 já foram aplicadas; mudanças exigem V6+). Ver `docs/persistence.md` e ADRs 0006/0007:
  - Entidades `<X>JpaEntity` separadas do domínio, package-private; mapeadores `<X>Mapper` explícitos em Java puro; leitura sempre via `restore(...)`; sem MapStruct, Lombok, reflexão ou `BaseEntity`.
  - Portas em `application/port`; leituras de agregados de tenant **sempre** com `workspaceId`; listagens com `PageQuery` e ordenação determinística; nada de `findAll` global.
  - Repositórios Spring Data estendem a interface marcadora `Repository` (não `JpaRepository`). Criação com `EntityManager.persist` (nunca `merge`/upsert); atualização localiza por `(workspace_id, id)`.
  - Sem `@ManyToOne`/`@OneToMany` entre agregados, sem cascade, sem `orphanRemoval`; IDs escalares.
  - FKs compostas `(workspace_id, x_id)` para toda referência entre agregados de tenant; enums como `VARCHAR` + `CHECK`; instantes `TIMESTAMPTZ` truncados para microssegundos (`PersistenceInstants`).
  - `Conversation` usa concorrência otimista: leia `VersionedConversation`, atualize com `update(conversation, expectedVersion)`. Não recarregue a versão mais recente para aplicar um estado antigo.
  - Mensagens são imutáveis (sem update/delete; trigger no banco). Integridade relacional não é autorização.
- **Autenticação e autorização (ver `docs/authentication.md`, `docs/security.md`, ADRs 0008–0011):**
  - Sessões no servidor (Spring Session JDBC), cookie `HttpOnly` (`__Host-eifala_session`), CSRF em toda operação que altera estado (`X-XSRF-TOKEN`). Nunca desative CSRF nem `Secure` fora do perfil `local`. Sem JWT, sem tokens em `localStorage`/`sessionStorage`.
  - Padrão restritivo: toda rota nova exige autenticação; liberar algo publicamente exige justificativa e teste.
  - A sessão guarda apenas o id do usuário, o instante do login e o workspace selecionado; papéis e permissões são lidos do banco a cada requisição.
  - **Workspace explícito (ADR 0011):** toda operação empresarial usa `/api/v1/workspaces/{workspaceId}/...` e recebe `WorkspaceAccess` como parâmetro; o resolver autoriza o `{workspaceId}` do caminho contra o vínculo atual a cada requisição. A seleção da sessão é só preferência (compartilhada entre abas) e nunca define o alvo de uma operação; `WorkspaceScopedEndpointContractTests` falha sem `{workspaceId}`. No frontend, páginas empresariais ficam sob `/app/{workspaceId}/...`. Nunca use `workspaceId`, `userId` ou `role` do corpo, da query ou de cabeçalhos para autorizar. Controllers não chamam `WorkspaceAccessService` (ArchUnit).
  - Permissões explícitas por papel em `WorkspaceRole.permissions()`; crie uma permissão só junto com a operação que a usa e atualize a matriz em `docs/security.md`. Sem papel global.
  - Senhas: `PasswordPolicy` (12–128, NFKC) + `PasswordEncoder` (Argon2id via `DelegatingPasswordEncoder`); nunca registrar senha, hash, cookie, token CSRF ou id de sessão em log, DTO ou auditoria.
  - Falhas de login sempre genéricas (sem enumeração); auditoria de segurança em `SecurityAudit`.
  - BFF: rotas explícitas por operação em `web/src/app/api/auth/*` usando `forwardToBackend`; nunca proxy genérico; `EIFALA_API_URL` só no servidor (nada de `NEXT_PUBLIC_` para configuração interna).
  - Provisionamento só pelo comando local (perfil `provision`); sem endpoint de bootstrap, sem credenciais padrão.
- **Multi-tenant:** `workspace_id` em toda tabela de dados de cliente; escopo vem da identidade autenticada; testes de isolamento obrigatórios (HTTP com sessões reais + SQL direto). Row-Level Security não está ativo.
- **Integrações/webhooks:** idempotentes (deduplicação por ID externo), validação de assinatura, adaptadores no módulo `integration`.
- **IA:** acesso via abstração própria do módulo `ai`; registrar consumo e custo por empresa.
- Rastreabilidade de operações importantes (módulo `audit`), observabilidade e escalabilidade proporcional à necessidade real.
- **Proibido sem aprovação:** microsserviços, Kafka, Kubernetes, Redis, filas distribuídas ou outra infraestrutura complexa.
- Registre decisões arquiteturais relevantes como novos ADRs em `docs/adr/`.

## 7. Comandos de desenvolvimento

```bash
cp .env.example .env                       # uma vez; defina EIFALA_DB_PASSWORD
docker compose up -d                       # PostgreSQL em 127.0.0.1:5434
cd backend && ./mvnw spring-boot:run       # perfil local (lê ../.env); Windows: .\mvnw.cmd
cd web && npm ci && npm run dev            # http://localhost:3000
# Primeira conta (usuário + empresa + OWNER), senha digitada sem eco — ver docs/authentication.md §11:
cd backend && ./mvnw -q package -DskipTests && java -jar target/eifala-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local,provision --eifala.provision.email=... --eifala.provision.display-name="..." --eifala.provision.workspace-name="..."
```

Neste ambiente Windows o JDK padrão no PATH pode não ser o 21. Para o backend, defina `JAVA_HOME` para o JDK 21 na própria execução (ex.: Git Bash: `export JAVA_HOME="/c/Program Files/Java/jdk-21.0.10"`), sem alterar configurações do sistema.

## 8. Comandos de testes e verificação

```bash
cd backend && ./mvnw verify                # todos os testes + build; requer JDK 21 e Docker (Testcontainers)
cd backend && ./mvnw test -Dtest='*.domain.*Test,DomainArchitectureTest'   # domínio + arquitetura, sem Docker
cd backend && ./mvnw test -Dtest='*RepositoryAdapterTests,TenantIsolationTests,DatabaseSchemaTests'   # persistência (Docker)
cd backend && ./mvnw test -Dtest='AuthenticationIntegrationTests,WorkspaceIsolationTests,*ArchitectureTest'   # segurança (Docker)
cd web && npm run test:e2e                 # Playwright (requer JDK 21 em JAVA_HOME, Docker e Google Chrome)
cd web && npm run lint && npm run typecheck && npm run build
docker compose config --quiet              # valida o compose.yaml
```

Execute as verificações pertinentes antes de cada commit e antes de declarar algo concluído.

## 9. Padrões de código

- Nomes de classes, métodos, variáveis, arquivos e identificadores **em inglês**.
- Relatórios e explicações técnicas ao usuário **em português**. Textos de interface em português do Brasil.
- Código simples, legível e testável. Prefira classes package-private e records; exponha apenas o necessário.
- Configuração por variáveis de ambiente com prefixo `EIFALA_`.
- Endpoints REST sob `/api/v1/...`.
- Testes significativos: unitários para lógica, integração com Testcontainers para persistência e configuração. Nada de testes triviais sem valor.
- Frontend: Server Components por padrão; chamadas ao backend a partir do servidor; TypeScript sem `any`; validar formato das respostas externas.

## 10. Regras de segurança

- Nunca versione `.env`, senhas, tokens, chaves de API ou credenciais. `.env.example` só com valores ilustrativos.
- Antes de cada commit, verifique o diff em busca de segredos.
- Actuator expõe apenas `health`; não exponha `env`, `beans`, `configprops`, `heapdump` etc. Swagger apenas no perfil `local`.
- Endpoints não devem revelar detalhes de infraestrutura, stack traces ou configurações internas.
- Serviços locais publicados somente em `127.0.0.1`.
- Dados pessoais: minimização, sem dados pessoais em logs, atenção à LGPD ao enviar dados a provedores externos.
- Não instale ferramentas globalmente nem altere configurações do sistema operacional sem autorização.

## 11. Diretrizes de interface

Fonte de verdade: `docs/design-system.md` (marca, tokens, componentes, acessibilidade) e `docs/frontend-architecture.md` (organização, Server/Client Components, navegação, CSP). ADRs 0011–0013.

- Moderna, profissional, brasileira, acolhedora e funcional; densidade de aplicação empresarial usada por horas.
- **Tokens semânticos** em `web/src/app/globals.css` (`background`, `surface`, `foreground-muted`, `primary`, `danger`...). Nunca hexadecimais nem valores arbitrários repetidos em componentes; a paleta da marca só aparece nos tokens e em `components/brand`.
- Tipografia: Manrope (`font-display`, títulos e marca) e Inter (`font-sans`, interface). Ícones: lucide-react, sempre com texto ou nome acessível.
- Reaproveite `components/ui` (Button, IconButton, Input, PasswordInput, FormField, Alert, Avatar, Badge, EmptyState, PageHeader, Popover) e `components/layout` (AppShell, SidebarContent, WorkspaceSwitcher, AccountMenu, StatusPage). Novo componente: semântica HTML real, teclado, foco visível, estados disabled/loading/error, e documentação no design system.
- Páginas empresariais ficam sob `/app/{workspaceId}/...` e entram na navegação por `src/lib/navigation.ts`. Módulos futuros só aparecem como "Em breve", sem link.
- **CSP com nonce:** nenhum `style=""` renderizado no servidor, nenhum script ou origem externa sem revisar a política (ADR 0013). Todas as páginas são renderizadas por requisição.
- A interface usa apenas permissões devolvidas pelo backend para **exibir**; a autorização é sempre do backend. Nada de matriz de permissões no frontend.

**Regras permanentes de interface:**
1. Preservar a identidade visual e a grafia oficial **Ei, fala!**.
2. Utilizar tokens semânticos.
3. Reaproveitar componentes existentes.
4. Evitar estilos arbitrários duplicados.
5. Priorizar acessibilidade (WCAG 2.2 AA como referência; axe sem violações; teclado e foco).
6. Utilizar dados reais.
7. Não criar indicadores fictícios.
8. Não criar botões sem funcionalidade.
9. Não criar interfaces excessivamente decorativas.
10. Não introduzir aparência genérica de produtos de IA (gradientes, glassmorphism, neon, robôs, sombras pesadas, cards para tudo).
11. Preservar a autorização no backend.
12. Validar interfaces em desktop e mobile.
13. Capturar screenshots de mudanças visuais relevantes.
14. Inspecionar visualmente no navegador antes de considerar uma implementação concluída.
15. Criar commits incrementais após alterações relevantes e validadas.

## 12. Versionamento Git — regras obrigatórias

- Faça **commits locais incrementais** após cada alteração relevante, coerente e validada. Cada commit = uma unidade lógica de trabalho. Nem tudo em um único commit, nem commits triviais por linha.
- **Formato:** Conventional Commits simplificado — `prefix: short description` — em inglês, simples, objetivo e descritivo.
- **Prefixos permitidos:** `feat`, `fix`, `chore`, `refactor`, `test`, `docs`, `style`, `build`, `ci`.
- **Exemplos:** `feat: add health check endpoint`, `fix: resolve database connection issue`, `docs: update development instructions`.
- **Não utilize:** numeração de etapas/fases, mensagens longas, emojis, mensagens genéricas (`update`, `changes`, `final commit`), mensagens que não descrevam a alteração, **créditos ou trailers de coautoria de IA** (ex.: `Co-Authored-By` de assistentes).
- **Antes de cada commit:** inspecione o `git diff`; confirme que corresponde ao escopo; execute as validações pertinentes; verifique ausência de segredos; adicione apenas os arquivos relacionados; preserve alterações não relacionadas do usuário.
- Se uma validação falhar, não apresente a alteração como validada.
- Proibido sem autorização: commits vazios, alterar commits anteriores (`--amend`, rebase), `git reset --hard`, `git clean` destrutivo, reescrita de histórico, configurar remotes, **`git push`**, merge, deploy ou publicação em produção. O usuário faz os pushes manualmente.
- No Windows, scripts executáveis (ex.: `backend/mvnw`) precisam do modo `100755` no Git (`git update-index --chmod=+x`).
- Ao final de cada etapa, apresente todos os commits criados (hash e mensagem).

## 13. Instruções permanentes

1. Leia o CLAUDE.md antes de iniciar qualquer implementação.
2. Inspecione os arquivos existentes antes de modificá-los.
3. Implemente exclusivamente o escopo solicitado.
4. Evite refatorações não relacionadas.
5. Priorize código simples, legível e testável.
6. Utilize nomes de classes, métodos, variáveis e identificadores em inglês.
7. Apresente relatórios e explicações técnicas ao usuário em português.
8. Não introduza dependências sem necessidade.
9. Não invente resultados de testes.
10. Não esconda erros ou limitações.
11. Não crie funcionalidades incompletas disfarçadas de prontas.
12. Não armazene credenciais no repositório.
13. Preserve alterações realizadas pelo usuário.
14. Utilize Conventional Commits simples, em inglês e sem numeração.
15. Crie commits locais após cada alteração relevante e validada.
16. Não realize push automático.
17. Não realize deploy automático.
18. Não avance para a próxima etapa sem aprovação.
19. Documente decisões arquiteturais relevantes.
20. Mantenha o roadmap atualizado conforme o progresso real.
21. Preserve a identidade visual e a grafia oficial Ei, fala!.
22. Evite interfaces com aparência genérica de produtos gerados por IA.
