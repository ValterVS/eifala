import "server-only";
import { cookies } from "next/headers";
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
 * Data access for protected pages. Every call asks the backend, with the browser's session cookie,
 * at request time: nothing about the session is cached by Next.js, so logout, expiry and revoked
 * access take effect on the next render.
 */

export async function getCurrentUser(): Promise<BackendResult<CurrentUser>> {
  return backendGet("/api/v1/auth/me", (await cookies()).getAll(), isCurrentUser);
}

export async function getAccessibleWorkspaces(): Promise<BackendResult<AccessibleWorkspace[]>> {
  return backendGet("/api/v1/auth/workspaces", (await cookies()).getAll(), isAccessibleWorkspaceList);
}

export async function getCurrentWorkspace(): Promise<BackendResult<CurrentWorkspace>> {
  return backendGet("/api/v1/workspaces/current", (await cookies()).getAll(), isCurrentWorkspace);
}

export const ROLE_LABELS: Record<string, string> = {
  OWNER: "Proprietário(a)",
  ADMIN: "Administrador(a)",
  AGENT: "Atendente",
};

export const PERMISSION_LABELS: Record<string, string> = {
  WORKSPACE_VIEW: "Ver os dados da empresa",
};
