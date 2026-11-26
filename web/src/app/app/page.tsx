import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { StatusPage } from "@/components/layout/status-page";
import { workspaceHref } from "@/lib/navigation";
import { getCurrentUser } from "@/lib/server/session";

export const metadata: Metadata = {
  title: "Início",
};

/**
 * Entry of the authenticated area (kept for existing links and the login redirect): sends the user to
 * the workspace selected in the session, whose URL then names it explicitly, or to the selection page.
 */
export default async function AppEntryPage() {
  const user = await getCurrentUser();
  if (user.kind === "unauthenticated") redirect("/login?sessao=encerrada");
  if (user.kind !== "ok") return <StatusPage kind="unavailable" />;
  const selected = user.data.currentWorkspace;
  redirect(selected ? workspaceHref(selected.id) : "/select-workspace");
}
