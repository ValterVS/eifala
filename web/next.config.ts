import type { NextConfig } from "next";

/** Pages that render data of an authenticated session: never stored by browsers or shared caches. */
const AUTHENTICATED_PAGES = ["/app", "/app/:path*", "/select-workspace"];

/**
 * Static security headers. The Content Security Policy (per-request nonce) and HSTS (HTTPS deployments
 * only) are set in src/proxy.ts.
 */
const SECURITY_HEADERS = [
  { key: "X-Content-Type-Options", value: "nosniff" },
  // Legacy equivalent of CSP frame-ancestors 'none', for browsers that ignore CSP.
  { key: "X-Frame-Options", value: "DENY" },
  { key: "Referrer-Policy", value: "same-origin" },
  { key: "Cross-Origin-Opener-Policy", value: "same-origin" },
  { key: "Cross-Origin-Resource-Policy", value: "same-origin" },
  {
    key: "Permissions-Policy",
    value: "camera=(), microphone=(), geolocation=(), payment=(), usb=(), browsing-topics=()",
  },
];

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  poweredByHeader: false,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
  async headers() {
    return [
      { source: "/:path*", headers: SECURITY_HEADERS },
      // BFF responses are JSON: nothing in them may be rendered, framed or run.
      { source: "/api/:path*", headers: [{ key: "Content-Security-Policy", value: "default-src 'none'; frame-ancestors 'none'" }] },
      ...AUTHENTICATED_PAGES.map((source) => ({
        source,
        headers: [{ key: "Cache-Control", value: "private, no-store, max-age=0, must-revalidate" }],
      })),
    ];
  },
};

export default nextConfig;
