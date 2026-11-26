import "server-only";
import { type NextRequest, NextResponse } from "next/server";
import { BACKEND_TIMEOUT_MS, CSRF_HEADER_NAME, backendUrl, forwardedCookieHeader } from "./backend";

/**
 * Backend-for-frontend forwarding. Each route handler forwards exactly one fixed backend operation:
 * there is no generic proxy and no user-supplied target URL.
 *
 * Protections applied before anything reaches the backend:
 * - state-changing requests must come from this application's own origin (Origin, Sec-Fetch-Site, Host);
 * - bodies must be JSON and at most MAX_BODY_BYTES;
 * - only the session and CSRF cookies and a few headers are forwarded (never X-Forwarded-*, never
 *   arbitrary client headers);
 * - a timeout bounds every backend call; a failure becomes a generic 503.
 * Responses keep the backend status and body, forward every Set-Cookie header, and are never cached.
 * The backend still enforces authentication, CSRF and authorization on its own.
 */

const MAX_BODY_BYTES = 8 * 1024;

type Operation = {
  method: "GET" | "POST" | "PUT";
  path: string;
};

export async function forwardToBackend(request: NextRequest, operation: Operation): Promise<NextResponse> {
  if (operation.method !== "GET") {
    const rejection = rejectCrossOrigin(request);
    if (rejection) return rejection;
  }

  let body: string | undefined;
  if (operation.method !== "GET") {
    const read = await readJsonBody(request);
    if (read instanceof NextResponse) return read;
    body = read.length > 0 ? read : undefined;
  }

  const headers: Record<string, string> = { Accept: "application/json" };
  const cookieHeader = forwardedCookieHeader(request.cookies.getAll());
  if (cookieHeader) headers.Cookie = cookieHeader;
  const csrfToken = request.headers.get(CSRF_HEADER_NAME);
  if (csrfToken) headers[CSRF_HEADER_NAME] = csrfToken;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  let backendResponse: Response;
  try {
    backendResponse = await fetch(backendUrl(operation.path), {
      method: operation.method,
      headers,
      body,
      cache: "no-store",
      redirect: "manual",
      signal: AbortSignal.timeout(BACKEND_TIMEOUT_MS),
    });
  } catch {
    return problem(503, "service-unavailable", "Serviço indisponível", "Não foi possível conectar ao serviço.");
  }

  const responseBody = backendResponse.status === 204 ? null : await backendResponse.arrayBuffer();
  const response = new NextResponse(responseBody, { status: backendResponse.status });
  const contentType = backendResponse.headers.get("content-type");
  if (contentType && responseBody) response.headers.set("Content-Type", contentType);
  const retryAfter = backendResponse.headers.get("retry-after");
  if (retryAfter) response.headers.set("Retry-After", retryAfter);
  for (const cookie of backendResponse.headers.getSetCookie()) {
    response.headers.append("Set-Cookie", cookie);
  }
  noStore(response);
  return response;
}

/**
 * CSRF defense in depth at the BFF: browsers always send Origin on cross-origin state-changing
 * requests, and Sec-Fetch-Site when they support it. Requests from other sites are refused here, and
 * the backend still requires its CSRF token.
 */
function rejectCrossOrigin(request: NextRequest): NextResponse | null {
  const expectedOrigin = allowedOrigin(request);
  const origin = request.headers.get("origin");
  const fetchSite = request.headers.get("sec-fetch-site");
  const host = request.headers.get("host");

  const originMatches = origin !== null && origin === expectedOrigin;
  const siteMatches = fetchSite === null || fetchSite === "same-origin";
  const hostMatches = host !== null && host === new URL(expectedOrigin).host;

  if (originMatches && siteMatches && hostMatches) return null;
  return problem(403, "origin-rejected", "Requisição recusada", "Origem da requisição não permitida.");
}

/** The public origin of this application: EIFALA_WEB_ORIGIN when configured, else the request's own. */
function allowedOrigin(request: NextRequest): string {
  const configured = process.env.EIFALA_WEB_ORIGIN;
  return configured ? configured.replace(/\/+$/, "") : request.nextUrl.origin;
}

async function readJsonBody(request: NextRequest): Promise<string | NextResponse> {
  const declaredLength = Number(request.headers.get("content-length") ?? "0");
  if (declaredLength > MAX_BODY_BYTES) {
    return problem(413, "payload-too-large", "Requisição muito grande", "A requisição excede o tamanho permitido.");
  }
  const contentType = request.headers.get("content-type") ?? "";
  const text = await request.text();
  if (new TextEncoder().encode(text).byteLength > MAX_BODY_BYTES) {
    return problem(413, "payload-too-large", "Requisição muito grande", "A requisição excede o tamanho permitido.");
  }
  if (text.length > 0 && !contentType.toLowerCase().startsWith("application/json")) {
    return problem(415, "unsupported-media-type", "Formato não suportado", "Envie os dados em JSON.");
  }
  return text;
}

function problem(status: number, type: string, title: string, detail: string): NextResponse {
  const response = NextResponse.json(
    { type: `urn:eifala:problem:${type}`, title, status, detail },
    { status, headers: { "Content-Type": "application/problem+json" } },
  );
  noStore(response);
  return response;
}

function noStore(response: NextResponse) {
  response.headers.set("Cache-Control", "no-store, private");
  response.headers.set("Pragma", "no-cache");
}
