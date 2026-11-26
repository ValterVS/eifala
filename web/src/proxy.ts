import { type NextRequest, NextResponse } from "next/server";

/**
 * Optimistic redirect for protected pages: without any session cookie there is no point rendering
 * them. This is a convenience, not a security barrier: the pages always validate the session with the
 * backend, and the backend authorizes every request on its own.
 */
const SESSION_COOKIE_NAMES = ["__Host-eifala_session", "eifala_session"];

export function proxy(request: NextRequest) {
  const hasSession = SESSION_COOKIE_NAMES.some((name) => request.cookies.has(name));
  if (hasSession) return NextResponse.next();
  return NextResponse.redirect(new URL("/login", request.url));
}

export const config = {
  matcher: ["/app/:path*", "/select-workspace"],
};
