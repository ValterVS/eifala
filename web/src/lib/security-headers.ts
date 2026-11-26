/**
 * Security headers computed per request (docs/frontend-architecture.md, "Content Security Policy").
 * Static headers that never change live in next.config.ts.
 */

export type SecurityContext = {
  /** `next dev`: React needs eval for debugging and injects styles without a nonce. */
  development: boolean;
  /** Public origin served over HTTPS (EIFALA_WEB_ORIGIN): enables HSTS and upgrade-insecure-requests. */
  https: boolean;
};

export function securityContext(): SecurityContext {
  return {
    development: process.env.NODE_ENV === "development",
    https: (process.env.EIFALA_WEB_ORIGIN ?? "").startsWith("https://"),
  };
}

/** A fresh, unpredictable nonce for each response (128 bits from the Web Crypto CSPRNG). */
export function createNonce(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return btoa(String.fromCharCode(...bytes));
}

/**
 * Nonce-based policy: Next.js attaches the nonce to every script and style it renders (pages are
 * rendered per request, see app/layout.tsx), 'strict-dynamic' lets those scripts load their chunks,
 * and nothing else may run. Same-origin only: the browser talks to the BFF, never to the backend or to
 * third parties; fonts and images are served by this application.
 */
export function contentSecurityPolicy(nonce: string, context: SecurityContext): string {
  const scriptSources = [`'nonce-${nonce}'`, "'strict-dynamic'"];
  if (context.development) scriptSources.push("'unsafe-eval'");
  const styleSources = context.development ? ["'self'", "'unsafe-inline'"] : ["'self'", `'nonce-${nonce}'`];

  const directives = [
    "default-src 'self'",
    `script-src ${scriptSources.join(" ")}`,
    `style-src ${styleSources.join(" ")}`,
    "img-src 'self'",
    "font-src 'self'",
    "connect-src 'self'",
    "manifest-src 'self'",
    "media-src 'none'",
    "worker-src 'none'",
    "frame-src 'none'",
    "object-src 'none'",
    "base-uri 'none'",
    "form-action 'self'",
    "frame-ancestors 'none'",
  ];
  if (context.https) directives.push("upgrade-insecure-requests");
  return directives.join("; ");
}

/** Two years, subdomains included; only ever sent over HTTPS deployments, never to local HTTP. */
export const STRICT_TRANSPORT_SECURITY = "max-age=63072000; includeSubDomains";
