import Link from "next/link";
import type { ReactNode } from "react";

/** Minimal frame of the access screens: product name and a centered content column. */
export function AuthShell({ children }: { children: ReactNode }) {
  return (
    <main className="mx-auto flex min-h-full w-full max-w-md flex-1 flex-col px-5 py-10 sm:px-6 sm:py-16">
      <Link
        href="/"
        className="self-start rounded-sm font-display text-2xl font-semibold tracking-tight text-forest focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-forest"
      >
        Ei, fala!
      </Link>
      <div className="mt-10 sm:mt-14">{children}</div>
    </main>
  );
}

export function ServiceUnavailable() {
  return (
    <div role="alert" className="rounded-md border border-graphite/20 bg-white/60 p-4 text-sm">
      <p className="font-medium">Serviço indisponível</p>
      <p className="mt-1 text-graphite/75">Não foi possível conectar ao Ei, fala! agora. Tente novamente em instantes.</p>
    </div>
  );
}
