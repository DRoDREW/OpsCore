"use client";

import { apiRequest, restoreSession, setAccessToken } from "@/lib/api";
import type { AuthSession } from "@/lib/types";
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import type { ReactNode } from "react";

type SessionUser = Pick<AuthSession, "userId" | "email">;

type AuthContextValue = {
  user: SessionUser | null;
  status: "checking" | "authenticated" | "anonymous" | "error";
  error: string | null;
  signIn: (email: string, password: string) => Promise<void>;
  acceptInvitation: (token: string, fullName: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
  retryRestore: () => Promise<void>;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: Readonly<{ children: ReactNode }>) {
  const [user, setUser] = useState<SessionUser | null>(null);
  const [status, setStatus] = useState<AuthContextValue["status"]>("checking");
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    void restoreSession()
      .then((session) => {
        if (!active) return;
        if (session) {
          setUser({ userId: session.userId, email: session.email });
          setStatus("authenticated");
        } else {
          setUser(null);
          setStatus("anonymous");
        }
      })
      .catch((cause: unknown) => {
        if (!active) return;
        setUser(null);
        setStatus("error");
        setError(cause instanceof Error ? cause.message : "Sesi belum dapat diperiksa. Periksa koneksi lalu coba lagi.");
      });
    return () => { active = false; };
  }, []);

  const retryRestore = useCallback(async () => {
    setStatus("checking");
    setError(null);
    try {
      const session = await restoreSession();
      if (session) {
        setUser({ userId: session.userId, email: session.email });
        setStatus("authenticated");
      } else {
        setUser(null);
        setStatus("anonymous");
      }
    } catch (cause) {
      setUser(null);
      setStatus("error");
      setError(cause instanceof Error ? cause.message : "Sesi belum dapat diperiksa. Periksa koneksi lalu coba lagi.");
    }
  }, []);

  const signIn = useCallback(async (email: string, password: string) => {
    const session = await apiRequest<AuthSession>(
      "/auth/login",
      { method: "POST", body: JSON.stringify({ email, password }) },
      { retryUnauthorized: false },
    );
    setAccessToken(session.accessToken);
    setUser({ userId: session.userId, email: session.email });
    setStatus("authenticated");
  }, []);

  const acceptInvitation = useCallback(async (token: string, fullName: string, password: string) => {
    const session = await apiRequest<AuthSession>(
      "/auth/invitations/accept",
      { method: "POST", body: JSON.stringify({ token, fullName, password }) },
      { retryUnauthorized: false },
    );
    setAccessToken(session.accessToken);
    setUser({ userId: session.userId, email: session.email });
    setStatus("authenticated");
  }, []);

  const signOut = useCallback(async () => {
    try {
      await apiRequest<void>(
        "/auth/logout",
        { method: "POST" },
        { retryUnauthorized: false, csrf: true },
      );
    } finally {
      setAccessToken(null);
      setUser(null);
      setStatus("anonymous");
    }
  }, []);

  const value = useMemo(
    () => ({ user, status, error, signIn, acceptInvitation, signOut, retryRestore }),
    [user, status, error, signIn, acceptInvitation, signOut, retryRestore],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used within AuthProvider.");
  return context;
}
