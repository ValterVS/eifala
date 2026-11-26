"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { type ReactNode, useId } from "react";
import { BrandLogo, BrandSymbol } from "@/components/brand/brand";
import { activeItem, availableItems, previewItems, workspaceHref } from "@/lib/navigation";
import { cn } from "@/lib/cn";
import { AccountMenu } from "./account-menu";
import type { ShellUser, ShellWorkspace, ShellWorkspaceOption } from "./shell-types";
import { WorkspaceSwitcher } from "./workspace-switcher";

type SidebarContentProps = {
  user: ShellUser;
  workspace: ShellWorkspace;
  workspaces: ShellWorkspaceOption[];
  collapsed: boolean;
  /** Control rendered next to the brand (collapse button on desktop, close button in the drawer). */
  headerControl?: ReactNode;
  /** Called when a navigation link is activated (the drawer closes even when the page does not change). */
  onNavigate?: () => void;
};

/** Content shared by the desktop sidebar and the mobile navigation drawer. */
export function SidebarContent({ user, workspace, workspaces, collapsed, headerControl, onNavigate }: SidebarContentProps) {
  const pathname = usePathname();
  const items = availableItems(workspace.permissions);
  const active = activeItem(pathname, workspace.id, items);
  const upcoming = previewItems();
  // The desktop sidebar and the mobile drawer can both be in the document: ids must be unique.
  const upcomingLabelId = useId();

  return (
    <div className="flex h-full min-h-0 flex-col gap-4 px-2.5 py-3">
      <div className={cn("flex items-center gap-2 px-1.5", collapsed ? "flex-col" : "justify-between")}>
        <Link href={workspaceHref(workspace.id)} onClick={onNavigate} className="inline-flex rounded-md py-1" aria-label="Ei, fala!">
          {collapsed ? <BrandSymbol className="size-8" /> : <BrandLogo className="h-7 w-auto" decorative />}
        </Link>
        {headerControl}
      </div>

      <WorkspaceSwitcher workspace={workspace} workspaces={workspaces} collapsed={collapsed} />

      {/* Collapsed, the list is short and must not clip the tooltips; expanded, it scrolls if needed. */}
      <nav aria-label="Principal" className={cn("flex min-h-0 flex-1 flex-col gap-5", !collapsed && "overflow-y-auto")}>
        <ul className="flex flex-col gap-0.5">
          {items.map((item) => {
            const isActive = active?.key === item.key;
            const Icon = item.icon;
            return (
              <li key={item.key} className="group relative">
                <Link
                  href={workspaceHref(workspace.id, item.segment)}
                  onClick={onNavigate}
                  aria-current={isActive ? "page" : undefined}
                  className={cn(
                    "flex h-9 items-center gap-2.5 rounded-md px-2.5 text-sm transition-colors duration-(--duration-fast)",
                    isActive
                      ? "bg-sidebar-active font-semibold text-primary"
                      : "font-medium text-foreground hover:bg-sidebar-hover",
                    collapsed && "justify-center px-0",
                  )}
                >
                  <Icon aria-hidden="true" className="size-[1.125rem] shrink-0" />
                  <span className={cn("truncate", collapsed && "sr-only")}>{item.label}</span>
                </Link>
                {collapsed ? <Tooltip>{item.label}</Tooltip> : null}
              </li>
            );
          })}
        </ul>

        {collapsed || upcoming.length === 0 ? null : (
          <div>
            <p id={upcomingLabelId} className="px-2.5 pb-1.5 text-xs font-semibold text-foreground-muted">
              Em breve
            </p>
            <ul aria-labelledby={upcomingLabelId} className="flex flex-col gap-0.5">
              {upcoming.map((item) => {
                const Icon = item.icon;
                return (
                  <li key={item.key} className="flex h-8 items-center gap-2.5 px-2.5 text-sm text-foreground-muted">
                    <Icon aria-hidden="true" className="size-4 shrink-0" />
                    <span className="truncate">{item.label}</span>
                  </li>
                );
              })}
            </ul>
          </div>
        )}
      </nav>

      <AccountMenu user={user} workspace={workspace} canSwitchWorkspace={workspaces.length > 1} collapsed={collapsed} />
    </div>
  );
}

/** Visual label of a collapsed item (its accessible name is already in the link). */
function Tooltip({ children }: { children: ReactNode }) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        "pointer-events-none absolute top-1/2 left-full z-(--z-popover) ml-2 -translate-y-1/2 rounded-md bg-foreground px-2 py-1",
        "text-xs font-medium whitespace-nowrap text-surface opacity-0 shadow-popover",
        "transition-opacity duration-(--duration-fast) group-hover:opacity-100 group-has-focus-visible:opacity-100",
      )}
    >
      {children}
    </span>
  );
}
