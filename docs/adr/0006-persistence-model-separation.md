# 0006 — Persistência com modelos separados, portas e adaptadores

- **Status:** Aceito
- **Data:** 2026-11-25

## Contexto

O domínio (ADR 0005) é Java puro e precisa continuar assim. A Etapa 2 introduz persistência relacional com Spring Data JPA/Hibernate e o primeiro schema de negócio. É preciso decidir onde ficam as anotações JPA, como o domínio é reconstituído e o que os outros módulos enxergam.

## Decisão

1. **Entidades JPA separadas** (`<X>JpaEntity`) em `<module>.infrastructure.persistence`, package-private. As classes de domínio não recebem nenhuma anotação.
2. **Mapeadores explícitos em Java puro** (`<X>Mapper`), sem MapStruct nem reflexão. A leitura sempre passa por `restore(...)`, que revalida as invariantes do domínio.
3. **Portas de repositório** em `<module>.application.port` (interfaces específicas por agregado). Leituras de agregados de tenant exigem `workspaceId`; listagens exigem `PageQuery` limitada.
4. **Spring Data com a interface marcadora `Repository`**, não `JpaRepository`: apenas as consultas declaradas existem; `findAll`, `save` e `delete` não são herdados.
5. **Criação com `EntityManager.persist`** (nunca `merge`): IDs existentes falham em vez de sobrescrever. Atualizações carregam a entidade por `(workspace_id, id)` e copiam apenas o estado mutável.
6. **Adaptadores `@Repository @Transactional`** com `flush()` nas escritas, para expor violações de constraint na própria chamada. Sem serviços de aplicação nesta etapa.
7. **Instantes truncados para microssegundos** nos mapeadores, alinhados ao `TIMESTAMPTZ`.
8. **Kernel compartilhado** ganha `shared.application` (`PageQuery`, `AggregateNotFoundException`) e `shared.infrastructure.persistence` (`PersistenceInstants`), sem dependência de módulos de negócio.
9. As regras são verificadas por ArchUnit em `PersistenceArchitectureTest` (infraestrutura privada ao módulo, portas sem dependência de infraestrutura/JPA, entidades e repositórios Spring Data não públicos).

## Consequências

- Mais classes por agregado (entidade, mapeador, repositório Spring Data, adaptador), em troca de um domínio independente e de mapeamento explícito e testável sem Spring.
- Alterações no domínio exigem atualizar mapeador, entidade e, se necessário, migration — os testes de round-trip e o `ddl-auto=validate` detectam divergências.
- As portas lançam exceções do Spring (`DataIntegrityViolationException`, `OptimisticLockingFailureException`), documentadas nos contratos; a camada de aplicação depende de Spring, o domínio não.
- Detalhes: [`docs/persistence.md`](../persistence.md).
