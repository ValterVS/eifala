"use client";

import { useState } from "react";
import { sendWithCsrf } from "@/lib/client/bff-client";

/**
 * Ends the session on the server (POST with the CSRF token), then leaves with a full navigation, which
 * also discards every page of the authenticated area kept in the client router.
 */
export function useLogout() {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function logout() {
    setPending(true);
    setError(null);
    const result = await sendWithCsrf("/api/auth/logout", "POST");
    // 401: the session had already ended on the server, which is the goal of logging out.
    if (result.ok || result.status === 401) {
      window.location.replace("/login");
      return;
    }
    setError("Não foi possível sair agora. Verifique a conexão e tente novamente.");
    setPending(false);
  }

  return { logout, pending, error };
}
