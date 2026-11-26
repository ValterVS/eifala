"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { sendWithCsrf } from "@/lib/client/bff-client";
import { workspaceHref } from "@/lib/navigation";

export type SwitchState = { pendingId: string | null; error: string | null };

/**
 * Switches to another workspace: the backend authorizes the request and records it as the session's
 * preference, then the workspace's own URL is opened. Its layout is keyed by the workspace id in the
 * URL and rendered again on the server, so nothing rendered for the previous company is kept (ADR 0011).
 */
export function useSwitchWorkspace() {
  const router = useRouter();
  const [state, setState] = useState<SwitchState>({ pendingId: null, error: null });

  async function switchTo(workspaceId: string) {
    setState({ pendingId: workspaceId, error: null });
    const result = await sendWithCsrf("/api/auth/workspace", "PUT", { workspaceId });
    if (result.ok) {
      router.push(workspaceHref(workspaceId));
      return;
    }
    if (result.status === 401) {
      router.replace("/login?sessao=encerrada");
      return;
    }
    setState({
      pendingId: null,
      error:
        result.status === 403
          ? "Seu acesso a essa empresa não está disponível. A lista foi atualizada."
          : "Não foi possível trocar de empresa agora. Tente novamente em instantes.",
    });
    router.refresh();
  }

  return { ...state, switchTo };
}
