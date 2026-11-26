import type { Metadata } from "next";
import { Suspense } from "react";
import { AuthShell } from "../_components/auth-shell";
import { LoginForm } from "./login-form";

export const metadata: Metadata = {
  title: "Entrar · Ei, fala!",
};

export default function LoginPage() {
  return (
    <AuthShell>
      <h1 className="font-display text-3xl font-semibold tracking-tight sm:text-4xl">Entrar</h1>
      <p className="mt-2 text-graphite/75">Acesse a central de atendimento da sua empresa.</p>
      <Suspense fallback={<p className="mt-8 text-graphite/70">Carregando…</p>}>
        <LoginForm />
      </Suspense>
    </AuthShell>
  );
}
