import "server-only";
import { cookies } from "next/headers";
import { cache } from "react";
import {
  type AccessibleWorkspace,
  type BackendResult,
  type CurrentUser,
  type CurrentWorkspace,
  backendGet,
  isAccessibleWorkspaceList,
  isCurrentUser,
  isCurrentWorkspace,
} from "./backend";

/**
 * Data access for protected pages. Every call asks the backend, with the browser's session cookie, at
 * request time: nothing about the session is cached across requests, so logout, expiry and revoked
 * access take effect on the next render. React's cache() only deduplicates calls within one render
 * (the layout and the page of the same request share one backend call).
 */

export const getCurrentUser = cache(async (): Promise<BackendResult<CurrentUser>> => {
  return backendGet("/api/v1/auth/me", (await cookies()).getAll(), isCurrentUser);
});

export const getAccessibleWorkspaces = cache(async (): Promise<BackendResult<AccessibleWorkspace[]>> => {
  return backendGet("/api/v1/auth/workspaces", (await cookies()).getAll(), isAccessibleWorkspaceList);
});

/**
 * The workspace named in the page URL, authorized by the backend against the current membership
 * (ADR 0011). Independent of the workspace selected in the session, which other tabs may change.
 */
export const getWorkspace = cache(async (workspaceId: string): Promise<BackendResult<CurrentWorkspace>> => {
  return backendGet(`/api/v1/workspaces/${encodeURIComponent(workspaceId)}`, (await cookies()).getAll(), isCurrentWorkspace);
});

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function isUuid(value: string): boolean {
  return UUID_PATTERN.test(value);
}
