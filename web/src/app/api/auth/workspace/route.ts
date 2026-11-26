import type { NextRequest } from "next/server";
import { forwardToBackend } from "@/lib/server/bff";

/** Workspace selection request; the backend authorizes it against the current membership. */
export function PUT(request: NextRequest) {
  return forwardToBackend(request, { method: "PUT", path: "/api/v1/auth/workspace" });
}
