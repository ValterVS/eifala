# 0002 — Monólito modular no backend

- **Status:** Aceito
- **Data:** 2026-11-25

## Contexto

O produto prevê vários domínios (identidade, empresas, contatos, conversas, mensagens, base de conhecimento, IA, integrações, automações, indicadores, auditoria). O volume inicial de uso é o de pequenas e médias empresas, a equipe é pequena e o custo operacional precisa ser baixo. Microsserviços trariam complexidade de rede, deploy, observabilidade e consistência de dados sem benefício proporcional neste momento.

## Decisão

Adotar um **monólito modular**: uma única aplicação Spring Boot, implantada como um único artefato, organizada internamente por **módulos de negócio**.

- Cada módulo é um pacote de primeiro nível sob `br.com.eifala` (ex.: `br.com.eifala.conversation`).
- Dentro do módulo, a organização segue responsabilidades (API/web, aplicação, domínio, persistência) apenas quando houver código que justifique cada camada.
- Módulos se comunicam por interfaces públicas explícitas do módulo ou por eventos de aplicação; não acessam repositórios ou entidades internas de outros módulos.
- `br.com.eifala.platform` concentra preocupações técnicas transversais (identificação da API, documentação OpenAPI e, futuramente, configurações comuns).
- Módulos são criados **somente quando a etapa correspondente implementar código real** — sem pacotes vazios ou interfaces sem implementação.

A verificação automática de fronteiras (por exemplo, Spring Modulith ou ArchUnit) será avaliada quando existirem pelo menos dois módulos de negócio.

## Consequências

- Deploy, observabilidade e transações simples (um processo, um banco).
- Fronteiras bem definidas permitem extrair um módulo para um serviço separado no futuro, se houver necessidade real (ex.: processamento de IA ou webhooks com carga muito diferente).
- A disciplina de fronteiras depende de convenção e revisão até que haja verificação automática.
