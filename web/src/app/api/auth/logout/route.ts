import type { NextRequest } from "next/server";
import { forwardToBackend } from "@/lib/server/bff";

/** Logout invalidates the session on the backend; the expired cookie is forwarded to the browser. */
export function POST(request: NextRequest) {
  return forwardToBackend(request, { method: "POST", path: "/api/v1/auth/logout" });
}
