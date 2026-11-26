"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { type FormEvent, useId, useState } from "react";
import { sendWithCsrf } from "@/lib/client/bff-client";

type LoginResponse = { currentWorkspace: unknown };

function hasCurrentWorkspace(body: unknown): boolean {
  return typeof body === "object" && body !== null && (body as LoginResponse).currentWorkspace != null;
}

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

export function LoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const ids = { email: useId(), password: useId(), error: useId() };
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const sessionEnded = searchParams.get("sessao") === "encerrada";

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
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
      router.replace(hasCurrentWorkspace(result.body) ? "/app" : "/select-workspace");
      return;
    }
    setError(failureMessage(result.status, result.retryAfterSeconds));
    setSubmitting(false);
  }

  return (
    <form className="mt-8 flex flex-col gap-5" onSubmit={handleSubmit} noValidate aria-describedby={error ? ids.error : undefined}>
      {sessionEnded && !error ? (
        <p role="status" className="rounded-md border border-graphite/20 bg-white/60 px-3 py-2 text-sm">
          Sua sessão terminou. Entre novamente para continuar.
        </p>
      ) : null}

      <div className="flex flex-col gap-1.5">
        <label htmlFor={ids.email} className="text-sm font-medium">
          E-mail
        </label>
        <input
          id={ids.email}
          name="email"
          type="email"
          autoComplete="username"
          inputMode="email"
          required
          aria-invalid={error ? true : undefined}
          className="h-11 rounded-md border border-graphite/30 bg-white px-3 text-base outline-none focus-visible:border-forest focus-visible:ring-2 focus-visible:ring-forest/40"
        />
      </div>

      <div className="flex flex-col gap-1.5">
        <label htmlFor={ids.password} className="text-sm font-medium">
          Senha
        </label>
        <div className="flex items-stretch gap-2">
          <input
            id={ids.password}
            name="password"
            type={showPassword ? "text" : "password"}
            autoComplete="current-password"
            required
            aria-invalid={error ? true : undefined}
            className="h-11 min-w-0 flex-1 rounded-md border border-graphite/30 bg-white px-3 text-base outline-none focus-visible:border-forest focus-visible:ring-2 focus-visible:ring-forest/40"
          />
          <button
            type="button"
            onClick={() => setShowPassword((visible) => !visible)}
            aria-pressed={showPassword}
            aria-controls={ids.password}
            className="h-11 shrink-0 rounded-md border border-graphite/30 px-3 text-sm font-medium hover:bg-graphite/5 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest"
          >
            {showPassword ? "Ocultar" : "Mostrar"}
            <span className="sr-only"> senha</span>
          </button>
        </div>
      </div>

      <div aria-live="assertive" className="min-h-0">
        {error ? (
          <p id={ids.error} role="alert" className="rounded-md border border-[#9b2c2c]/40 bg-[#fdf2f2] px-3 py-2 text-sm text-[#7a1f1f]">
            {error}
          </p>
        ) : null}
      </div>

      <button
        type="submit"
        disabled={submitting}
        aria-busy={submitting}
        className="h-11 rounded-md bg-forest px-4 font-medium text-offwhite hover:bg-forest/90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest disabled:cursor-wait disabled:opacity-75"
      >
        {submitting ? "Entrando…" : "Entrar"}
      </button>
    </form>
  );
}
