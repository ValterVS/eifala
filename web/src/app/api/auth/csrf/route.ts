import type { NextRequest } from "next/server";
import { forwardToBackend } from "@/lib/server/bff";

/** Issues the CSRF cookie (XSRF-TOKEN) through the BFF, so it is set on this application's origin. */
export function GET(request: NextRequest) {
  return forwardToBackend(request, { method: "GET", path: "/api/v1/auth/csrf" });
}
