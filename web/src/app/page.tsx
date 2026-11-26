import Link from "next/link";
import { Suspense } from "react";
import { BrandLogo } from "@/components/brand/brand";
import { buttonClasses } from "@/components/ui/button";
import { BackendStatusText } from "./backend-status";

/** Entry page: the product name, its promise and the way in. Not a marketing landing page. */
export default function Home() {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-3xl flex-1 flex-col px-5 py-10 sm:px-10 sm:py-16">
      <BrandLogo className="h-9 w-auto self-start" />

      <div className="my-auto py-16">
        <h1 className="max-w-xl font-display text-4xl leading-[1.1] font-bold tracking-tight sm:text-5xl">
          Toda boa conexão começa com uma{" "}
          <span className="bg-accent px-1.5 box-decoration-clone">conversa</span>.
        </h1>
        <p className="mt-5 max-w-lg text-lg text-foreground-muted">
          Plataforma de atendimento inteligente para pequenas e médias empresas.
        </p>
        <Link href="/login" className={buttonClasses("primary", "lg", "mt-10")}>
          Entrar
        </Link>
      </div>

      <footer className="border-t border-border pt-5 text-sm">
        <dl className="flex flex-wrap gap-x-3 gap-y-1">
          <dt className="font-medium">API</dt>
          <dd role="status">
            <Suspense fallback={<span className="text-foreground-muted">Verificando…</span>}>
              <BackendStatusText />
            </Suspense>
          </dd>
        </dl>
      </footer>
    </main>
  );
}
