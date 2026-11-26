import { type NextRequest, NextResponse } from "next/server";
import { sessionCookieName } from "@/lib/session-cookie";

/**
 * Optimistic redirect for protected pages: without any session cookie there is no point rendering
 * them. This is a convenience, not a security barrier: the pages always validate the session with the
 * backend, and the backend authorizes every request on its own.
 */
export function proxy(request: NextRequest) {
  if (request.cookies.has(sessionCookieName())) return NextResponse.next();
  return NextResponse.redirect(new URL("/login", request.url));
}

export const config = {
  matcher: ["/app/:path*", "/select-workspace"],
};
