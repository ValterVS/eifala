# 0007 — Isolamento relacional entre workspaces e concorrência otimista da conversa

- **Status:** Aceito
- **Data:** 2026-11-25

## Contexto

O isolamento entre empresas é crítico, e a verificação em memória da Etapa 1 pode ser contornada (por exemplo, com `restore` ou SQL direto). Além disso, dois atendentes podem assumir a mesma conversa simultaneamente; a última gravação não pode sobrescrever silenciosamente a primeira. O domínio não deve conhecer versões de persistência.

## Decisão

### Isolamento relacional

- Toda tabela de tenant tem `workspace_id NOT NULL` e `UNIQUE (workspace_id, id)`.
- Referências entre agregados usam **FKs compostas** com `workspace_id` (`conversations → contacts/channels`, `messages → conversations`).
- Uma coluna gerada `messages.contact_author_id` e a FK `(workspace_id, conversation_id, contact_author_id) → conversations(workspace_id, id, contact_id)` garantem que uma mensagem de contato venha do contato da própria conversa, sem FK polimórfica sobre `author_id`.
- Triggers simples rejeitam alteração de `workspace_id` e qualquer `UPDATE` em `messages`.
- Sem `ON DELETE CASCADE`.
- Row-Level Security **não** foi adotado agora; poderá ser avaliado como defesa adicional após a autenticação.

### Concorrência otimista

- `conversations.version BIGINT` com `@Version` na entidade JPA.
- A versão fica fora do domínio: leituras retornam `VersionedConversation(conversation, version)` e `update(conversation, expectedVersion)` exige a versão lida.
- O adaptador compara a versão esperada com a armazenada (protege contra leituras desatualizadas em outra transação) e o `@Version` protege a janela até o flush.
- Apenas `Conversation` é versionada nesta etapa; os demais agregados mutáveis têm alterações administrativas de baixa concorrência.
- Sem locks pessimistas ou distribuídos.

## Consequências

- O PostgreSQL rejeita referências cruzadas entre workspaces mesmo se o código Java for contornado (provado por testes com SQL direto).
- Integridade relacional não é autorização: a Etapa 3 deve derivar o workspace da identidade autenticada.
- Chamadores precisam carregar a versão desde a leitura até a atualização; um `OptimisticLockingFailureException` deve ser tratado (recarregar e decidir) nos futuros casos de uso.
- A versão não resolve sozinha corridas entre IA e atendimento humano nem duplicidade de mensagens; isso dependerá de casos de uso transacionais e de idempotência nas integrações.
- Detalhes: [`docs/persistence.md`](../persistence.md).
