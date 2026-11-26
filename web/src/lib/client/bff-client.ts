/**
 * Browser-side calls to this application's own BFF routes (/api/auth/*). The session cookie is
 * HttpOnly and never touched here; only the CSRF token cookie is read, to echo it in the
 * X-XSRF-TOKEN header as the backend requires. Nothing is stored in localStorage or sessionStorage.
 */

const CSRF_COOKIE = "XSRF-TOKEN";
const CSRF_HEADER = "X-XSRF-TOKEN";

function readCsrfCookie(): string | null {
  const entry = document.cookie
    .split(";")
    .map((part) => part.trim())
    .find((part) => part.startsWith(`${CSRF_COOKIE}=`));
  return entry ? decodeURIComponent(entry.slice(CSRF_COOKIE.length + 1)) : null;
}

async function obtainCsrfToken(forceRefresh: boolean): Promise<string | null> {
  const existing = forceRefresh ? null : readCsrfCookie();
  if (existing) return existing;
  await fetch("/api/auth/csrf", { cache: "no-store", credentials: "same-origin" });
  return readCsrfCookie();
}

export type ProblemBody = { type?: string; title?: string; detail?: string };

export type BffResult =
  | { ok: true; status: number; body: unknown }
  | { ok: false; status: number; problem: ProblemBody; retryAfterSeconds: number | null };

/** Sends a state-changing request with the CSRF header; retries once with a fresh token if rejected. */
export async function sendWithCsrf(path: string, method: "POST" | "PUT", body?: unknown): Promise<BffResult> {
  let response = await send(path, method, body, await obtainCsrfToken(false));
  if (response.status === 403 && (await isCsrfRejection(response.clone()))) {
    response = await send(path, method, body, await obtainCsrfToken(true));
  }
  const parsed: unknown = response.status === 204 ? null : await response.json().catch(() => null);
  if (response.ok) return { ok: true, status: response.status, body: parsed };
  const retryAfter = Number(response.headers.get("retry-after"));
  return {
    ok: false,
    status: response.status,
    problem: isProblem(parsed) ? parsed : {},
    retryAfterSeconds: Number.isFinite(retryAfter) && retryAfter > 0 ? retryAfter : null,
  };
}

async function send(path: string, method: string, body: unknown, csrfToken: string | null): Promise<Response> {
  const headers: Record<string, string> = { Accept: "application/json" };
  if (csrfToken) headers[CSRF_HEADER] = csrfToken;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  try {
    return await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      cache: "no-store",
      credentials: "same-origin",
    });
  } catch {
    return new Response(null, { status: 503 });
  }
}

async function isCsrfRejection(response: Response): Promise<boolean> {
  const body: unknown = await response.json().catch(() => null);
  return isProblem(body) && body.type === "urn:eifala:problem:csrf";
}

function isProblem(value: unknown): value is ProblemBody {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}
