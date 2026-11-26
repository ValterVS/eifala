import "server-only";

/**
 * Server-side access to the Ei, fala! backend. The backend address comes from EIFALA_API_URL (never
 * NEXT_PUBLIC_*) and is never shipped to the browser.
 */

const DEFAULT_API_URL = "http://localhost:8080";
export const BACKEND_TIMEOUT_MS = 5000;

/**
 * Cookies the browser may hold for the backend session, and the only cookies ever forwarded to it.
 * Production uses the __Host- prefixed name; local HTTP development uses the plain one.
 */
export const SESSION_COOKIE_NAMES = ["__Host-eifala_session", "eifala_session"] as const;
export const CSRF_COOKIE_NAME = "XSRF-TOKEN";
export const CSRF_HEADER_NAME = "X-XSRF-TOKEN";
const FORWARDED_COOKIE_NAMES: readonly string[] = [...SESSION_COOKIE_NAMES, CSRF_COOKIE_NAME];

export function backendUrl(path: string): string {
  const base = (process.env.EIFALA_API_URL ?? DEFAULT_API_URL).replace(/\/+$/, "");
  return `${base}${path}`;
}

type NamedCookie = { name: string; value: string };

/** Builds a Cookie header with only the allow-listed cookies. */
export function forwardedCookieHeader(cookies: readonly NamedCookie[]): string | undefined {
  const header = cookies
    .filter((cookie) => FORWARDED_COOKIE_NAMES.includes(cookie.name))
    .map((cookie) => `${cookie.name}=${cookie.value}`)
    .join("; ");
  return header.length > 0 ? header : undefined;
}

export function hasSessionCookie(cookies: readonly NamedCookie[]): boolean {
  return cookies.some((cookie) => (SESSION_COOKIE_NAMES as readonly string[]).includes(cookie.name));
}

export type WorkspaceRole = "OWNER" | "ADMIN" | "AGENT";

export type SelectedWorkspace = {
  id: string;
  name: string;
  role: WorkspaceRole;
  permissions: string[];
};

export type CurrentUser = {
  id: string;
  displayName: string;
  email: string;
  currentWorkspace: SelectedWorkspace | null;
};

export type AccessibleWorkspace = {
  id: string;
  name: string;
  role: WorkspaceRole;
};

export type CurrentWorkspace = SelectedWorkspace & { createdAt: string };

/** Outcome of a backend read: data, or a reason the page must handle explicitly. */
export type BackendResult<T> =
  | { kind: "ok"; data: T }
  | { kind: "unauthenticated" }
  | { kind: "forbidden"; problem: string }
  | { kind: "unavailable" };

/** GET with the browser's session cookies, never cached. */
export async function backendGet<T>(
  path: string,
  cookies: readonly NamedCookie[],
  isValid: (value: unknown) => value is T,
): Promise<BackendResult<T>> {
  const headers: Record<string, string> = { Accept: "application/json" };
  const cookieHeader = forwardedCookieHeader(cookies);
  if (cookieHeader) headers.Cookie = cookieHeader;

  let response: Response;
  try {
    response = await fetch(backendUrl(path), {
      cache: "no-store",
      headers,
      redirect: "manual",
      signal: AbortSignal.timeout(BACKEND_TIMEOUT_MS),
    });
  } catch {
    return { kind: "unavailable" };
  }

  if (response.status === 401) return { kind: "unauthenticated" };
  if (response.status === 403) {
    return { kind: "forbidden", problem: await problemType(response) };
  }
  if (!response.ok) return { kind: "unavailable" };

  const body: unknown = await response.json().catch(() => null);
  return isValid(body) ? { kind: "ok", data: body } : { kind: "unavailable" };
}

async function problemType(response: Response): Promise<string> {
  const body: unknown = await response.json().catch(() => null);
  if (isRecord(body) && typeof body.type === "string") {
    return body.type.replace("urn:eifala:problem:", "");
  }
  return "access-denied";
}

// --- Response validation: external data is never trusted blindly ---------------------------

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function isRole(value: unknown): value is WorkspaceRole {
  return value === "OWNER" || value === "ADMIN" || value === "AGENT";
}

function isSelectedWorkspace(value: unknown): value is SelectedWorkspace {
  return (
    isRecord(value) &&
    typeof value.id === "string" &&
    typeof value.name === "string" &&
    isRole(value.role) &&
    Array.isArray(value.permissions) &&
    value.permissions.every((permission) => typeof permission === "string")
  );
}

export function isCurrentUser(value: unknown): value is CurrentUser {
  return (
    isRecord(value) &&
    typeof value.id === "string" &&
    typeof value.displayName === "string" &&
    typeof value.email === "string" &&
    (value.currentWorkspace === null || isSelectedWorkspace(value.currentWorkspace))
  );
}

export function isAccessibleWorkspaceList(value: unknown): value is AccessibleWorkspace[] {
  return (
    Array.isArray(value) &&
    value.every(
      (item) => isRecord(item) && typeof item.id === "string" && typeof item.name === "string" && isRole(item.role),
    )
  );
}

export function isCurrentWorkspace(value: unknown): value is CurrentWorkspace {
  return isSelectedWorkspace(value) && typeof (value as Record<string, unknown>).createdAt === "string";
}
