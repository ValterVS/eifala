import { MessagesSquare } from "lucide-react";
import type { Metadata } from "next";
import { redirect } from "next/navigation";
import type { ReactNode } from "react";
import { EmptyState } from "@/components/ui/empty-state";
import { PageHeader } from "@/components/ui/page-header";
import { permissionLabel, roleLabel } from "@/features/workspace/labels";
import { getAccessibleWorkspaces, getCurrentUser, getWorkspace } from "@/lib/server/session";

export const metadata: Metadata = {
  title: "Visão geral",
};

/** Dates are shown in Brasília time, the reference for the product's Brazilian customers. */
const DATE_FORMAT = new Intl.DateTimeFormat("pt-BR", { dateStyle: "long", timeZone: "America/Sao_Paulo" });

/**
 * Overview of the workspace. Shows only data the backend returned for this request: who is signed in,
 * the workspace in the URL, the role and permissions there. There are no indicators yet: none would be
 * backed by real data, so the page says so instead of showing zeros.
 */
export default async function OverviewPage({ params }: PageProps<"/app/[workspaceId]">) {
  const { workspaceId } = await params;
  // Same calls as the layout in this request: React's cache() deduplicates them.
  const [user, workspace, workspaces] = await Promise.all([
    getCurrentUser(),
    getWorkspace(workspaceId),
    getAccessibleWorkspaces(),
  ]);
  if (user.kind !== "ok" || workspace.kind !== "ok" || workspaces.kind !== "ok") redirect("/app");

  const firstName = user.data.displayName.trim().split(/\s+/)[0];
  const role = roleLabel(workspace.data.role);

  return (
    <div className="flex flex-col gap-8">
      <PageHeader
        title={`Olá, ${firstName}`}
        description={
          <>
            Você está em <span className="font-semibold text-foreground">{workspace.data.name}</span> como {role}.
          </>
        }
      />

      <div className="grid gap-8 xl:grid-cols-[minmax(0,1fr)_22rem]">
        <section aria-labelledby="overview-service" className="flex min-w-0 flex-col gap-4">
          <h2 id="overview-service" className="font-display text-lg font-bold">
            Atendimento
          </h2>
          <EmptyState icon={MessagesSquare} title="A central de atendimento ainda não está disponível" headingLevel={3}>
            <p>
              Quando os canais forem conectados, as conversas com os clientes de {workspace.data.name} vão aparecer
              aqui. Até lá, esta página não mostra indicadores, para não exibir números que ainda não existem.
            </p>
          </EmptyState>
        </section>

        <div className="flex min-w-0 flex-col gap-6 rounded-lg bg-surface-muted p-5">
          <DetailsSection id="overview-workspace" title="Empresa">
            <Detail term="Nome">
              <span className="break-words">{workspace.data.name}</span>
            </Detail>
            <Detail term="Seu papel">{role}</Detail>
            <Detail term="Permissões nesta empresa">
              <ul className="flex flex-col gap-0.5">
                {workspace.data.permissions.map((permission) => (
                  <li key={permission}>{permissionLabel(permission)}</li>
                ))}
              </ul>
            </Detail>
            <Detail term="No Ei, fala! desde">
              <time dateTime={workspace.data.createdAt}>{DATE_FORMAT.format(new Date(workspace.data.createdAt))}</time>
            </Detail>
          </DetailsSection>

          <DetailsSection id="overview-account" title="Sua conta">
            <Detail term="Nome">
              <span className="break-words">{user.data.displayName}</span>
            </Detail>
            <Detail term="E-mail">
              <span className="break-all">{user.data.email}</span>
            </Detail>
            <Detail term="Empresas com acesso">
              {workspaces.data.length === 1 ? "1 empresa" : `${workspaces.data.length} empresas`}
            </Detail>
          </DetailsSection>
        </div>
      </div>
    </div>
  );
}

function DetailsSection({ id, title, children }: { id: string; title: string; children: ReactNode }) {
  return (
    <section aria-labelledby={id} className="min-w-0 border-border not-first:border-t not-first:pt-6">
      <h2 id={id} className="font-display text-base font-bold">
        {title}
      </h2>
      <dl className="mt-3 flex flex-col gap-3 text-sm">{children}</dl>
    </section>
  );
}

function Detail({ term, children }: { term: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-foreground-muted">{term}</dt>
      <dd className="mt-0.5 font-medium text-foreground">{children}</dd>
    </div>
  );
}
