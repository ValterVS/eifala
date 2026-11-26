# 0008 — Autenticação por sessões no servidor (Spring Security + Spring Session JDBC)

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

O Ei, fala! precisa autenticar pessoas de empresas clientes em uma aplicação web (Next.js) servida a partir de um backend Spring Boot. A proposta inicial previa tokens JWT. Os requisitos da Etapa 3 incluem logout efetivo, revogação imediata de acesso (usuário ou vínculo desativado), expiração por inatividade e duração máxima, proteção contra fixação de sessão e nenhum token de autenticação acessível ao JavaScript.

## Decisão

- **Sessões no servidor**, criadas pelo Spring Security e persistidas no PostgreSQL com **Spring Session JDBC 4.2.0** (gerenciado pelo Spring Boot 4.2.0). As tabelas `SPRING_SESSION` e `SPRING_SESSION_ATTRIBUTES` são criadas pela migration V5 (cópia do script oficial da versão adotada), com `spring.session.jdbc.initialize-schema=never`.
- O navegador recebe apenas um **cookie `HttpOnly`** com o identificador opaco da sessão (`__Host-eifala_session` em produção). **Não há JWT** nesta etapa, nem tokens em `localStorage`/`sessionStorage`.
- Login por e-mail e senha em `POST /api/v1/auth/login`, usando o `AuthenticationManager`/`DaoAuthenticationProvider` do Spring Security, `SecurityContextRepository` de sessão e a estratégia CSRF do próprio framework. Qualquer sessão anterior é invalidada e uma nova é criada no login.
- Logout em `POST /api/v1/auth/logout` pelo `LogoutFilter` do Spring Security (invalida a sessão no banco, expira o cookie, limpa o token CSRF).
- A sessão guarda apenas o id do usuário, o instante do login e o workspace selecionado. Papéis e permissões **não** ficam na sessão: são lidos do banco a cada requisição.
- Expiração por inatividade: 30 min (Spring Session). Duração absoluta: 12 h desde o login (filtro próprio, `SessionValidationFilter`, com `Clock` injetável). Ambas configuráveis.
- Senhas com **Argon2id** (Bouncy Castle 1.87) atrás de um `DelegatingPasswordEncoder` (ver [`docs/authentication.md`](../authentication.md)).
- CSRF ativo para toda operação que altera estado, inclusive login e logout ([ADR 0010](0010-bff-and-cookie-security.md)).

## Consequências

**Vantagens**
- Revogação imediata: logout, desativação de usuário, de vínculo ou de empresa valem na próxima requisição, sem esperar expiração de token.
- O identificador da sessão não é legível por JavaScript (mitiga roubo por XSS) e não carrega dados.
- Usa os mecanismos padrão do Spring Security; nenhum protocolo de autenticação próprio.
- Sessões sobrevivem a reinícios e funcionam com várias instâncias do backend, porque estão no PostgreSQL.

**Desvantagens**
- Uma consulta à sessão (e ao usuário) por requisição autenticada; aceitável no volume do MVP.
- Atributos da sessão são serializados em Java; a desserialização foi restrita a uma lista de classes permitidas, e uma atualização do Spring Security pode invalidar sessões existentes (os usuários entram de novo).
- Exige proteção CSRF e cuidado com cookies, tratados no BFF e no backend.
- A limitação de tentativas de login desta etapa é local à instância (ver [`docs/security.md`](../security.md)).

**Futuro**
- Para integrações de terceiros e aplicativos nativos, poderá ser adotado OAuth 2.0 (por exemplo, Spring Authorization Server) com tokens de acesso de curta duração. JWT poderá ser usado nesse contexto, sem substituir a sessão da aplicação web. Cada caso exigirá um novo ADR.
