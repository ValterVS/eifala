# 0003 — Stack tecnológica inicial

- **Status:** Aceito
- **Data:** 2026-11-25

## Contexto

O produto precisa de uma base estável, com amplo suporte comercial, boa produtividade e ecossistema maduro para segurança, persistência e integrações. As versões foram verificadas em 2026-11-25 contra o Spring Initializr, Maven Central, npm e Docker Hub. Não são usadas versões snapshot, milestone ou release candidate.

## Decisão

| Camada | Tecnologia | Versão |
|--------|-----------|--------|
| Linguagem backend | Java (LTS) | 21 |
| Framework backend | Spring Boot | 4.2.0 |
| Build backend | Maven via Maven Wrapper | Maven 3.10.1 (wrapper 3.3.4) |
| Documentação da API | springdoc-openapi | 3.2.1 (compilado contra Boot 4.2.0) |
| Migrations | Flyway | 12.11.0 (gerenciado pelo Boot) |
| ORM | Hibernate | 7.4.15.Final (gerenciado pelo Boot) |
| Driver | PostgreSQL JDBC | 42.7.14 (gerenciado pelo Boot) |
| Testes de integração | Testcontainers | 2.0.5 (gerenciado pelo Boot) |
| Banco de dados | PostgreSQL (imagem oficial) | 18.7 |
| Frontend | Next.js (App Router) | 16.4.6 |
| UI | React | 19.3.0 |
| Estilos | Tailwind CSS | 4.3.3 |
| Linguagem frontend | TypeScript (strict) | 5.9.3 |
| Lint | ESLint + eslint-config-next | 9.39.5 / 16.4.6 |

Diretrizes associadas:

- Versões de bibliotecas Java ficam sob o BOM do Spring Boot sempre que possível; apenas o springdoc tem versão explícita.
- O backend é compilado com `--release 21`, mesmo quando executado em JDKs mais novos.
- PostgreSQL 19.0 não foi adotado por ser uma versão `.0` recém-lançada e sem suporte confirmado no Flyway gerenciado pelo Boot 4.2.0.
- O frontend consulta o backend **a partir do servidor Next.js** (Server Components). Assim não há necessidade de CORS nesta etapa e o endereço da API não é exposto ao navegador.
- Nenhum provedor de IA é vinculado à arquitetura nesta etapa; a integração futura será feita por uma abstração própria no módulo `ai` (Etapa 6).

## Consequências

- Spring Boot 4.x usa starters modulares (`spring-boot-starter-webmvc`, `spring-boot-starter-flyway` etc.) e Jackson 3; exemplos antigos da internet (Boot 2/3) podem não se aplicar diretamente.
- Next.js 16 tem Cache Components habilitado: dados por requisição exigem `<Suspense>` e `connection()`. A documentação da versão instalada está em `web/node_modules/next/dist/docs/`.
- Atualizações de versão devem ser feitas de forma deliberada, com build e testes completos, e registradas no CLAUDE.md/README.
