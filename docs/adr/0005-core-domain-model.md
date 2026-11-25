# 0005 — Modelo de domínio central em Java puro

- **Status:** Aceito
- **Data:** 2026-11-25

## Contexto

A Etapa 1 introduz os conceitos centrais do atendimento (workspace, contato, canal, conversa e mensagem) antes de existir persistência, API ou autenticação. O domínio precisa ser testável isoladamente, sobreviver a trocas de framework e já refletir o requisito multi-tenant.

## Decisão

1. **Java puro.** Classes em `br.com.eifala.<module>.domain` dependem apenas de `java.*` e de outros pacotes de domínio. Verificado por ArchUnit 1.5.1 (dependência de teste) em `DomainArchitectureTest`, que também proíbe ciclos entre módulos e define as dependências permitidas entre eles.
2. **Agregados separados, referenciados por ID.** Cada entidade é raiz do próprio agregado. Objetos relacionados são recebidos apenas nas fábricas, para validar consistência; o estado guarda somente identificadores.
3. **Kernel compartilhado mínimo** (`shared.domain.DomainChecks`) com validações comuns, evitando duplicação sem criar uma `BaseEntity`.
4. **Fábricas e reconstituição.** Construtores privados; `create`/`start…`/`produced…` para criação e `restore(...)` para reconstituir estado armazenado, revalidando invariantes.
5. **Identificadores UUID v4** gerados pela aplicação; `null` e UUID nulo rejeitados. UUID v7 pode ser reavaliado com necessidade comprovada.
6. **Tempo explícito.** `Instant` em UTC recebido como parâmetro; o domínio não lê o relógio. Mensagens têm `occurredAt` e `recordedAt`, aceitam chegada fora de ordem e toleram até 5 minutos de diferença de relógio.
7. **Erros padronizados.** `IllegalArgumentException` para argumentos inválidos, `IllegalStateException` para estado incompatível; mensagens sem dados pessoais; nenhuma alteração parcial em operações rejeitadas.
8. **Isolamento entre workspaces em memória**: `workspaceId` obrigatório e imutável e verificação de mesmo workspace na criação de conversas e mensagens. Reconhecido como insuficiente sozinho — complementado por integridade no banco (Etapa 2) e autorização (Etapa 3).
9. **Spring Modulith não adotado** nesta etapa; ArchUnit cobre as regras necessárias com menor acoplamento.

Detalhes das regras: [`docs/domain.md`](../domain.md).

## Consequências

- Regras de negócio testadas em milissegundos, sem Spring nem banco.
- A persistência (Etapa 2) precisará mapear o domínio sem anotações JPA nas classes de domínio (por exemplo, entidades de persistência separadas ou mapeamento externo) — decisão a ser registrada na Etapa 2.
- `restore` é um ponto de entrada poderoso: deve ser usado apenas com dados vindos de armazenamento confiável.
- Novos módulos de domínio exigem atualizar o mapa de dependências permitidas em `DomainArchitectureTest`.
