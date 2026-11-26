"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { sendWithCsrf } from "@/lib/client/bff-client";

/** Ends the session on the server (POST with CSRF token), then leaves the protected area. */
export function LogoutButton() {
  const router = useRouter();
  const [pending, setPending] = useState(false);

  async function logout() {
    setPending(true);
    await sendWithCsrf("/api/auth/logout", "POST");
    router.replace("/login");
    router.refresh();
  }

  return (
    <button
      type="button"
      onClick={logout}
      disabled={pending}
      aria-busy={pending}
      className="h-10 rounded-md border border-graphite/30 px-4 text-sm font-medium hover:bg-graphite/5 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest disabled:cursor-wait disabled:opacity-75"
    >
      {pending ? "Saindo…" : "Sair"}
    </button>
  );
}
