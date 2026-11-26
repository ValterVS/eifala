# 0012 — Design system próprio com tokens semânticos e dependências mínimas de interface

- **Status:** Aceito (a identidade visual em si é uma proposta sujeita à aprovação humana)
- **Data:** 2026-11-26

## Contexto

A Etapa 4 cria a identidade visual, o shell autenticado e os componentes que a central de atendimento vai reaproveitar. Havia três caminhos: adotar uma coleção pronta (shadcn/ui sobre Radix), usar primitivas acessíveis (Radix) com estilo próprio ou escrever componentes próprios sobre HTML nativo. O produto precisa de uma identidade própria, de uma CSP estrita (sem estilos inline injetados) e do menor número possível de dependências.

## Decisão

- **Tokens em duas camadas** em `web/src/app/globals.css`: a paleta da marca e os tokens semânticos (`background`, `surface`, `foreground-muted`, `primary`, `danger`...), expostos ao Tailwind 4 via `@theme inline`. Componentes usam só os semânticos. Um tema escuro futuro redefine apenas essa camada.
- **Componentes próprios** em `web/src/components/ui`, sobre elementos nativos:
  - `<button>` e `<a>` reais;
  - `<dialog>` nativo com `showModal()` para o drawer, que dá foco inicial, Escape, fundo inerte e devolução de foco sem bibliotecas;
  - popovers no padrão WAI-ARIA *disclosure*, mais adequado que `role="menu"` para painéis com informações e ações mistas.
- **Radix UI e shadcn/ui não foram adotados.** As poucas interações desta etapa (dois popovers e um drawer) cabem em HTML nativo. O `Dialog` do Radix injeta `<style>` em tempo de execução (`react-remove-scroll`), o que exigiria repassar o nonce da CSP ou afrouxar `style-src`. A decisão será revista se a central exigir componentes complexos (combobox, menus aninhados, tooltips posicionados com colisão).
- **Dependências adicionadas:**
  - `lucide-react` 1.70.0 (ISC) para ícones; importados um a um, entram no bundle só os usados;
  - `@axe-core/playwright` 4.14.0 (MPL-2.0, somente desenvolvimento) para testes de acessibilidade;
  - foram escolhidas versões publicadas há pelo menos duas semanas, e o `npm audit` não aponta vulnerabilidades.
- **Tipografia:** Manrope (títulos e marca) e Inter (interface), ambas SIL OFL 1.1, autoservidas pelo `next/font` (baixadas no build).
- **Marca:** a marca nominativa foi convertida em contornos vetoriais (SVG) a partir da Manrope, com o mesmo desenho em `public/brand` e em `components/brand`.
- **Sem bibliotecas de estado global.**

## Consequências

- O código dos componentes é nosso, então acessibilidade e comportamento ficam cobertos por testes E2E (teclado, Escape, foco, axe).
- Novos componentes complexos podem exigir uma biblioteca de primitivas; a escolha deve considerar a compatibilidade com a CSP.
- Toda tela nova segue `docs/design-system.md` (regras permanentes na seção 12).
