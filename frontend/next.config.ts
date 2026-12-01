import type { NextConfig } from "next";

const isDev = process.env.NODE_ENV !== "production";

function apiOrigin(): string {
  const raw = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8081";
  try {
    return new URL(raw).origin;
  } catch {
    return "";
  }
}

/**
 * Content-Security-Policy.
 *
 * `script-src`/`style-src` keep `'unsafe-inline'` because App Router hydration
 * injects inline scripts/styles and a nonce-based policy would force every page to
 * render dynamically (see docs/ETUDE-P13.md, mission #180). `'unsafe-eval'` is only
 * allowed in development (React debugging / HMR).
 */
function contentSecurityPolicy(): string {
  const api = apiOrigin();
  const connect = ["'self'", api, isDev ? "ws:" : ""].filter(Boolean).join(" ");
  const directives = [
    "default-src 'self'",
    `script-src 'self' 'unsafe-inline'${isDev ? " 'unsafe-eval'" : ""}`,
    "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data: blob:",
    "font-src 'self' data:",
    `connect-src ${connect}`,
    // PDF/image previews are loaded from same-origin blob: URLs.
    "frame-src 'self' blob:",
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'",
    "frame-ancestors 'none'",
  ];
  return directives.join("; ");
}

const securityHeaders = [
  { key: "Content-Security-Policy", value: contentSecurityPolicy() },
  { key: "X-Frame-Options", value: "DENY" },
  { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
  { key: "X-Content-Type-Options", value: "nosniff" },
];

const nextConfig: NextConfig = {
  async headers() {
    return [
      {
        source: "/:path*",
        headers: securityHeaders,
      },
    ];
  },
};

export default nextConfig;
