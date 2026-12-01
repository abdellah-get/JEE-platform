"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef } from "react";

import * as api from "@/lib/api";
import { notificationsStreamUrl } from "@/lib/api";
import { queryKeys } from "@/lib/query-keys";

/**
 * Opens an authenticated SSE stream for unread notification pushes.
 * Falls back to whatever polling TanStack Query already has when the stream drops.
 *
 * The access JWT is short-lived: when the stream (re)connect is rejected with 401 we
 * refresh the session once (single-flight in `api`) and retry with the new token,
 * instead of looping forever on the expired one. If the refresh itself fails the
 * session is gone and `AuthProvider` handles the logout/redirect.
 */
export function useNotificationStream(accessToken: string | null) {
  const queryClient = useQueryClient();
  const retryRef = useRef(0);
  const tokenRef = useRef<string | null>(accessToken);

  useEffect(() => {
    tokenRef.current = accessToken;
  }, [accessToken]);

  useEffect(() => {
    if (!accessToken) return;

    const initialToken: string = accessToken;
    let cancelled = false;
    let abort: AbortController | null = null;
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null;

    const open = (token: string, signal: AbortSignal) =>
      fetch(notificationsStreamUrl(), {
        method: "GET",
        headers: {
          Authorization: `Bearer ${token}`,
          Accept: "text/event-stream",
        },
        signal,
        credentials: "include",
      });

    const connect = async () => {
      if (cancelled) return;
      abort = new AbortController();
      try {
        let res = await open(tokenRef.current ?? initialToken, abort.signal);
        if (res.status === 401) {
          // Expired access JWT: refresh once and retry with the new token.
          const fresh = await api.refresh();
          if (!fresh.accessToken) return;
          tokenRef.current = fresh.accessToken;
          res = await open(fresh.accessToken, abort.signal);
        }
        if (!res.ok || !res.body) {
          throw new Error(`SSE ${res.status}`);
        }
        retryRef.current = 0;
        const reader = res.body.getReader();
        const decoder = new TextDecoder();
        let buffer = "";
        while (!cancelled) {
          const { done, value } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });
          const chunks = buffer.split("\n\n");
          buffer = chunks.pop() ?? "";
          for (const chunk of chunks) {
            const lines = chunk.split("\n");
            let eventName = "message";
            let data = "";
            for (const line of lines) {
              if (line.startsWith("event:")) {
                eventName = line.slice(6).trim();
              } else if (line.startsWith("data:")) {
                data += line.slice(5).trim();
              }
            }
            if (eventName === "notifications" && data) {
              try {
                const parsed = JSON.parse(data) as { unreadCount?: number };
                if (typeof parsed.unreadCount === "number") {
                  queryClient.setQueryData(queryKeys.unreadNotificationCount, {
                    count: parsed.unreadCount,
                  });
                }
              } catch {
                // ignore malformed payloads
              }
              void queryClient.invalidateQueries({
                queryKey: ["notifications"],
              });
            }
          }
        }
      } catch (err) {
        // Refresh rejected = session expired/revoked: stop; AuthProvider logs out.
        if (err instanceof api.ApiError && err.status === 401) return;
        // aborted or network â€” reconnect with backoff; polling remains as fallback
      }
      if (!cancelled) {
        const delay = Math.min(30_000, 2000 * 2 ** retryRef.current);
        retryRef.current += 1;
        reconnectTimer = setTimeout(() => {
          void connect();
        }, delay);
      }
    };

    void connect();

    return () => {
      cancelled = true;
      abort?.abort();
      if (reconnectTimer) clearTimeout(reconnectTimer);
    };
  }, [accessToken, queryClient]);
}
