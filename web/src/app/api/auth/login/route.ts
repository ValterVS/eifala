import type { NextRequest } from "next/server";
import { forwardToBackend } from "@/lib/server/bff";

export function POST(request: NextRequest) {
  return forwardToBackend(request, { method: "POST", path: "/api/v1/auth/login" });
}
