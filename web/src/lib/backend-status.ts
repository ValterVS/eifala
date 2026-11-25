const DEFAULT_API_URL = "http://localhost:8080";
const REQUEST_TIMEOUT_MS = 3000;

export type ApiInfo = {
  name: string;
  description: string;
  version: string;
};

export type BackendStatus =
  | { state: "online"; info: ApiInfo }
  | { state: "offline"; reason: string };

function apiBaseUrl(): string {
  return (process.env.EIFALA_API_URL ?? DEFAULT_API_URL).replace(/\/+$/, "");
}

function isApiInfo(value: unknown): value is ApiInfo {
  if (typeof value !== "object" || value === null) return false;
  const candidate = value as Record<string, unknown>;
  return (
    typeof candidate.name === "string" &&
    typeof candidate.description === "string" &&
    typeof candidate.version === "string"
  );
}

/**
 * Performs a real request to the backend identification endpoint.
 * Runs on the server only, so the API address is never shipped to the browser.
 */
export async function getBackendStatus(): Promise<BackendStatus> {
  try {
    const response = await fetch(`${apiBaseUrl()}/api/v1/info`, {
      cache: "no-store",
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });

    if (!response.ok) {
      return { state: "offline", reason: `resposta HTTP ${response.status}` };
    }

    const body: unknown = await response.json();
    if (!isApiInfo(body)) {
      return { state: "offline", reason: "resposta em formato inesperado" };
    }

    return { state: "online", info: body };
  } catch (error) {
    const timedOut = error instanceof DOMException && error.name === "TimeoutError";
    return {
      state: "offline",
      reason: timedOut ? "sem resposta no tempo limite" : "não foi possível conectar",
    };
  }
}
