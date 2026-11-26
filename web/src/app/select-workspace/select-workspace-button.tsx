"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { sendWithCsrf } from "@/lib/client/bff-client";

/**
 * Asks the server to select a workspace. The id is only a request: the backend authorizes it against
 * the user's current membership.
 */
export function SelectWorkspaceButton({ workspaceId, workspaceName }: { workspaceId: string; workspaceName: string }) {
  const router = useRouter();
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function select() {
    setPending(true);
    setError(null);
    const result = await sendWithCsrf("/api/auth/workspace", "PUT", { workspaceId });
    if (result.ok) {
      router.push("/app");
      return;
    }
    if (result.status === 401) {
      router.replace("/login?sessao=encerrada");
      return;
    }
    setError(result.status === 403 ? "Acesso a esta empresa não está disponível." : "Não foi possível selecionar agora.");
    setPending(false);
    router.refresh();
  }

  return (
    <div className="flex flex-col items-end gap-1">
      <button
        type="button"
        onClick={select}
        disabled={pending}
        aria-busy={pending}
        aria-label={`Entrar em ${workspaceName}`}
        className="h-10 rounded-md bg-forest px-4 text-sm font-medium text-offwhite hover:bg-forest/90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest disabled:cursor-wait disabled:opacity-75"
      >
        {pending ? "Entrando…" : "Entrar"}
      </button>
      {error ? (
        <p role="alert" className="text-sm text-[#7a1f1f]">
          {error}
        </p>
      ) : null}
    </div>
  );
}
