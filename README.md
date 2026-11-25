# Ei, fala!

**Toda boa conexão começa com uma conversa.**

O Ei, fala! é uma plataforma de atendimento inteligente com inteligência artificial, voltada inicialmente para pequenas e médias empresas brasileiras. O objetivo é centralizar, automatizar e melhorar a comunicação entre empresas e seus clientes — com respostas fundamentadas nas informações de cada empresa e transferência para atendimento humano quando necessário.

> **Estado atual:** Etapa 2 (persistência e migrations), em revisão. O domínio de atendimento existe em Java puro e é persistido no PostgreSQL com isolamento relacional entre workspaces, mas ainda não há API de negócio, autenticação ou autorização. Veja o [roadmap](docs/roadmap.md).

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
| Backend | Java 21, Spring Boot 4.2.0, Maven Wrapper, Spring Web MVC, Spring Data JPA, Bean Validation, Actuator, Flyway, springdoc-openapi 3.2.1 |
| Banco de dados | PostgreSQL 18.7 (Docker Compose) |
| Frontend | Next.js 16.4.6 (App Router), React 19.3, TypeScript 5.9 (strict), Tailwind CSS 4.3, ESLint 9 |
| Testes | JUnit 5, AssertJ, Spring Boot Test, Testcontainers 2.0.5, ArchUnit 1.5.1 |
| Infraestrutura local | Docker, Docker Compose |

Detalhes e justificativas: [docs/adr/0003-technology-stack.md](docs/adr/0003-technology-stack.md).

## Estrutura do repositório

```text
eifala/
├── backend/            # API Spring Boot (eifala-backend)
│   ├── src/main/java/br/com/eifala/
│   │   ├── platform/            # identificação da API, OpenAPI
│   │   └── <module>/            # workspace, contact, integration, conversation, messaging, shared
│   │       ├── domain/          # domínio em Java puro
│   │       ├── application/port # contratos de repositório
│   │       └── infrastructure/persistence  # JPA, mapeadores, adaptadores
│   ├── src/main/resources/      # application.yaml, application-local.yaml, db/migration/
│   └── src/test/java/br/com/eifala/
├── web/                # Aplicação Next.js (eifala-web)
│   └── src/
│       ├── app/                 # rotas (App Router)
│       └── lib/                 # acesso ao backend
├── docs/
│   ├── adr/            # decisões arquiteturais
│   ├── architecture.md
│   ├── domain.md
│   ├── persistence.md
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
| Docker + Docker Compose | Docker Desktop recente (validado com Docker 29.8 / Compose 5.5) | Necessário para o banco local e para os testes do backend. |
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
| `EIFALA_API_URL` | `http://localhost:8080` | URL do backend usada pelo frontend (definir em `web/.env.local` ou no shell) |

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

`spring-boot:run` ativa o perfil `local`, que lê o `.env` da raiz e habilita o Swagger. Se o JDK padrão do sistema não for o 21, defina `JAVA_HOME` apontando para o JDK 21 antes de executar.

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
npm run dev                     # http://localhost:3000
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
./mvnw test -Dtest='*.domain.*Test,DomainArchitectureTest'

# Frontend
cd web
npm run lint
npm run typecheck
npm run build
```

## URLs locais

| Serviço | URL |
|---------|-----|
| Frontend | http://localhost:3000 |
| Identificação da API | http://localhost:8080/api/v1/info |
| Health check | http://localhost:8080/actuator/health |
| Liveness / Readiness | http://localhost:8080/actuator/health/liveness · http://localhost:8080/actuator/health/readiness |
| Swagger UI (perfil `local`) | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON (perfil `local`) | http://localhost:8080/v3/api-docs |
| PostgreSQL | `localhost:5434` (apenas a partir da própria máquina) |

## Limitações atuais

- O domínio é persistido (migration V1), mas não há API de negócio, autenticação, autorização, IA, integrações ou interface de atendimento.
- Integridade relacional entre workspaces não substitui autorização: o isolamento multi-tenant completo depende da Etapa 3.
- Não há testes automatizados de frontend nem pipeline de CI.
- O backend não deve ser exposto publicamente até a etapa de autenticação.
- A identidade visual é preliminar.

## Documentação

- [Arquitetura](docs/architecture.md)
- [Domínio](docs/domain.md)
- [Persistência](docs/persistence.md)
- [Decisões arquiteturais (ADRs)](docs/adr/README.md)
- [Roadmap](docs/roadmap.md)
- [Regras de desenvolvimento (CLAUDE.md)](CLAUDE.md)
