"use client";

import { ChevronRight, Menu, PanelLeftClose, PanelLeftOpen, X } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { type ReactNode, useEffect, useId, useRef, useState } from "react";
import { BrandSymbol } from "@/components/brand/brand";
import { IconButton } from "@/components/ui/button";
import { activeItem, availableItems, workspaceHref } from "@/lib/navigation";
import { cn } from "@/lib/cn";
import { SIDEBAR_COOKIE, type ShellUser, type ShellWorkspace, type ShellWorkspaceOption } from "./shell-types";
import { SidebarContent } from "./sidebar";

type AppShellProps = {
  user: ShellUser;
  workspace: ShellWorkspace;
  workspaces: ShellWorkspaceOption[];
  initiallyCollapsed: boolean;
  children: ReactNode;
};

/** Persistent frame of the authenticated area: sidebar (drawer on small screens), header and content. */
export function AppShell({ user, workspace, workspaces, initiallyCollapsed, children }: AppShellProps) {
  const [collapsed, setCollapsed] = useState(initiallyCollapsed);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const drawerRef = useRef<HTMLDialogElement>(null);
  const menuButtonRef = useRef<HTMLButtonElement>(null);
  const drawerId = useId();
  const pathname = usePathname();
  const current = activeItem(pathname, workspace.id, availableItems(workspace.permissions));

  function toggleCollapsed() {
    const next = !collapsed;
    setCollapsed(next);
    const secure = window.location.protocol === "https:" ? "; Secure" : "";
    document.cookie = `${SIDEBAR_COOKIE}=${next ? "collapsed" : "expanded"}; Path=/; Max-Age=31536000; SameSite=Lax${secure}`;
  }

  function openDrawer() {
    drawerRef.current?.showModal();
    setDrawerOpen(true);
  }

  function closeDrawer() {
    drawerRef.current?.close();
  }

  // Navigating from the drawer closes it.
  const [lastPathname, setLastPathname] = useState(pathname);
  if (pathname !== lastPathname) {
    setLastPathname(pathname);
    if (drawerOpen) setDrawerOpen(false);
  }
  useEffect(() => {
    if (!drawerOpen && drawerRef.current?.open) drawerRef.current.close();
  }, [drawerOpen]);

  return (
    <div className="flex min-h-dvh">
      <a
        href="#conteudo"
        className="sr-only z-(--z-drawer) rounded-md bg-primary px-4 py-2 font-medium text-primary-foreground focus:not-sr-only focus:fixed focus:top-3 focus:left-3"
      >
        Pular para o conteúdo
      </a>

      <aside
        aria-label="Menu lateral"
        data-collapsed={collapsed}
        className={cn(
          "sticky top-0 hidden h-dvh shrink-0 bg-sidebar transition-[width] duration-(--duration-base) ease-standard lg:block",
          collapsed ? "w-sidebar-collapsed" : "w-sidebar",
        )}
      >
        <SidebarContent
          user={user}
          workspace={workspace}
          workspaces={workspaces}
          collapsed={collapsed}
          headerControl={
            <IconButton
              label={collapsed ? "Expandir menu lateral" : "Recolher menu lateral"}
              aria-expanded={!collapsed}
              size="sm"
              onClick={toggleCollapsed}
              className="text-foreground-muted hover:text-foreground"
            >
              {collapsed ? <PanelLeftOpen aria-hidden="true" className="size-[1.125rem]" /> : <PanelLeftClose aria-hidden="true" className="size-[1.125rem]" />}
            </IconButton>
          }
        />
      </aside>

      <dialog
        ref={drawerRef}
        id={drawerId}
        aria-label="Menu de navegação"
        onClose={() => {
          setDrawerOpen(false);
          menuButtonRef.current?.focus();
        }}
        onClick={(event) => {
          if (event.target === drawerRef.current) closeDrawer();
        }}
        className="m-0 h-dvh max-h-none w-[min(20rem,calc(100vw-3rem))] max-w-none bg-sidebar p-0 text-foreground lg:hidden"
      >
        {drawerOpen ? (
          <SidebarContent
            user={user}
            workspace={workspace}
            workspaces={workspaces}
            collapsed={false}
            onNavigate={closeDrawer}
            headerControl={
              <IconButton label="Fechar menu" size="sm" onClick={closeDrawer} autoFocus>
                <X aria-hidden="true" className="size-[1.125rem]" />
              </IconButton>
            }
          />
        ) : null}
      </dialog>

      <div className="flex min-w-0 flex-1 flex-col lg:py-2 lg:pr-2">
        <div className="flex flex-1 flex-col bg-surface lg:rounded-xl lg:border lg:border-border lg:shadow-panel">
          <header className="sticky top-0 z-(--z-sticky) flex h-header shrink-0 items-center gap-2 border-b border-border bg-surface/95 px-3 sm:px-5 lg:static lg:rounded-t-xl lg:bg-transparent lg:px-8">
            <IconButton
              ref={menuButtonRef}
              label="Abrir menu de navegação"
              aria-expanded={drawerOpen}
              aria-controls={drawerId}
              aria-haspopup="dialog"
              onClick={openDrawer}
              className="lg:hidden"
            >
              <Menu aria-hidden="true" className="size-5" />
            </IconButton>
            <BrandSymbol className="size-7 shrink-0 lg:hidden" />
            <nav aria-label="Trilha de navegação" className="min-w-0 flex-1">
              <ol className="flex min-w-0 items-center gap-1.5 text-sm">
                <li className="hidden min-w-0 items-center gap-1.5 sm:flex">
                  <Link href={workspaceHref(workspace.id)} className="truncate rounded-sm text-foreground-muted hover:text-foreground" title={workspace.name}>
                    {workspace.name}
                  </Link>
                  <ChevronRight aria-hidden="true" className="size-4 shrink-0 text-foreground-muted" />
                </li>
                {/* The company name shrinks first; the current page name stays whole. */}
                <li className="shrink-0">
                  <span aria-current="page" className="block font-medium whitespace-nowrap text-foreground">
                    {current?.label ?? "Visão geral"}
                  </span>
                </li>
              </ol>
            </nav>
          </header>
          <main id="conteudo" tabIndex={-1} className="flex-1 px-4 py-6 focus:outline-none sm:px-6 sm:py-8 lg:px-10">
            <div className="mx-auto w-full max-w-6xl">{children}</div>
          </main>
        </div>
      </div>
    </div>
  );
}
