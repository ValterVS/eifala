# Design system — Ei, fala!

> **Status:** proposta inicial (Etapa 4), **sujeita à aprovação humana**. A marca não foi registrada no INPI, e nada aqui afirma disponibilidade de domínios.

Este documento orienta toda interface do Ei, fala!, inclusive a futura central de atendimento. A organização do código está em [`frontend-architecture.md`](frontend-architecture.md).

## 1. Conceito

O Ei, fala! é uma ferramenta de trabalho para empresários, administradores e atendentes que passam horas por dia na tela. A interface deve transmitir **confiança, organização e proximidade**: sóbria, acolhedora e com densidade de aplicação empresarial. A inteligência artificial é uma função do produto, não uma estética. Por isso não há gradientes, brilhos, robôs nem visual "futurista".

Referências **conceituais** (princípios, nunca layout ou assets):

| Referência | Princípio aproveitado |
|------------|-----------------------|
| Linear | Navegação lateral enxuta, hierarquia tipográfica clara, painel principal destacado do fundo |
| Intercom | Estrutura operacional preparada para várias colunas (lista, conversa, contexto) |
| Attio | Dados empresariais em listas de definição limpas, sem cards para tudo |
| Chatwoot | Seletor de empresa/conta no topo da navegação e ações de conta no rodapé |

## 2. Marca

**Símbolo:** um balão de conversa cujo canto inferior esquerdo vira a "ponta" da fala, com um ponto de exclamação dentro. Ele traduz o nome: o "fala!" é o convite para começar a conversa. O desenho fica em uma grade de 32 × 32 unidades e continua legível em 16 px (favicon).

**Logotipo horizontal:** o símbolo mais a palavra **Ei, fala!** em Manrope ExtraBold, convertida em contornos vetoriais. Assim o logo é igual em qualquer lugar e não depende da fonte instalada. A altura das maiúsculas acompanha a do corpo do balão.

| Arquivo | Uso |
|---------|-----|
| `web/public/brand/eifala-logo.svg` | Logotipo horizontal em superfícies claras (verde floresta + lima) |
| `web/public/brand/eifala-logo-inverse.svg` | Logotipo em superfícies escuras ou verde floresta (balão lima, texto off-white) |
| `web/public/brand/eifala-symbol.svg` | Símbolo compacto (sidebar recolhida, cabeçalho mobile, avatar da marca) |
| `web/public/brand/eifala-symbol-inverse.svg` | Símbolo em superfícies escuras |
| `web/src/app/icon.svg` | Favicon (servido pelo Next.js) |
| `web/src/components/brand/brand.tsx` | `BrandLogo` e `BrandSymbol` para uso no código (mesma geometria, em `brand-geometry.ts`) |

**Regras de uso:**
- Escrever sempre **Ei, fala!** (com vírgula e exclamação). O identificador técnico é `eifala`.
- Altura mínima: 16 px para o símbolo e 24 px para o logotipo horizontal.
- Área de respiro de, no mínimo, metade da altura do símbolo em volta.
- Não distorcer, girar, contornar, aplicar sombra, gradiente ou trocar as cores, nem colocar o logotipo claro sobre fundo escuro (use a versão `inverse`).
- O balão nunca vira um robô, e o símbolo não imita marcas de terceiros (WhatsApp, Intercom etc.).
- O logo tem nome acessível "Ei, fala!". Quando um link ao redor já nomeia o destino, use `decorative`.

## 3. Cores

### Paleta da marca

| Nome | Valor | Uso |
|------|-------|-----|
| Verde floresta | `#205B43` | Cor primária, marca, foco |
| Off-white | `#F5F4EE` | Fundo da aplicação |
| Grafite | `#222925` | Texto principal |
| Verde lima | `#C8E6A0` | Destaques de **fundo** (nunca texto sobre branco) |
| Branco | `#FFFFFF` | Superfícies (painéis, campos) |
| Cinza claro | `#DDE3DD` | Divisores decorativos |
| Verde acinzentado | `#526758` | Texto secundário |
| Vermelho | `#B42318` | Erros |

### Tokens semânticos

Componentes usam **apenas** tokens semânticos (`bg-surface`, `text-foreground-muted`, `border-border-strong`...), definidos em `web/src/app/globals.css`. Valores hexadecimais aparecem só ali e na geometria fixa da marca.

| Token | Valor | Para quê |
|-------|-------|----------|
| `background` | off-white | fundo da página e da sidebar |
| `surface` | branco | painel principal, campos, popovers |
| `surface-muted` | `#EFEEE7` | painéis secundários, ícones de estado vazio |
| `surface-hover` | `#ECEBE3` | hover em superfícies |
| `foreground` | grafite | texto principal |
| `foreground-muted` | verde acinzentado | texto secundário, rótulos de dados |
| `border` | cinza claro | divisores (decorativos) |
| `border-strong` | `#7D8C81` | borda de controles (≥ 3:1) |
| `primary` / `primary-hover` / `primary-foreground` | floresta / `#1A4D38` / branco | ação principal |
| `accent` / `accent-foreground` | lima / grafite | destaques pontuais |
| `focus-ring` | floresta | contorno de foco |
| `success`, `warning`, `danger` (+ `-surface`) | `#1E6B45`, `#8A5A00`, `#B42318` | estados |
| `disabled` / `disabled-foreground` | `#E6E5DE` / `#6F7F73` | controles desabilitados |
| `sidebar` / `sidebar-hover` / `sidebar-active` | off-white / `#EBEAE2` / `#E2E9E0` | navegação |

**Tema escuro:** não foi implementado nesta etapa. A estrutura está preparada: basta redefinir as variáveis semânticas de `:root` sob `[data-theme="dark"]`. Os componentes não mudam.

### Contraste verificado (WCAG 2.2)

| Texto ou elemento | Fundo | Razão |
|-------------------|-------|-------|
| foreground | surface / background / surface-muted | 14,87 / 13,50 / 12,79 : 1 |
| foreground-muted | surface / background / surface-muted / sidebar-hover | 6,11 / 5,54 / 5,25 / 5,06 : 1 |
| primary | sidebar-active (item ativo) | 6,43 : 1 |
| branco | primary / primary-hover | 7,96 / 9,71 : 1 |
| grafite | lima | 10,82 : 1 |
| danger / warning / success | respectivas superfícies | 6,05 / 5,45 / 5,82 : 1 |
| off-white (e off-white 85%) | verde floresta (painel do login) | 7,22 (5,73) : 1 |
| border-strong (controles) | surface / background | 3,54 / 3,21 : 1 (≥ 3:1, componentes de interface) |
| focus-ring | background / surface | 7,22 / 7,96 : 1 |

Os contrastes da Etapa 3 continuam valendo: texto secundário e bordas de campo já estavam acima do mínimo, e agora vêm de tokens.

## 4. Tipografia

| Família | Uso | Pesos |
|---------|-----|-------|
| **Manrope** | marca, títulos (`font-display`) | 600, 700, 800 |
| **Inter** | todo texto de interface (`font-sans`) | variável |

**Por que duas famílias.** Inter é muito legível em tamanhos pequenos e densos, como tabelas, rótulos e a futura lista de conversas, e renderiza bem no Windows. Manrope dá aos títulos e à marca um desenho mais arredondado e caloroso, sem perder a sobriedade. As duas são da mesma família estética, o que mantém a unidade. Com uma família só, os títulos ficariam genéricos, e o custo extra é de poucos arquivos `woff2` com subset latino.

**Distribuição e licença.** Ambas usam a SIL Open Font License 1.1. O `next/font/google` baixa os arquivos **no build** e os serve da própria origem: o navegador nunca acessa um serviço de fontes, e a CSP usa `font-src 'self'`. O build precisa de acesso à internet.

**Escala:** 12 px (legendas), 14 px (interface densa, padrão do shell), 15 px (texto corrido), 16 px (campos no mobile, para evitar zoom no iOS), 20 px (h2 de seção) e 24/28 px (h1 de página). Títulos usam `tracking-tight` e peso 700. Cada página tem um único `h1`, e as seções seguem a ordem (h2 → h3).

## 5. Espaçamento, forma e movimento

- **Espaçamento:** escala de 4 px do Tailwind. Use 8 e 12 px dentro de componentes, 16, 20 e 24 px entre grupos e 32 px entre seções de página.
- **Raios:** `sm` 6 px (badges), `md` 8 px (botões, campos, itens), `lg` 12 px (painéis, popovers) e `xl` 16 px. Nada de cantos exagerados.
- **Altura de controles:** 40 px (`h-control`) no shell e 44 px (`h-control-lg`) em formulários e áreas de toque.
- **Layout:** sidebar de 248 px (`w-sidebar`), sidebar recolhida de 68 px (`w-sidebar-collapsed`) e cabeçalho de 56 px (`h-header`).
- **Sombras:** só `shadow-panel` (painel principal, quase imperceptível) e `shadow-popover` (camadas flutuantes).
- **Camadas:** `--z-sticky` (20, cabeçalho), `--z-popover` (40) e `--z-drawer` (50).
- **Movimento:** 120 ms (`--duration-fast`) e 180 ms (`--duration-base`), com `ease-standard`. Só para mudanças de estado (hover, largura da sidebar). Com `prefers-reduced-motion: reduce`, todas as transições e animações são anuladas (teste E2E).

## 6. Iconografia

[Lucide](https://lucide.dev) (`lucide-react`, licença ISC), com traço de 2 px e tamanhos de 16 a 20 px. Ícones acompanham texto e não o substituem: os decorativos levam `aria-hidden`, e os botões só com ícone (`IconButton`) exigem `label`. Não use emojis como ícones nem ícones de "brilho/IA" como enfeite.

## 7. Componentes

Todos ficam em `web/src/components/ui` e usam somente tokens.

| Componente | Variantes e estados | Acessibilidade |
|------------|---------------------|----------------|
| `Button` / `buttonClasses` | `primary`, `secondary`, `ghost`; `sm`, `md`, `lg`; `loading` (spinner, `aria-busy`, texto alternativo), `disabled` | elemento `<button>` real; links com cara de botão continuam `<a>` |
| `IconButton` | `ghost`, `secondary`; `sm`, `md` | `label` obrigatório (nome acessível) |
| `Input` | normal, foco (anel de 3 px), `aria-invalid` (borda vermelha), desabilitado | sempre com `<label>` visível |
| `PasswordInput` | mostrar/ocultar | botão real com `aria-pressed` e `aria-controls`, nome "Mostrar senha" |
| `FormField` | — | associa `label` e controle |
| `Alert` | `info`, `success`, `warning`, `danger` | ícone e texto (não depende só de cor); `role="alert"` para erros após ação, `status` para avisos |
| `Avatar` | `person` (redondo), `company` (quadrado); `sm`, `md`, `lg` | só iniciais de nomes reais; decorativo (o nome está escrito ao lado) |
| `Badge` | `neutral`, `brand` | apenas para atributos reais (papel, "Última usada") |
| `Spinner`, `Skeleton` | — | decorativos; o estado é anunciado em texto |
| `EmptyState` | nível de título 2 ou 3 | diz o que falta e por quê, sem números inventados |
| `PageHeader` | título, descrição, ações reais | o `h1` da página |
| `Popover` | `bottom-start`, `bottom-end`, `top-start`, `right-start`, `right-end` | padrão *disclosure*: botão com `aria-expanded`/`aria-controls`; foco no primeiro item; setas, Home e End; Escape fecha e devolve o foco; clique fora e Tab para fora fecham; sem armadilha de foco |

Componentes de layout (`web/src/components/layout`): `AppShell`, `SidebarContent`, `WorkspaceSwitcher`, `AccountMenu` e `StatusPage`.

**Não adotados nesta etapa** (sem uso real): `Select`, `DropdownMenu` com `role="menu"`, `Dialog` genérico, `Toast`, `Tooltip` genérico e `Breadcrumb` genérico. A trilha do cabeçalho e a dica da sidebar recolhida são específicas do shell. Crie esses componentes quando uma tela precisar deles, seguindo as mesmas regras.

## 8. Layout principal

```
┌──────────┬─────────────────────────────────────────────┐
│ Marca  ⇤ │ Empresa › Página                 (cabeçalho)│
│ Empresa ⇅│─────────────────────────────────────────────│
│ ▸ Visão  │                                             │
│   geral  │  h1 + descrição                             │
│ Em breve │  conteúdo (máx. 72 rem, centralizado)       │
│  …       │                                             │
│ Conta  ⇅ │                                             │
└──────────┴─────────────────────────────────────────────┘
 sidebar      painel branco (borda e raio de 12 px)
```

- A sidebar fica sobre o fundo off-white, e o conteúdo, num painel branco destacado. Essa separação clara permite, na central de atendimento, dividir o painel em colunas (lista, conversa, contexto) sem reconstruir o shell.
- **Sidebar:** marca e botão de recolher; seletor de empresa; navegação principal; lista discreta "Em breve"; menu da conta no rodapé.
- **Cabeçalho:** trilha (empresa › página). Sem busca, notificações ou ações sem comportamento real.
- **Conteúdo:** `PageHeader` e seções com `h2`. Use listas de definição e divisores antes de criar cards.

## 9. Responsividade

| Largura | Comportamento |
|---------|---------------|
| ≥ 1280 px | sidebar expandida (ou recolhida, se o usuário escolher); Visão geral em duas colunas |
| 1024–1279 px | sidebar persistente; conteúdo em uma coluna |
| < 1024 px | sidebar vira **drawer** (`<dialog>` nativo) aberto pelo botão de menu; cabeçalho com símbolo e título da página |
| < 640 px | margens de 16 px; a trilha mostra só a página; campos de 44 px com texto de 16 px |

Validado em 1920 × 1080, 1440 × 900, 1280 × 720, 1024 × 768, 768 × 1024, 390 × 844 e 360 × 800 (teste E2E "responsive layout"): sem rolagem horizontal, menus dentro da tela e nomes longos truncados com reticências (o nome completo aparece no `title` e no menu da conta) ou quebrados nas áreas de leitura.

## 10. Acessibilidade (referência: WCAG 2.2 AA)

- **Contraste:** tabela da seção 3.
- **Teclado:** tudo pode ser operado por teclado e o foco é visível em todos os elementos (`:focus-visible`, contorno verde de 2 px). O primeiro Tab da área autenticada mostra o link "Pular para o conteúdo".
- **Semântica:**
  - landmarks `aside` (Menu lateral), `nav` (Principal, Trilha de navegação) e `main`;
  - `aria-current="page"` no item ativo;
  - `aria-expanded` em menus, no seletor de empresa e no botão de recolher.
- **Drawer:** `<dialog>` nativo com `showModal()`, com foco no botão "Fechar menu", Escape e clique no fundo para fechar, foco devolvido ao botão de menu e página de fundo inerte.
- **Formulários:**
  - rótulos sempre visíveis;
  - erros em texto, com `role="alert"`, `aria-invalid` e `aria-describedby`;
  - mensagens que não revelam se a conta existe.
- **Movimento:** respeita `prefers-reduced-motion`.
- **Testes:** axe-core (`@axe-core/playwright`) com as tags WCAG 2.0/2.1/2.2 A e AA e as *best practices*, em todas as telas e estados abertos. Teclado, foco, Escape e retorno de foco são cobertos por testes de interação.
- **Limites da avaliação:**
  - ferramentas automáticas detectam só parte dos problemas;
  - não houve teste com leitores de tela (NVDA, VoiceOver) nem com pessoas usuárias;
  - **não afirmamos conformidade integral** com a WCAG.

## 11. Estados vazios e erros

- **Estados vazios** dizem o que falta e o que vai acontecer, sem zeros ou gráficos de exemplo. Exemplos: "A central de atendimento ainda não está disponível" e "Nenhuma empresa disponível".
- **Erros:** mensagem curta, em português, sem culpar o usuário e sem detalhes técnicos. Exemplos:
  - serviço indisponível: `StatusPage` com "Tentar novamente";
  - acesso revogado: aviso em `/select-workspace?acesso=indisponivel`;
  - sessão encerrada: aviso no login.
- **Ações em andamento:** o botão mostra spinner e texto ("Entrando…", "Saindo…", "Trocando de empresa…").

## 12. Regras permanentes para novas telas

1. Preserve a identidade visual e a grafia **Ei, fala!**.
2. Use tokens semânticos; nada de hexadecimal ou valores arbitrários repetidos em componentes.
3. Reaproveite os componentes existentes antes de criar outro; quando criar, documente aqui.
4. Priorize a acessibilidade: rótulos, foco visível, teclado, contraste e `axe` sem violações.
5. Mostre só dados reais. Nada de indicadores, gráficos, atividades ou depoimentos fictícios, e nada de zeros sem consulta real.
6. Não crie botões, links ou menus sem funcionalidade. Módulos futuros só aparecem como "Em breve", sem link.
7. Evite o visual genérico de produto de IA e o excesso de decoração: gradientes, glassmorphism, neon, robôs, sombras pesadas, cards para tudo, badges decorativos e animações sem propósito.
8. Autorização é sempre do backend; a interface só reflete o que ele devolveu.
9. Valide em desktop e mobile, no mínimo nas larguras da seção 9.
10. Capture screenshots das mudanças visuais relevantes e inspecione no navegador antes de considerar concluído.
11. Faça commits incrementais após cada alteração relevante e validada.
