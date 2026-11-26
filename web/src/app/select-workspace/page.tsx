import { Building2 } from "lucide-react";
import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { BrandLogo } from "@/components/brand/brand";
import { StatusPage } from "@/components/layout/status-page";
import { Alert } from "@/components/ui/alert";
import { EmptyState } from "@/components/ui/empty-state";
import { getAccessibleWorkspaces, getCurrentUser } from "@/lib/server/session";
import { SignOutButton } from "./sign-out-button";
import { WorkspaceChoice } from "./workspace-choice";

export const metadata: Metadata = {
  title: "Escolher empresa",
};

export default async function SelectWorkspacePage({ searchParams }: PageProps<"/select-workspace">) {
  const accessUnavailable = (await searchParams).acesso === "indisponivel";
  const [user, workspaces] = await Promise.all([getCurrentUser(), getAccessibleWorkspaces()]);
  if (user.kind === "unauthenticated" || workspaces.kind === "unauthenticated") redirect("/login?sessao=encerrada");
  if (user.kind !== "ok" || workspaces.kind !== "ok") return <StatusPage kind="unavailable" />;

  const firstName = user.data.displayName.trim().split(/\s+/)[0];

  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-lg flex-1 flex-col px-5 py-8 sm:px-0 sm:py-12">
      <BrandLogo className="h-8 w-auto self-start" />
      <main className="mt-10 w-full sm:mt-14">
        <h1 className="font-display text-[1.75rem] leading-9 font-bold tracking-tight">Escolha a empresa</h1>
        <p className="mt-1.5 text-foreground-muted">
          {workspaces.data.length === 0
            ? `Olá, ${firstName}.`
            : `Olá, ${firstName}. Selecione com qual empresa você quer trabalhar agora.`}
        </p>

        {accessUnavailable ? (
          <Alert tone="warning" role="status" title="Essa empresa não está disponível" className="mt-6">
            Seu acesso a ela pode ter sido removido. Escolha uma das empresas abaixo ou fale com o responsável.
          </Alert>
        ) : null}

        <div className="mt-8">
          {workspaces.data.length === 0 ? (
            <EmptyState icon={Building2} title="Nenhuma empresa disponível">
              <p>
                Sua conta não tem acesso ativo a nenhuma empresa. Fale com o responsável pela sua empresa no Ei, fala!
                para liberar seu acesso.
              </p>
            </EmptyState>
          ) : (
            <WorkspaceChoice
              workspaces={workspaces.data.map(({ id, name, role }) => ({ id, name, role }))}
              currentId={user.data.currentWorkspace?.id ?? null}
            />
          )}
        </div>

        <div className="mt-10 flex flex-wrap items-center justify-between gap-3 border-t border-border pt-5 text-sm">
          <p className="min-w-0 text-foreground-muted">
            Conectado como <span className="font-medium break-all text-foreground">{user.data.email}</span>
          </p>
          <SignOutButton />
        </div>
      </main>
    </div>
  );
}
