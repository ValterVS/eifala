import type { Metadata } from "next";
import { BrandLogo, BrandSymbol } from "@/components/brand/brand";
import { LoginForm } from "./login-form";

export const metadata: Metadata = {
  title: "Entrar",
};

export default async function LoginPage({ searchParams }: PageProps<"/login">) {
  const sessionEnded = (await searchParams).sessao === "encerrada";

  return (
    <div className="flex min-h-dvh flex-1 bg-background">
      <aside
        aria-label="Sobre o Ei, fala!"
        className="relative hidden w-[min(40%,34rem)] shrink-0 flex-col overflow-hidden bg-brand-forest px-12 py-12 text-brand-offwhite lg:flex"
      >
        <BrandLogo tone="inverse" className="h-9 w-auto self-start" />
        <div className="relative my-auto max-w-sm">
          <p className="font-display text-[2.125rem] leading-[1.15] font-bold tracking-tight">
            Toda boa conexão começa com uma conversa.
          </p>
          <p className="mt-5 text-[0.9375rem] leading-relaxed text-brand-offwhite/85">
            Atendimento organizado para a sua empresa, com a ajuda de inteligência artificial e sempre com uma pessoa no
            controle.
          </p>
        </div>
        {/* The brand symbol, large and faint: the only graphic element, purely decorative. */}
        <BrandSymbol tone="inverse" className="pointer-events-none absolute -right-16 -bottom-20 size-72 opacity-[0.07]" />
      </aside>

      <main className="flex flex-1 flex-col px-5 py-8 sm:px-8 sm:py-12">
        <BrandLogo className="h-8 w-auto self-start lg:hidden" />
        <div className="mt-12 w-full max-w-sm self-center pb-6 sm:mt-20 lg:my-auto lg:pt-0">
          <h1 className="font-display text-[1.75rem] leading-9 font-bold tracking-tight">Entrar</h1>
          <p className="mt-1.5 text-foreground-muted">Acesse a central de atendimento da sua empresa.</p>
          <LoginForm sessionEnded={sessionEnded} />
          <p className="mt-8 border-t border-border pt-5 text-sm text-foreground-muted">
            Ainda não tem acesso? Peça ao responsável pela sua empresa.
          </p>
        </div>
      </main>
    </div>
  );
}
