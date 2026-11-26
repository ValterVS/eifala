"use client";

import { useRouter } from "next/navigation";
import { type FormEvent, useId, useState } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/ui/password-input";
import { sendWithCsrf } from "@/lib/client/bff-client";
import { workspaceHref } from "@/lib/navigation";

/** Workspace selected automatically at login (only when the user has exactly one). */
function selectedWorkspaceId(body: unknown): string | null {
  if (typeof body !== "object" || body === null) return null;
  const current = (body as { currentWorkspace?: unknown }).currentWorkspace;
  if (typeof current !== "object" || current === null) return null;
  const id = (current as { id?: unknown }).id;
  return typeof id === "string" ? id : null;
}

/** Messages never say whether the account exists. */
function failureMessage(status: number, retryAfterSeconds: number | null): string {
  if (status === 401) return "E-mail ou senha inválidos.";
  if (status === 429) {
    const minutes = retryAfterSeconds ? Math.max(1, Math.ceil(retryAfterSeconds / 60)) : null;
    return minutes
      ? `Muitas tentativas de acesso. Tente novamente em cerca de ${minutes} minuto${minutes > 1 ? "s" : ""}.`
      : "Muitas tentativas de acesso. Aguarde alguns minutos e tente novamente.";
  }
  if (status === 400) return "Preencha o e-mail e a senha.";
  if (status === 403) return "Não foi possível validar a requisição. Recarregue a página e tente novamente.";
  return "Não foi possível conectar ao serviço. Tente novamente em instantes.";
}

export function LoginForm({ sessionEnded }: { sessionEnded: boolean }) {
  const router = useRouter();
  const ids = { email: useId(), password: useId(), error: useId() };
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;
    const form = new FormData(event.currentTarget);
    const email = String(form.get("email") ?? "").trim();
    const password = String(form.get("password") ?? "");
    if (!email || !password) {
      setError("Preencha o e-mail e a senha.");
      return;
    }
    setSubmitting(true);
    setError(null);
    const result = await sendWithCsrf("/api/auth/login", "POST", { email, password });
    if (result.ok) {
      const workspaceId = selectedWorkspaceId(result.body);
      router.replace(workspaceId ? workspaceHref(workspaceId) : "/select-workspace");
      return;
    }
    setError(failureMessage(result.status, result.retryAfterSeconds));
    setSubmitting(false);
  }

  return (
    <form className="mt-8 flex flex-col gap-5" onSubmit={handleSubmit} noValidate aria-describedby={error ? ids.error : undefined}>
      {sessionEnded && !error ? (
        <Alert tone="info" role="status">
          Sua sessão terminou. Entre novamente para continuar.
        </Alert>
      ) : null}

      <FormField label="E-mail" htmlFor={ids.email}>
        <Input
          id={ids.email}
          name="email"
          type="email"
          autoComplete="username"
          inputMode="email"
          autoCapitalize="none"
          spellCheck={false}
          required
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? ids.error : undefined}
        />
      </FormField>

      <FormField label="Senha" htmlFor={ids.password}>
        <PasswordInput
          id={ids.password}
          name="password"
          autoComplete="current-password"
          required
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? ids.error : undefined}
        />
      </FormField>

      {error ? (
        <Alert id={ids.error} tone="danger" role="alert">
          {error}
        </Alert>
      ) : null}

      <Button type="submit" size="lg" loading={submitting} loadingText="Entrando…" className="w-full">
        Entrar
      </Button>
    </form>
  );
}
