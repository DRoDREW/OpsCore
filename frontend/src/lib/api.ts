import type { AuthSession } from "@/lib/types";

type ApiProblem = {
  detail?: string;
  code?: string;
};

type RequestOptions = {
  retryUnauthorized?: boolean;
  csrf?: boolean;
};

export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;

  constructor(message: string, status: number, code?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

let accessToken: string | null = null;
let refreshInFlight: Promise<AuthSession | null> | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

function csrfToken() {
  if (typeof document === "undefined") return null;
  const cookie = document.cookie
    .split("; ")
    .find((part) => part.startsWith("EOMP_XSRF="));
  return cookie ? decodeURIComponent(cookie.slice("EOMP_XSRF=".length)) : null;
}

async function refreshSession(): Promise<AuthSession | null> {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      const csrf = csrfToken();
      if (!csrf) return null;

      const response = await fetch("/api/v1/auth/refresh", {
        method: "POST",
        credentials: "include",
        headers: { "X-CSRF-Token": csrf },
      });
      if (response.status === 401 || response.status === 403) return null;
      if (!response.ok) {
        let problem: ApiProblem = {};
        try {
          problem = (await response.json()) as ApiProblem;
        } catch {
          problem = {};
        }
        throw new ApiError(
          problem.detail ?? `Session refresh failed with status ${response.status}.`,
          response.status,
          problem.code,
        );
      }

      const session = (await response.json()) as AuthSession;
      setAccessToken(session.accessToken);
      return session;
    })().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

export async function restoreSession() {
  return refreshSession();
}

export async function apiRequest<T>(
  path: string,
  init: RequestInit = {},
  options: RequestOptions = {},
): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (init.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);
  if (options.csrf) {
    const csrf = csrfToken();
    if (csrf) headers.set("X-CSRF-Token", csrf);
  }

  const response = await fetch(`/api/v1${path}`, {
    ...init,
    headers,
    credentials: "include",
  });

  if (
    response.status === 401 &&
    options.retryUnauthorized !== false &&
    !path.startsWith("/auth/")
  ) {
    const refreshed = await refreshSession();
    if (refreshed) {
      return apiRequest<T>(path, init, { ...options, retryUnauthorized: false });
    }
  }

  if (!response.ok) {
    let problem: ApiProblem = {};
    try {
      problem = (await response.json()) as ApiProblem;
    } catch {
      problem = {};
    }
    throw new ApiError(
      problem.detail ?? `Request failed with status ${response.status}.`,
      response.status,
      problem.code,
    );
  }

  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}
