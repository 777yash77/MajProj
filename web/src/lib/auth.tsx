"use client";

import React, { createContext, useContext, useEffect, useState } from "react";
import { ApiError, apiFetch, getAccessToken, setAccessToken } from "./api";

export interface AuthUser {
  userId: string;
  publicPlayerId: string;
  email: string;
  displayName: string;
  roles: string[];
}

interface AuthContextValue {
  user: AuthUser | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<AuthUser>;
  register: (payload: {
    email: string;
    password: string;
    displayName: string;
    adultConfirmed: boolean;
    registerAsVenueOwner: boolean;
  }) => Promise<AuthUser>;
  logout: () => Promise<void>;
  hasRole: (role: string) => boolean;
}

const AuthContext = createContext<AuthContextValue>({
  user: null,
  loading: true,
  login: async () => {
    throw new Error("Not ready");
  },
  register: async () => {
    throw new Error("Not ready");
  },
  logout: async () => {},
  hasRole: () => false,
});

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const token = getAccessToken();
    if (!token) {
      setLoading(false);
      return;
    }
    const controller = new AbortController();
    apiFetch<AuthUser>("/me", { signal: controller.signal })
      .then((u) => {
        if (!controller.signal.aborted) setUser(u);
      })
      .catch((e) => {
        if (
          !controller.signal.aborted &&
          e instanceof ApiError &&
          e.status === 401
        )
          setAccessToken(null);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, []);

  const login = async (email: string, password: string) => {
    const data = await apiFetch<{ accessToken: string; user: AuthUser }>(
      "/auth/login",
      {
        method: "POST",
        body: JSON.stringify({ email, password, clientType: "WEB" }),
      },
    );
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  };

  const register = async (payload: {
    email: string;
    password: string;
    displayName: string;
    adultConfirmed: boolean;
    registerAsVenueOwner: boolean;
  }) => {
    const data = await apiFetch<{ accessToken: string; user: AuthUser }>(
      "/auth/register",
      {
        method: "POST",
        body: JSON.stringify({ ...payload, clientType: "WEB" }),
      },
    );
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  };

  const logout = async () => {
    try {
      await apiFetch("/auth/logout", {
        method: "POST",
        body: JSON.stringify({ clientType: "WEB" }),
      });
    } catch {
      // clear local state regardless
    }
    setAccessToken(null);
    setUser(null);
  };

  const hasRole = (role: string) => !!user?.roles?.includes(role);

  return (
    <AuthContext.Provider
      value={{ user, loading, login, register, logout, hasRole }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
