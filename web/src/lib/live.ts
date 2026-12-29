import { useEffect, useState } from "react";
import { apiResponse } from "./api";
export function useLive(refresh: () => void) {
  const [status, set] = useState("Connecting");
  useEffect(() => {
    let timer: number | undefined, active: AbortController | undefined;
    function stop() {
      clearTimeout(timer);
      active?.abort();
    }
    async function connect() {
      stop();
      if (document.hidden) {
        set("Paused");
        return;
      }
      active = new AbortController();
      const { signal } = active;
      try {
        const response = await apiResponse("/notifications/stream", {
          signal,
          headers: { Accept: "text/event-stream" },
        });
        const reader = response
          .body!.pipeThrough(new TextDecoderStream())
          .getReader();
        set("Connected");
        refresh();
        let pending = "";
        while (!signal.aborted) {
          const { value, done } = await reader.read();
          if (done) break;
          const parts = (pending + value)
            .replaceAll("\r\n", "\n")
            .split("\n\n");
          pending = parts.pop() || "";
          if (parts.some((p) => /event:\s*(notification|update)/.test(p))) refresh();
        }
      } catch {
        if (signal.aborted) return;
      }
      if (!signal.aborted) {
        set("Reconnecting");
        timer = window.setTimeout(connect, 8000);
      }
    }
    connect();
    document.addEventListener("visibilitychange", connect);
    return () => {
      stop();
      document.removeEventListener("visibilitychange", connect);
    };
  }, [refresh]);
  return status;
}
