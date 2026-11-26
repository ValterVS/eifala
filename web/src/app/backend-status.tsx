import { connection } from "next/server";
import { getBackendStatus } from "@/lib/backend-status";

export async function BackendStatusText() {
  // Status must reflect the backend at request time, never a prerendered value.
  await connection();
  const status = await getBackendStatus();

  if (status.state === "online") {
    return (
      <span className="inline-flex items-center gap-2">
        <span aria-hidden="true" className="size-2 rounded-full bg-primary" />
        Conectada
        <span className="text-foreground-muted">
          · {status.info.name} {status.info.version}
        </span>
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-2">
      <span aria-hidden="true" className="size-2 rounded-full border border-border-strong" />
      Indisponível
      <span className="text-foreground-muted">· {status.reason}</span>
    </span>
  );
}
