# Ei, fala!

**Toda boa conexão começa com uma conversa.**

O Ei, fala! é uma plataforma de atendimento inteligente com inteligência artificial, voltada inicialmente para pequenas e médias empresas brasileiras. O objetivo é centralizar, automatizar e melhorar a comunicação entre empresas e seus clientes — com respostas fundamentadas nas informações de cada empresa e transferência para atendimento humano quando necessário.

> **Estado atual:** Etapa 4 (identidade visual, design system e interface principal), em revisão. Há login com sessão no servidor, seleção de empresa, autorização por vínculo, shell autenticado (sidebar, seletor de empresa, menu de conta) e uma Visão geral com dados reais; a central de atendimento ainda não existe. A identidade visual é uma proposta sujeita à aprovação. O sistema **não** está pronto para uso público. Veja o [roadmap](docs/roadmap.md).

## Objetivos do produto

- Atendimento automatizado com IA, fundamentado na base de conhecimento de cada empresa.
- Integração oficial com a WhatsApp Cloud API e, futuramente, outros canais.
- Central de conversas com atendimento humano e transferência a partir da IA.
- Gestão de contatos e leads, qualificação e coleta de dados para agendamentos e orçamentos.
- Indicadores de atendimento e monitoramento do consumo e dos custos de IA.
- Múltiplas empresas com isolamento de dados e aderência à LGPD.
- Solução reutilizável para diversos segmentos (clínicas, imobiliárias, lojas, oficinas, restaurantes, academias, escritórios e outros), com evolução para SaaS.

## Stack

| Camada | Tecnologias |
|--------|-------------|
| Backend | Java 21, Spring Boot 4.2.0, Maven Wrapper, Spring Web MVC, Spring Data JPA, Spring Security 7.2, Spring Session JDBC 4.2, Bean Validation, Actuator, Flyway, springdoc-openapi 3.2.1, Bouncy Castle 1.87 (Argon2id) |
| Banco de dados | PostgreSQL 18.7 (Docker Compose) |
| Frontend | Next.js 16.4.6 (App Router), React 19.3, TypeScript 5.9 (strict), Tailwind CSS 4.3, ESLint 9, lucide-react 1.70 (ícones), fontes Manrope e Inter (autoservidas) |
| Testes | JUnit 5, AssertJ, Spring Boot Test, Spring Security Test, Testcontainers 2.0.5, ArchUnit 1.5.1, Playwright 1.65.1, axe-core (`@axe-core/playwright` 4.14) |
| Infraestrutura local | Docker, Docker Compose |

Detalhes e justificativas: [docs/adr/0003-technology-stack.md](docs/adr/0003-technology-stack.md).

## Estrutura do repositório

```text
eifala/
├── backend/            # API Spring Boot (eifala-backend)
│   ├── src/main/java/br/com/eifala/
│   │   ├── platform/            # identificação da API, OpenAPI, Problem Details, Clock
│   │   └── <module>/            # identity, workspace, contact, integration, conversation, messaging, shared
│   │       ├── domain/          # domínio em Java puro
│   │       ├── application/     # serviços de aplicação e contratos (port/)
│   │       ├── infrastructure/  # persistence (JPA), security (identity), provisioning (identity)
│   │       └── presentation/    # controllers REST
│   ├── src/main/resources/      # application.yaml, application-local.yaml, db/migration/
│   └── src/test/java/br/com/eifala/
├── web/                # Aplicação Next.js (eifala-web)
│   ├── public/brand/            # logotipo e símbolo (SVG)
│   ├── src/
│   │   ├── proxy.ts             # CSP com nonce, redirecionamento otimista
│   │   ├── app/                 # rotas: /, /login, /select-workspace, /app, /app/{workspaceId}; BFF em app/api/auth
│   │   ├── components/          # ui/ (base), layout/ (shell), brand/ (marca)
│   │   ├── features/            # authentication/, workspace/
│   │   └── lib/                 # server/ (somente servidor), client/ (BFF), navegação, cabeçalhos de segurança
│   └── e2e/                     # testes Playwright (autenticação, shell, acessibilidade, CSP)
├── docs/
│   ├── adr/            # decisões arquiteturais
│   ├── architecture.md
│   ├── authentication.md
│   ├── design-system.md
│   ├── domain.md
│   ├── frontend-architecture.md
│   ├── persistence.md
│   ├── security.md
│   └── roadmap.md
├── compose.yaml        # PostgreSQL local
├── .env.example        # modelo de variáveis de ambiente
├── CLAUDE.md           # regras permanentes para o Claude Code
└── README.md
```

## Pré-requisitos

| Ferramenta | Versão | Observação |
|------------|--------|------------|
| JDK | 21 | Maven não precisa ser instalado: use o Maven Wrapper (`mvnw`). O build falha com mensagem explícita (Maven Enforcer) se executado com outro JDK. |
| Node.js | 20.9 ou superior (validado com 24.19) | Inclui o npm. |
| Docker + Docker Compose | Docker Desktop recente (validado com Docker 29.8 / Compose 5.5) | Necessário para o banco local e para os testes do backend e E2E. |
| Google Chrome | recente | Usado pelos testes Playwright (`EIFALA_E2E_BROWSER_CHANNEL` permite outro, ex.: `msedge`). |
| Git | qualquer versão recente | |

## Configuração do ambiente

```bash
git clone <url-do-repositorio> eifala
cd eifala
cp .env.example .env        # Windows (PowerShell): Copy-Item .env.example .env
```

Edite o `.env` e defina uma senha local em `EIFALA_DB_PASSWORD`. O arquivo `.env` **nunca** deve ser versionado.

| Variável | Padrão | Uso |
|----------|--------|-----|
| `EIFALA_DB_NAME` | `eifala` | Nome do banco |
| `EIFALA_DB_USERNAME` | `eifala` | Usuário do banco |
| `EIFALA_DB_PASSWORD` | — (obrigatória) | Senha do banco |
| `EIFALA_DB_HOST` | `localhost` | Host do banco (backend) |
| `EIFALA_DB_PORT` | `5434` | Porta do banco no host |
| `EIFALA_DB_POOL_SIZE` | `10` | Tamanho máximo do pool de conexões |
| `EIFALA_BACKEND_PORT` | `8080` | Porta HTTP do backend |
| `EIFALA_API_URL` | `http://localhost:8080` | URL interna do backend usada pelo servidor Next.js (definir em `web/.env.local` ou no shell; nunca `NEXT_PUBLIC_`) |
| `EIFALA_WEB_ORIGIN` | origem da própria requisição | Origem pública esperada pelo BFF nas operações que alteram estado (obrigatória em produção); quando é `https://`, o frontend envia HSTS e `upgrade-insecure-requests` |
| `EIFALA_SESSION_COOKIE_NAME` (web) | `__Host-eifala_session` no build de produção; `eifala_session` no `next dev` | Nome do cookie de sessão que o BFF encaminha; deve coincidir com o do backend |
| `EIFALA_SESSION_IDLE_TIMEOUT` | `30m` | Expiração da sessão por inatividade |
| `EIFALA_SESSION_ABSOLUTE_TIMEOUT` | `12h` | Duração máxima da sessão desde o login |

A porta padrão do banco é **5434** para não conflitar com um PostgreSQL instalado nativamente (5432) ou com outros projetos locais.

## Executando localmente

### 1. PostgreSQL

```bash
docker compose up -d            # inicia o banco
docker compose ps               # deve exibir "healthy"
docker compose logs -f postgres # logs
docker compose down             # para (os dados permanecem no volume eifala_postgres-data)
docker compose down -v          # para e APAGA os dados locais
```

### 2. Backend

```bash
cd backend
./mvnw spring-boot:run          # Windows: .\mvnw.cmd spring-boot:run
```

`spring-boot:run` ativa o perfil `local`, que lê o `.env` da raiz, habilita o Swagger e usa cookies sem `Secure` (somente HTTP local). Se o JDK padrão do sistema não for o 21, defina `JAVA_HOME` apontando para o JDK 21 antes de executar.

### Primeira conta de acesso

Não há cadastro público nem credenciais padrão. Crie o primeiro usuário, a empresa e o vínculo `OWNER` com o comando administrativo local. A senha é digitada sem eco e nunca vai na linha de comando:

```bash
cd backend
./mvnw -q package -DskipTests
java -jar target/eifala-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local,provision \
  --eifala.provision.email=voce@empresa.com.br \
  --eifala.provision.display-name="Seu Nome" \
  --eifala.provision.workspace-name="Sua Empresa"
```

No Windows (PowerShell), use `.\mvnw.cmd` e `target\eifala-backend-0.0.1-SNAPSHOT.jar`. No Git Bash, prefixe com `winpty` ou use `--eifala.provision.password-file`. Detalhes: [docs/authentication.md](docs/authentication.md#11-provisionamento-inicial).

Para gerar e executar o artefato empacotado:

```bash
./mvnw clean package
java -jar target/eifala-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

Sem o perfil `local`, o backend usa somente variáveis de ambiente e mantém o Swagger desativado.

### 3. Frontend

```bash
cd web
npm ci
npm run dev                     # http://localhost:3000 (login em /login)
```

Build de produção:

```bash
npm run build
npm run start
```

## Testes e verificações

```bash
# Backend: testes de domínio, arquiteturais (ArchUnit) e de integração
# (requer JDK 21 e Docker em execução — usa Testcontainers)
cd backend
./mvnw verify

# Apenas domínio e arquitetura (sem Docker)
./mvnw test -Dtest='*.domain.*Test,*ArchitectureTest'

# Frontend
cd web
npm run lint
npm run typecheck
npm run build

# Ponta a ponta (Playwright): sobe o backend com um PostgreSQL descartável (Testcontainers),
# contas de teste com senha aleatória e dois servidores Next.js; nunca usa o banco local.
# Requer JAVA_HOME (JDK 21), Docker e Google Chrome.
npm run test:e2e                # inclui axe-core e CSP; screenshots em web/e2e-screenshots/stage-4/ (ignorado pelo Git)
```

## URLs locais

| Serviço | URL |
|---------|-----|
| Frontend | http://localhost:3000 |
| Login / seleção de empresa / área autenticada | http://localhost:3000/login · /select-workspace · /app (leva a `/app/{workspaceId}`) |
| Identificação da API | http://localhost:8080/api/v1/info |
| Health check | http://localhost:8080/actuator/health |
| Liveness / Readiness | http://localhost:8080/actuator/health/liveness · http://localhost:8080/actuator/health/readiness |
| Swagger UI (perfil `local`) | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON (perfil `local`) | http://localhost:8080/v3/api-docs |
| PostgreSQL | `localhost:5434` (apenas a partir da própria máquina) |

## Limitações atuais

- Não há central de atendimento, APIs de contatos/canais/conversas, IA ou integrações.
- Não há cadastro público, recuperação de senha, convites, confirmação de e-mail, MFA nem login social.
- A limitação de tentativas de login é local a cada instância; produção exige proteção distribuída e na borda.
- Não há pipeline de CI.
- O backend não deve ser exposto publicamente: apenas o BFF (Next.js) deve acessá-lo, via HTTPS de ponta a ponta. Ver [docs/security.md](docs/security.md#11-antes-do-lançamento-público).
- A identidade visual é uma proposta inicial, sujeita à aprovação; não há registro de marca nem tema escuro.
- A acessibilidade foi avaliada com axe-core e testes de teclado/foco; não houve teste com leitores de tela nem com pessoas usuárias.

## Documentação

- [Arquitetura](docs/architecture.md)
- [Domínio](docs/domain.md)
- [Persistência](docs/persistence.md)
- [Autenticação e sessões](docs/authentication.md)
- [Segurança, autorização e isolamento](docs/security.md)
- [Design system](docs/design-system.md)
- [Arquitetura do frontend](docs/frontend-architecture.md)
- [Decisões arquiteturais (ADRs)](docs/adr/README.md)
- [Roadmap](docs/roadmap.md)
- [Regras de desenvolvimento (CLAUDE.md)](CLAUDE.md)
