import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { Suspense } from "react";
import { getAccessibleWorkspaces, getCurrentUser, ROLE_LABELS } from "@/lib/server/session";
import { AuthShell, ServiceUnavailable } from "../_components/auth-shell";
import { LogoutButton } from "../_components/logout-button";
import { SelectWorkspaceButton } from "./select-workspace-button";

export const metadata: Metadata = {
  title: "Escolher empresa · Ei, fala!",
};

export default function SelectWorkspacePage() {
  return (
    <AuthShell>
      <h1 className="font-display text-3xl font-semibold tracking-tight sm:text-4xl">Escolha a empresa</h1>
      <Suspense fallback={<p className="mt-8 text-graphite/60">Carregando…</p>}>
        <WorkspaceChoice />
      </Suspense>
    </AuthShell>
  );
}

async function WorkspaceChoice() {
  const [user, workspaces] = await Promise.all([getCurrentUser(), getAccessibleWorkspaces()]);
  if (user.kind === "unauthenticated" || workspaces.kind === "unauthenticated") {
    redirect("/login?sessao=encerrada");
  }
  if (user.kind !== "ok" || workspaces.kind !== "ok") {
    return (
      <div className="mt-8">
        <ServiceUnavailable />
      </div>
    );
  }

  const currentId = user.data.currentWorkspace?.id;

  return (
    <div className="mt-2">
      <p className="text-graphite/75">
        Olá, {user.data.displayName}. Selecione com qual empresa deseja trabalhar agora.
      </p>

      {workspaces.data.length === 0 ? (
        <div className="mt-8 rounded-md border border-graphite/20 bg-white/60 p-4">
          <p className="font-medium">Nenhuma empresa disponível</p>
          <p className="mt-1 text-sm text-graphite/75">
            Sua conta não tem acesso ativo a nenhuma empresa. Fale com o responsável pela empresa para
            liberar seu acesso.
          </p>
        </div>
      ) : (
        <ul className="mt-8 flex flex-col divide-y divide-graphite/15 border-y border-graphite/15" aria-label="Empresas disponíveis">
          {workspaces.data.map((workspace) => (
            <li key={workspace.id} className="flex flex-wrap items-center justify-between gap-3 py-4">
              <div className="min-w-0">
                <p className="truncate font-medium">{workspace.name}</p>
                <p className="text-sm text-graphite/70">
                  {ROLE_LABELS[workspace.role] ?? workspace.role}
                  {workspace.id === currentId ? " · empresa atual" : ""}
                </p>
              </div>
              <SelectWorkspaceButton workspaceId={workspace.id} workspaceName={workspace.name} />
            </li>
          ))}
        </ul>
      )}

      <div className="mt-10">
        <LogoutButton />
      </div>
    </div>
  );
}
