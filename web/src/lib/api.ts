export const API_BASE =
  process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080/api/v1";

export const BACKEND_ORIGIN = API_BASE.replace(/\/api\/v1\/?$/, "");

export function formatInr(paise: number | undefined | null): string {
  const val = Number(paise ?? 0);
  const rupees = Math.trunc(val / 100);
  const rem = Math.abs(val % 100);
  return rem === 0
    ? `₹${rupees.toLocaleString("en-IN")}`
    : `₹${rupees.toLocaleString("en-IN")}.${String(rem).padStart(2, "0")}`;
}

export function formatIst(iso: string | undefined | null): string {
  if (!iso) return "—";
  try {
    return (
      new Intl.DateTimeFormat("en-IN", {
        timeZone: "Asia/Kolkata",
        dateStyle: "medium",
        timeStyle: "short",
      }).format(new Date(iso)) + " IST"
    );
  } catch {
    return iso;
  }
}

export class ApiError extends Error {
  status: number;
  code: string;
  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

let inMemoryToken: string | null = null;

export function setAccessToken(token: string | null, rotating = false) {
  if (!rotating) session++;
  inMemoryToken = token;
  if (typeof window !== "undefined") {
    if (token) {
      window.sessionStorage.setItem("pg_access_token", token);
    } else {
      window.sessionStorage.removeItem("pg_access_token");
    }
  }
}

export function getAccessToken(): string | null {
  if (inMemoryToken) return inMemoryToken;
  if (typeof window !== "undefined") {
    inMemoryToken = window.sessionStorage.getItem("pg_access_token");
  }
  return inMemoryToken;
}

let session = 0;
let renewal: Promise<string | null> | undefined;
export async function apiResponse(
  path: string,
  options: RequestInit = {},
): Promise<Response> {
  const token = getAccessToken(),
    started = session;
  const headers: Record<string, string> = {
    ...(options.body ? { "Content-Type": "application/json" } : {}),
    ...(options.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers["Authorization"] = `Bearer ${token}`;
  }

  let res = await fetch(`${API_BASE}${path}`, {
    ...options,
    cache: "no-store",
    headers,
    credentials: "include",
  });

  if (
    token &&
    res.status === 401 &&
    path !== "/auth/login" &&
    path !== "/auth/refresh" &&
    path !== "/auth/register"
  ) {
    if (started !== session)
      throw new DOMException("Session changed", "AbortError");
    const refreshed =
      token !== getAccessToken()
        ? getAccessToken()
        : await (renewal ??= tryRefresh(token).finally(() => {
            renewal = undefined;
          }));
    if (refreshed && started === session && refreshed === getAccessToken()) {
      headers["Authorization"] = `Bearer ${refreshed}`;
      res = await fetch(`${API_BASE}${path}`, {
        ...options,
        cache: "no-store",
        headers,
        credentials: "include",
      });
    }
  }

  if (!res.ok) {
    let code = `HTTP_${res.status}`;
    let detail = res.statusText || "Request failed";
    try {
      const body = await res.json();
      code = body.code || body.title || code;
      detail = body.detail || body.message || detail;
    } catch {
      // ignore non-JSON body
    }
    throw new ApiError(res.status, code, detail);
  }

  return res;
}
export async function apiFetch<T>(
  path: string,
  options: RequestInit = {},
): Promise<T> {
  const res = await apiResponse(path, options);
  if (res.status === 204) return undefined as T;
  const ct = res.headers.get("content-type") || "";
  if (ct.includes("application/json")) {
    return (await res.json()) as T;
  }
  return (await res.text()) as unknown as T;
}

async function tryRefresh(previous: string): Promise<string | null> {
  try {
    const res = await fetch(`${API_BASE}/auth/refresh`, {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ clientType: "WEB" }),
    });
    if (getAccessToken() !== previous) return null;
    if (!res.ok) {
      if (res.status === 401) setAccessToken(null);
      return null;
    }
    const data = await res.json();
    if (data.accessToken && getAccessToken() === previous) {
      setAccessToken(data.accessToken, true);
      return data.accessToken;
    }
    return null;
  } catch {
    return null;
  }
}
