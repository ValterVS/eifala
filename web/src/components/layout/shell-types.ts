/** Serializable data the server layout passes to the client shell; all of it comes from the backend. */
export type ShellUser = { displayName: string; email: string };

export type ShellWorkspace = { id: string; name: string; role: string; permissions: string[] };

export type ShellWorkspaceOption = { id: string; name: string; role: string };

/**
 * Visual preference only (never used for authorization): whether the desktop sidebar is collapsed.
 * Kept in a first-party cookie so the server renders the right width without a flash; it is not sent
 * to the backend (the BFF forwards only the session and CSRF cookies).
 */
export const SIDEBAR_COOKIE = "eifala_sidebar";
