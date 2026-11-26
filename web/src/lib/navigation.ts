import { BookOpen, House, type LucideIcon, MessagesSquare, Plug, Users } from "lucide-react";

/**
 * Navigation of the authenticated area (docs/frontend-architecture.md, "Navegação").
 *
 * - "available" items are real pages: they always have an href inside the current workspace
 *   (/app/{workspaceId}/...) and name the backend permission that must be present in the workspace's
 *   permission list (as returned by the backend) for the item to be shown. The backend still authorizes
 *   every request; hiding an item is presentation only.
 * - "planned" items are modules on the roadmap. They are never links and have no permission yet (one is
 *   created with the real operation). Only those marked `preview` appear, in a discreet "Em breve" list.
 *
 * To enable a module: create its page under src/app/app/[workspaceId]/<segment>, change its status to
 * "available", set `segment` and `requires`, and add its end-to-end test.
 */

export type NavigationItem =
  | {
      key: string;
      label: string;
      icon: LucideIcon;
      status: "available";
      /** Path inside the workspace: "" is the overview. */
      segment: string;
      requires: string;
    }
  | {
      key: string;
      label: string;
      icon: LucideIcon;
      status: "planned";
      preview: true;
    }
  | {
      key: string;
      label: string;
      status: "planned";
      preview: false;
    };

export const NAVIGATION: readonly NavigationItem[] = [
  { key: "overview", label: "Visão geral", icon: House, status: "available", segment: "", requires: "WORKSPACE_VIEW" },
  { key: "conversations", label: "Atendimentos", icon: MessagesSquare, status: "planned", preview: true },
  { key: "contacts", label: "Contatos", icon: Users, status: "planned", preview: true },
  { key: "channels", label: "Canais", icon: Plug, status: "planned", preview: true },
  { key: "knowledge", label: "Base de conhecimento", icon: BookOpen, status: "planned", preview: true },
  // Roadmap modules not previewed in the sidebar (kept here so the list stays in one place).
  { key: "ai", label: "Inteligência artificial", status: "planned", preview: false },
  { key: "team", label: "Equipe", status: "planned", preview: false },
  { key: "automations", label: "Automações", status: "planned", preview: false },
  { key: "reports", label: "Relatórios", status: "planned", preview: false },
  { key: "settings", label: "Configurações", status: "planned", preview: false },
];

export type AvailableItem = Extract<NavigationItem, { status: "available" }>;
export type PreviewItem = Extract<NavigationItem, { status: "planned"; preview: true }>;

export function workspaceHref(workspaceId: string, segment = ""): string {
  const base = `/app/${encodeURIComponent(workspaceId)}`;
  return segment ? `${base}/${segment}` : base;
}

/** Items the current workspace grants, according to the permissions the backend returned. */
export function availableItems(permissions: readonly string[]): AvailableItem[] {
  return NAVIGATION.filter(
    (item): item is AvailableItem => item.status === "available" && permissions.includes(item.requires),
  );
}

export function previewItems(): PreviewItem[] {
  return NAVIGATION.filter((item): item is PreviewItem => item.status === "planned" && item.preview);
}

/** The available item a pathname belongs to (the most specific segment wins). */
export function activeItem(pathname: string, workspaceId: string, items: readonly AvailableItem[]): AvailableItem | undefined {
  const base = workspaceHref(workspaceId);
  const rest = pathname.startsWith(base) ? pathname.slice(base.length).replace(/^\//, "") : null;
  if (rest === null) return undefined;
  const firstSegment = rest.split("/")[0] ?? "";
  return items.find((item) => item.segment === firstSegment);
}
