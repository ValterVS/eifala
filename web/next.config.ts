import type { NextConfig } from "next";

/** Pages that render data of an authenticated session: never stored by browsers or shared caches. */
const AUTHENTICATED_PAGES = ["/app", "/app/:path*", "/select-workspace"];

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
      {
        source: "/:path*",
        headers: [
          { key: "X-Content-Type-Options", value: "nosniff" },
          { key: "X-Frame-Options", value: "DENY" },
          { key: "Referrer-Policy", value: "same-origin" },
        ],
      },
      ...AUTHENTICATED_PAGES.map((source) => ({
        source,
        headers: [{ key: "Cache-Control", value: "private, no-store, max-age=0, must-revalidate" }],
      })),
    ];
  },
};

export default nextConfig;
