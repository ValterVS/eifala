"use client";

import { ArrowLeftRight, ChevronsUpDown, LogOut } from "lucide-react";
import Link from "next/link";
import { Alert } from "@/components/ui/alert";
import { Avatar } from "@/components/ui/avatar";
import { Popover, POPOVER_ITEM, popoverItemClasses } from "@/components/ui/popover";
import { Spinner } from "@/components/ui/spinner";
import { useLogout } from "@/features/authentication/use-logout";
import { roleLabel } from "@/features/workspace/labels";
import { cn } from "@/lib/cn";
import type { ShellUser, ShellWorkspace } from "./shell-types";

type AccountMenuProps = {
  user: ShellUser;
  workspace: ShellWorkspace;
  /** Whether the user has other workspaces to switch to. */
  canSwitchWorkspace: boolean;
  collapsed: boolean;
};

/** Account menu: who is signed in, their role here, and only actions that exist (switch company, sign out). */
export function AccountMenu({ user, workspace, canSwitchWorkspace, collapsed }: AccountMenuProps) {
  const { logout, pending, error } = useLogout();

  return (
    <Popover
      label="Conta"
      placement={collapsed ? "right-end" : "top-start"}
      trigger={(props) => (
        <button
          type="button"
          {...props}
          className={cn(
            "flex w-full items-center gap-2.5 rounded-md p-1.5 text-left hover:bg-sidebar-hover aria-expanded:bg-sidebar-hover",
            collapsed && "justify-center",
          )}
        >
          <span className="sr-only">Menu da conta: </span>
          <Avatar name={user.displayName} size="md" />
          <span className={cn("min-w-0 flex-1", collapsed && "sr-only")}>
            <span className="block truncate text-sm font-medium text-foreground" title={user.displayName}>
              {user.displayName}
            </span>
            <span className="block truncate text-xs text-foreground-muted" title={user.email}>
              {user.email}
            </span>
          </span>
          {collapsed ? null : <ChevronsUpDown aria-hidden="true" className="size-4 shrink-0 text-foreground-muted" />}
        </button>
      )}
    >
      <div>
        <div className="flex items-start gap-3 px-2.5 pt-2 pb-3">
          <Avatar name={user.displayName} size="lg" />
          <div className="min-w-0">
            <p className="font-semibold break-words text-foreground">{user.displayName}</p>
            <p className="text-sm break-all text-foreground-muted">{user.email}</p>
            <p className="mt-1.5 text-xs text-foreground-muted">
              {roleLabel(workspace.role)} em <span className="font-medium break-words text-foreground">{workspace.name}</span>
            </p>
          </div>
        </div>
        <div className="border-t border-border pt-1.5">
          {canSwitchWorkspace ? (
            <Link href="/select-workspace" {...{ [POPOVER_ITEM]: "" }} className={popoverItemClasses}>
              <ArrowLeftRight aria-hidden="true" className="size-4 text-foreground-muted" />
              Trocar de empresa
            </Link>
          ) : null}
          <button
            type="button"
            {...{ [POPOVER_ITEM]: "" }}
            onClick={logout}
            disabled={pending}
            aria-busy={pending || undefined}
            className={popoverItemClasses}
          >
            {pending ? <Spinner className="text-foreground-muted" /> : <LogOut aria-hidden="true" className="size-4 text-foreground-muted" />}
            {pending ? "Saindo…" : "Sair"}
          </button>
        </div>
        {error ? (
          <Alert tone="danger" role="alert" className="m-1.5 mt-2">
            {error}
          </Alert>
        ) : null}
      </div>
    </Popover>
  );
}
