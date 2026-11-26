"use client";

import { ChevronRight } from "lucide-react";
import { Alert } from "@/components/ui/alert";
import { Avatar } from "@/components/ui/avatar";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { roleLabel } from "@/features/workspace/labels";
import { useSwitchWorkspace } from "@/features/workspace/use-switch-workspace";

type Option = { id: string; name: string; role: string };

/**
 * List of the user's workspaces. Each row is a real button; the id it sends is only a request, which the
 * backend authorizes against the current membership before the workspace page is opened.
 */
export function WorkspaceChoice({ workspaces, currentId }: { workspaces: Option[]; currentId: string | null }) {
  const { pendingId, error, switchTo } = useSwitchWorkspace();

  return (
    <div className="flex flex-col gap-4">
      <ul aria-label="Empresas disponíveis" className="flex flex-col overflow-hidden rounded-lg border border-border bg-surface">
        {workspaces.map((workspace) => {
          const pending = pendingId === workspace.id;
          const current = workspace.id === currentId;
          return (
            <li key={workspace.id} className="border-border not-first:border-t">
              <button
                type="button"
                onClick={() => switchTo(workspace.id)}
                disabled={pendingId !== null}
                aria-busy={pending || undefined}
                className="flex w-full items-center gap-3.5 px-4 py-3.5 text-left transition-colors duration-(--duration-fast) hover:bg-surface-hover focus-visible:-outline-offset-2 disabled:cursor-wait"
              >
                <Avatar name={workspace.name} kind="company" size="lg" />
                <span className="min-w-0 flex-1">
                  <span className="sr-only">Entrar em </span>
                  <span className="block font-semibold break-words text-foreground">{workspace.name}</span>
                  <span className="mt-0.5 flex flex-wrap items-center gap-2 text-sm text-foreground-muted">
                    {roleLabel(workspace.role)}
                    {current ? <Badge tone="brand">Última usada</Badge> : null}
                  </span>
                </span>
                {pending ? (
                  <Spinner className="text-foreground-muted" />
                ) : (
                  <ChevronRight aria-hidden="true" className="size-5 shrink-0 text-foreground-muted" />
                )}
              </button>
            </li>
          );
        })}
      </ul>
      <p role="status" className="sr-only">
        {pendingId ? "Abrindo empresa…" : ""}
      </p>
      {error ? (
        <Alert tone="danger" role="alert">
          {error}
        </Alert>
      ) : null}
    </div>
  );
}
