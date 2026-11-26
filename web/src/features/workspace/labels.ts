/**
 * Display texts for values defined by the backend. They translate names only: which role grants which
 * permission is decided by the backend (WorkspaceRole.permissions()) and never mirrored here.
 */

export const ROLE_LABELS: Record<string, string> = {
  OWNER: "Proprietário(a)",
  ADMIN: "Administrador(a)",
  AGENT: "Atendente",
};

export const PERMISSION_LABELS: Record<string, string> = {
  WORKSPACE_VIEW: "Ver os dados da empresa",
};

export function roleLabel(role: string): string {
  return ROLE_LABELS[role] ?? role;
}

export function permissionLabel(permission: string): string {
  return PERMISSION_LABELS[permission] ?? permission;
}
