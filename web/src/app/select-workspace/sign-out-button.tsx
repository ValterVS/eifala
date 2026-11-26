"use client";

import { LogOut } from "lucide-react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { useLogout } from "@/features/authentication/use-logout";

export function SignOutButton() {
  const { logout, pending, error } = useLogout();
  return (
    <div className="flex flex-col items-end gap-2">
      <Button
        variant="secondary"
        size="sm"
        onClick={logout}
        loading={pending}
        loadingText="Saindo…"
        icon={<LogOut aria-hidden="true" className="size-4" />}
      >
        Sair
      </Button>
      {error ? (
        <Alert tone="danger" role="alert">
          {error}
        </Alert>
      ) : null}
    </div>
  );
}
