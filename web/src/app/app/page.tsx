import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { Suspense } from "react";
import { getCurrentUser, getCurrentWorkspace, PERMISSION_LABELS, ROLE_LABELS } from "@/lib/server/session";
import { ServiceUnavailable } from "../_components/auth-shell";
import { LogoutButton } from "../_components/logout-button";

export const metadata: Metadata = {
  title: "Início · Ei, fala!",
};

/**
 * Minimal authenticated area. Everything shown comes from the backend at request time, with the
 * session and workspace re-authorized on each render; the main interface arrives in a later stage.
 */
export default function AppHomePage() {
  return (
    <main className="mx-auto flex min-h-full w-full max-w-3xl flex-1 flex-col px-5 py-8 sm:px-10 sm:py-12">
      <Suspense fallback={<p className="text-graphite/70">Carregando…</p>}>
        <AuthenticatedHome />
      </Suspense>
      <footer className="mt-auto pt-12 text-sm text-graphite/70">
        <span className="font-display font-semibold text-forest">Ei, fala!</span>
      </footer>
    </main>
  );
}

async function AuthenticatedHome() {
  const user = await getCurrentUser();
  if (user.kind === "unauthenticated") redirect("/login?sessao=encerrada");
  if (user.kind !== "ok") return <ServiceUnavailable />;
  if (!user.data.currentWorkspace) redirect("/select-workspace");

  const workspace = await getCurrentWorkspace();
  if (workspace.kind === "unauthenticated") redirect("/login?sessao=encerrada");
  if (workspace.kind === "forbidden") redirect("/select-workspace");
  if (workspace.kind !== "ok") return <ServiceUnavailable />;

  return (
    <>
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-graphite/15 pb-6">
        <div className="min-w-0">
          <p className="text-sm text-graphite/70">Empresa atual</p>
          <p className="truncate font-display text-2xl font-semibold tracking-tight text-forest">{workspace.data.name}</p>
        </div>
        <nav aria-label="Conta" className="flex flex-wrap items-center gap-3">
          <Link
            href="/select-workspace"
            className="inline-flex h-10 items-center rounded-md border border-graphite/55 px-4 text-sm font-medium hover:bg-graphite/5 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest"
          >
            Trocar de empresa
          </Link>
          <LogoutButton />
        </nav>
      </header>

      <section className="mt-10" aria-labelledby="welcome">
        <h1 id="welcome" className="font-display text-3xl font-semibold tracking-tight sm:text-4xl">
          Olá, {user.data.displayName}
        </h1>
        <dl className="mt-8 grid gap-x-8 gap-y-5 sm:grid-cols-2">
          <div>
            <dt className="text-sm text-graphite/70">Seu papel nesta empresa</dt>
            <dd className="mt-1 font-medium">{ROLE_LABELS[workspace.data.role] ?? workspace.data.role}</dd>
          </div>
          <div>
            <dt className="text-sm text-graphite/70">Conta</dt>
            <dd className="mt-1 break-all font-medium">{user.data.email}</dd>
          </div>
          <div className="sm:col-span-2">
            <dt className="text-sm text-graphite/70">Permissões disponíveis</dt>
            <dd className="mt-1">
              <ul className="list-inside list-disc">
                {workspace.data.permissions.map((permission) => (
                  <li key={permission}>{PERMISSION_LABELS[permission] ?? permission}</li>
                ))}
              </ul>
            </dd>
          </div>
        </dl>
        <p className="mt-10 max-w-xl text-graphite/75">
          A central de atendimento ainda está em construção. Por enquanto, esta área confirma seu acesso e a
          empresa em que você está trabalhando.
        </p>
      </section>
    </>
  );
}
