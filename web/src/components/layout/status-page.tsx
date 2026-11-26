import { CloudOff } from "lucide-react";
import Link from "next/link";
import { BrandLogo } from "@/components/brand/brand";
import { buttonClasses } from "@/components/ui/button";

/**
 * Full-page state used when a page cannot be built: the backend is unreachable or answered something
 * unexpected. It never shows data and never suggests the error is the user's fault.
 */
export function StatusPage({ kind }: { kind: "unavailable" }) {
  if (kind !== "unavailable") return null;
  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col px-5 py-10 sm:py-16">
      <BrandLogo className="h-8 w-auto self-start" />
      <div className="mt-12 flex flex-col items-start gap-4" role="alert">
        <span className="inline-flex size-11 items-center justify-center rounded-lg bg-surface-muted text-primary">
          <CloudOff aria-hidden="true" className="size-5" />
        </span>
        <h1 className="font-display text-2xl font-bold tracking-tight">Serviço indisponível</h1>
        <p className="text-foreground-muted">
          Não foi possível conectar ao Ei, fala! agora. Seus dados não foram alterados. Tente novamente em instantes.
        </p>
      </div>
      <Link href="/app" className={buttonClasses("secondary", "md", "mt-8 self-start")}>
        Tentar novamente
      </Link>
    </main>
  );
}
