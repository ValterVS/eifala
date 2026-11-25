import { connection } from "next/server";
import { getBackendStatus } from "@/lib/backend-status";

export async function BackendStatusText() {
  // Status must reflect the backend at request time, never a prerendered value.
  await connection();
  const status = await getBackendStatus();

  if (status.state === "online") {
    return (
      <span className="inline-flex items-center gap-2">
        <span aria-hidden="true" className="size-2 rounded-full bg-forest" />
        Conectada
        <span className="text-graphite/60">
          · {status.info.name} {status.info.version}
        </span>
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-2">
      <span aria-hidden="true" className="size-2 rounded-full border border-graphite/60" />
      Indisponível
      <span className="text-graphite/60">· {status.reason}</span>
    </span>
  );
}
