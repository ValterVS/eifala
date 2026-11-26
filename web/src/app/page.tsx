import Link from "next/link";
import { Suspense } from "react";
import { BackendStatusText } from "./backend-status";

export default function Home() {
  return (
    <main className="mx-auto flex min-h-full w-full max-w-3xl flex-1 flex-col px-6 py-16 sm:px-10 sm:py-24">
      <h1 className="font-display text-6xl font-semibold tracking-tight text-forest sm:text-8xl">
        Ei, fala!
      </h1>
      <p className="mt-4 text-lg text-graphite/75 sm:text-xl">
        Plataforma de atendimento inteligente
      </p>

      <p className="mt-16 max-w-xl font-display text-3xl leading-snug sm:text-4xl">
        Toda boa conexão começa com uma{" "}
        <span className="bg-lime px-1 box-decoration-clone">conversa</span>.
      </p>

      <p className="mt-12">
        <Link
          href="/login"
          className="inline-flex h-11 items-center rounded-md bg-forest px-5 font-medium text-offwhite hover:bg-forest/90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest"
        >
          Entrar
        </Link>
      </p>

      <footer className="mt-auto border-t border-graphite/15 pt-6 text-sm">
        <dl className="flex flex-wrap gap-x-3 gap-y-1">
          <dt className="font-medium">API</dt>
          <dd role="status">
            <Suspense fallback={<span className="text-graphite/60">Verificando…</span>}>
              <BackendStatusText />
            </Suspense>
          </dd>
        </dl>
      </footer>
    </main>
  );
}
