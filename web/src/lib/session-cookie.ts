/**
 * Name of the backend session cookie, which must match the backend's eifala.security.session.cookie-name.
 * Production (HTTPS) uses the __Host- prefixed name: Secure, Path=/, no Domain. Local HTTP development
 * (`next dev` with the backend's "local" profile) uses the plain name. EIFALA_SESSION_COOKIE_NAME
 * overrides the default; it is read on the server only and never shipped to the browser.
 *
 * Only this cookie (plus the CSRF cookie) is ever forwarded to the backend.
 */
export function sessionCookieName(): string {
  const configured = process.env.EIFALA_SESSION_COOKIE_NAME?.trim();
  if (configured) return configured;
  return process.env.NODE_ENV === "development" ? "eifala_session" : "__Host-eifala_session";
}
