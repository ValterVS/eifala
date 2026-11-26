import { cookies } from "next/headers";
import { notFound, redirect } from "next/navigation";
import { AppShell } from "@/components/layout/app-shell";
import { SIDEBAR_COOKIE } from "@/components/layout/shell-types";
import { StatusPage } from "@/components/layout/status-page";
import { getAccessibleWorkspaces, getCurrentUser, getWorkspace, isUuid } from "@/lib/server/session";

/**
 * Authenticated frame of one workspace. The workspace comes from the URL and is authorized by the
 * backend on every request (ADR 0011); nothing is rendered before the session and the access are
 * confirmed, so there is no flash of protected content.
 */
export default async function WorkspaceLayout({ children, params }: LayoutProps<"/app/[workspaceId]">) {
  const { workspaceId } = await params;
  if (!isUuid(workspaceId)) notFound();

  const [user, workspace, workspaces] = await Promise.all([
    getCurrentUser(),
    getWorkspace(workspaceId),
    getAccessibleWorkspaces(),
  ]);
  if ([user.kind, workspace.kind, workspaces.kind].includes("unauthenticated")) redirect("/login?sessao=encerrada");
  // Revoked, foreign or nonexistent workspace: the backend answers the same 403 for all of them.
  if (workspace.kind === "forbidden") redirect("/select-workspace?acesso=indisponivel");
  if (user.kind !== "ok" || workspace.kind !== "ok" || workspaces.kind !== "ok") return <StatusPage kind="unavailable" />;

  const collapsed = (await cookies()).get(SIDEBAR_COOKIE)?.value === "collapsed";

  return (
    <AppShell
      user={{ displayName: user.data.displayName, email: user.data.email }}
      workspace={{
        id: workspace.data.id,
        name: workspace.data.name,
        role: workspace.data.role,
        permissions: workspace.data.permissions,
      }}
      workspaces={workspaces.data.map(({ id, name, role }) => ({ id, name, role }))}
      initiallyCollapsed={collapsed}
    >
      {children}
    </AppShell>
  );
}
