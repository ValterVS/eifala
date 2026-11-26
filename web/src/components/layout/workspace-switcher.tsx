"use client";

import { Check, ChevronsUpDown } from "lucide-react";
import { Alert } from "@/components/ui/alert";
import { Avatar } from "@/components/ui/avatar";
import { Popover, POPOVER_ITEM, popoverItemClasses } from "@/components/ui/popover";
import { Spinner } from "@/components/ui/spinner";
import { roleLabel } from "@/features/workspace/labels";
import { useSwitchWorkspace } from "@/features/workspace/use-switch-workspace";
import { cn } from "@/lib/cn";
import type { ShellWorkspace, ShellWorkspaceOption } from "./shell-types";

type WorkspaceSwitcherProps = {
  workspace: ShellWorkspace;
  workspaces: ShellWorkspaceOption[];
  collapsed: boolean;
};

/**
 * Shows the workspace of this page (from its URL, authorized by the backend) and, when the user has more
 * than one, lets them switch through the real endpoint. With a single workspace there is nothing to
 * choose, so no control is rendered.
 */
export function WorkspaceSwitcher({ workspace, workspaces, collapsed }: WorkspaceSwitcherProps) {
  const { pendingId, error, switchTo } = useSwitchWorkspace();
  const role = roleLabel(workspace.role);

  const summary = (
    <>
      <Avatar name={workspace.name} kind="company" size="md" />
      <span className={cn("min-w-0 flex-1 text-left", collapsed && "sr-only")}>
        <span className="block truncate text-sm font-semibold text-foreground" title={workspace.name}>
          {workspace.name}
        </span>
        <span className="block truncate text-xs text-foreground-muted">{role}</span>
      </span>
    </>
  );

  if (workspaces.length <= 1) {
    return (
      <div className={cn("flex items-center gap-2.5 rounded-md p-1.5", collapsed && "justify-center")}>
        <span className="sr-only">Empresa atual: </span>
        {summary}
      </div>
    );
  }

  return (
    <Popover
      label="Trocar de empresa"
      placement={collapsed ? "right-start" : "bottom-start"}
      trigger={(props) => (
        <button
          type="button"
          {...props}
          className={cn(
            "flex w-full items-center gap-2.5 rounded-md p-1.5 text-left hover:bg-sidebar-hover aria-expanded:bg-sidebar-hover",
            collapsed && "justify-center",
          )}
        >
          <span className="sr-only">Trocar de empresa. Empresa atual: </span>
          {summary}
          {collapsed ? null : <ChevronsUpDown aria-hidden="true" className="size-4 shrink-0 text-foreground-muted" />}
        </button>
      )}
    >
      <div>
        <p className="px-2.5 pt-1.5 pb-1 text-xs font-semibold text-foreground-muted">Suas empresas</p>
        <ul className="flex flex-col">
          {workspaces.map((option) => {
            const current = option.id === workspace.id;
            const pending = pendingId === option.id;
            const content = (
              <>
                <Avatar name={option.name} kind="company" size="sm" />
                <span className="min-w-0 flex-1">
                  <span className="block truncate font-medium" title={option.name}>
                    {option.name}
                  </span>
                  <span className="block text-xs text-foreground-muted">{roleLabel(option.role)}</span>
                </span>
                {current ? (
                  <span className="inline-flex items-center gap-1 text-xs font-medium text-primary">
                    <Check aria-hidden="true" className="size-4" />
                    Atual
                  </span>
                ) : pending ? (
                  <Spinner className="text-foreground-muted" />
                ) : null}
              </>
            );
            return (
              <li key={option.id}>
                {current ? (
                  <div aria-current="true" className={cn(popoverItemClasses, "hover:bg-transparent")}>
                    {content}
                  </div>
                ) : (
                  <button
                    type="button"
                    {...{ [POPOVER_ITEM]: "" }}
                    disabled={pendingId !== null}
                    aria-busy={pending || undefined}
                    onClick={() => switchTo(option.id)}
                    className={popoverItemClasses}
                  >
                    <span className="sr-only">Entrar em </span>
                    {content}
                  </button>
                )}
              </li>
            );
          })}
        </ul>
        <p role="status" className="sr-only">
          {pendingId ? "Trocando de empresa…" : ""}
        </p>
        {error ? (
          <Alert tone="danger" role="alert" className="m-1.5 mt-2">
            {error}
          </Alert>
        ) : null}
      </div>
    </Popover>
  );
}
