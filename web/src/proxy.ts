import { type NextRequest, NextResponse } from "next/server";
import {
  contentSecurityPolicy,
  createNonce,
  securityContext,
  STRICT_TRANSPORT_SECURITY,
} from "@/lib/security-headers";
import { sessionCookieName } from "@/lib/session-cookie";

/** Pages that only make sense with a session. */
const PROTECTED_PAGES = [/^\/app(\/|$)/, /^\/select-workspace\/?$/];

/** /app/{workspaceId}: the id must be a UUID before anything is rendered or asked to the backend. */
const WORKSPACE_PAGE = /^\/app\/([^/]+)/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Runs before every page:
 * 1. Optimistic redirect: a protected page requested without the session cookie goes to /login. This
 *    is a convenience, not a security barrier: pages always validate the session with the backend, and
 *    the backend authorizes every request on its own.
 * 2. Content Security Policy with a per-request nonce, passed to Next.js through the request headers so
 *    it can mark its own scripts and styles, and sent to the browser on the response.
 */
export function proxy(request: NextRequest) {
  const context = securityContext();
  const requiresSession = PROTECTED_PAGES.some((pattern) => pattern.test(request.nextUrl.pathname));

  if (requiresSession && !request.cookies.has(sessionCookieName())) {
    return withTransportSecurity(NextResponse.redirect(new URL("/login", request.url)), context.https);
  }
  const workspaceSegment = request.nextUrl.pathname.match(WORKSPACE_PAGE)?.[1];
  const malformedWorkspace = workspaceSegment !== undefined && !UUID.test(workspaceSegment);

  const nonce = createNonce();
  const policy = contentSecurityPolicy(nonce, context);
  const requestHeaders = new Headers(request.headers);
  requestHeaders.set("x-nonce", nonce);
  requestHeaders.set("Content-Security-Policy", policy);

  // A malformed workspace id renders the standard "not found" page with a real 404 status.
  const response = malformedWorkspace
    ? NextResponse.rewrite(new URL("/pagina-nao-encontrada", request.url), { request: { headers: requestHeaders } })
    : NextResponse.next({ request: { headers: requestHeaders } });
  response.headers.set("Content-Security-Policy", policy);
  return withTransportSecurity(response, context.https);
}

function withTransportSecurity(response: NextResponse, https: boolean): NextResponse {
  if (https) response.headers.set("Strict-Transport-Security", STRICT_TRANSPORT_SECURITY);
  return response;
}

export const config = {
  // Every page. Not the BFF routes (JSON, own headers), Next.js static files or the public brand assets.
  matcher: ["/((?!api/|_next/static/|_next/image|brand/|icon\\.svg|favicon\\.ico).*)"],
};
