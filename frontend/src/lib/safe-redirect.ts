/**
 * Validates a post-login `next` target so it can only point to a relative path
 * inside this app (prevents open redirects such as `//evil.com`, `/\evil.com`,
 * `https://evil.com`).
 */
export function safeNextPath(
  next: string | null | undefined,
  fallback = "/dashboard",
): string {
  if (!next) return fallback;
  if (!next.startsWith("/")) return fallback;
  if (next.startsWith("//")) return fallback;
  if (next.includes("\\")) return fallback;
  // Control characters (incl. CR/LF used for header-style tricks) are never valid.
  if (/[\u0000-\u001f\u007f]/.test(next)) return fallback;
  return next;
}
