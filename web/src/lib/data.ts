"use client";
import { useEffect, useState, useCallback } from "react";
import { apiFetch } from "./api";
import { useAuth } from "./auth";
import { plainError, plainStatus } from "./plain";
export type Load<T> = { data?: T; error?: string; reload: () => void };
export function useData<T>(path: string | null, background = false): Load<T> {
  const { user } = useAuth();
  const [version, update] = useState(0);
  const reload = useCallback(() => update((n) => n + 1), []);
  const scopeKey = JSON.stringify([user?.userId, path]);
  const key = JSON.stringify([user?.userId, path, background ? null : version]);
  const [result, set] = useState<{
    scopeKey: string;
    key: string;
    data?: T;
    error?: string;
  }>();
  useEffect(() => {
    if (!path) return;
    const controller = new AbortController();
    apiFetch<T>(path, { signal: controller.signal })
      .then((data) => {
        if (!controller.signal.aborted) set({ scopeKey, key, data });
      })
      .catch((e) => {
        if (!controller.signal.aborted)
          set((prev) => ({
            scopeKey,
            key,
            data: prev?.scopeKey === scopeKey ? prev.data : undefined,
            error: message(e),
          }));
      });
    return () => controller.abort();
  }, [path, scopeKey, key, version]);
  // Keep previous data visible while revalidating the same path to eliminate flicker.
  return { ...(scopeKey === result?.scopeKey ? { data: result.data, error: result.error } : {}), reload };
}
export type FollowEventDetail = {
  kind: "PLAYER" | "TEAM" | "CLUB";
  targetId: string;
  isFollowing: boolean;
  followsYou?: boolean;
  mutual?: boolean;
  followers?: number;
  viewerFollowingCount?: number;
};
export function emitFollowChange(detail: FollowEventDetail) {
  if (typeof window !== "undefined") {
    window.dispatchEvent(new CustomEvent<FollowEventDetail>("pg-follow", { detail }));
  }
}
export function followActionText(isFollowing?: boolean, followsYou?: boolean) {
  if (isFollowing) return "Following";
  if (followsYou) return "Follow back";
  return "Follow";
}
export const message = (e: unknown) =>
  e instanceof TypeError
    ? "Couldn’t connect to PlayGrid. Check your internet and try again."
    : e instanceof Error
      ? plainError(e.message)
      : "Couldn’t finish that right now. Please try again.";
export const send = <T = unknown>(
  path: string,
  body?: unknown,
  method = "POST",
) => apiFetch<T>(path, { method, body: JSON.stringify(body) });
export function useAction() {
  const [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [note, setNote] = useState("");
  async function run(action: () => Promise<string | void>) {
    if (busy) return;
    setBusy(true);
    setNote("");
    setError("");
    try {
      setNote((await action()) || "");
    } catch (e) {
      setError(message(e));
    } finally {
      setBusy(false);
    }
  }
  return { busy, error, note, run };
}
export function fields(form: HTMLFormElement) {
  return Object.fromEntries(new FormData(form)) as Record<string, string>;
}
export function istDay(offset = 0) {
  return new Date(Date.now() + 19800000 + 86400000 * offset)
    .toISOString()
    .slice(0, 10);
}
export function instant(day: string, time: string) {
  return new Date(day + "T" + time + ":00+05:30").toISOString();
}
export function paise(amount: string) {
  const [r, p = ""] = amount.split(".");
  return Number(r + p.padEnd(2, "0"));
}
export function label(text: string) {
  return plainStatus(text);
}
export type Named = { id: string; name: string };
export type Page<T> = { items: T[]; totalPages: number };
export type Format = Named & {
  sportId?: string;
  pilotOperational: boolean;
  code: string;
  teamSize: number | null;
  teamBased: boolean;
  supportsGoalkeeper: boolean;
};
export type Resource = Named & {
  surfaceType: string;
  basePricePerHourPaise: number;
  capacityPlayers: number;
  slotDurationMin: number;
  cancellationPolicyText: string;
  sportFormatIds: string[];
};
export type Venue = Named & {
  areaLabel: string;
  addressPublic: string;
  description: string;
  syntheticData: boolean;
  distanceKm?: number;
  resources: Resource[];
  monitoringNotice?: string;
};
export type Team = Named & {
  publicTeamId: string;
  status: string;
  captainUserId: string;
  adminUserId?: string;
  logoUrl?: string;
  tagline?: string;
  homeGround?: string;
  jerseyColor?: string;
  canManage: boolean;
  bio: string;
  sportFormatId: string;
  sportId?: string;
  sportCode?: string;
  sportName?: string;
  myRole?: string;
  recruitmentOpen: boolean;
  eloRating: number;
  permanentMemberCount: number;
  clubId?: string;
  stats: {
    playedGames: number;
    wins: number;
    draws: number;
    losses: number;
    adminLosses: number;
  };
};
export type Standing = {
  seasonId: string;
  rank: number;
  teamId: string;
  teamName: string;
  eloRating: number;
  verifiedAssignedGames: number;
  wins: number;
  draws: number;
  losses: number;
  tier: string;
  provisional: boolean;
  leaderboardScore: number;
};
export type Fixture = {
  id: string;
  fixtureRef: string;
  venueName: string;
  homeTeamName: string;
  awayTeamName: string;
  homeTeamId: string;
  awayTeamId: string;
  matchMode: string;
  startAt: string;
  status: string;
  homeScore: number;
  awayScore: number;
};
export type Challenge = {
  id: string;
  challengeRef: string;
  notes?: string;
  sportFormatId: string;
  venueName: string;
  hostTeamName: string;
  hostTeamId: string;
  matchMode: string;
  startAt: string;
  playersPerSide: number;
  opponentSharePaise: number;
  status: string;
};
export type Post = {
  photoDescription?: string;
  id: string;
  postType: string;
  authorUserId: string;
  authorName: string;
  createdAt: string;
  body: string;
  likes: number;
  comments: number;
  sportCode: string;
  audience: string;
};
export type Booking = {
  id: string;
  bookingRef: string;
  venueId: string;
  resourceId: string;
  bookingStatus: string;
  paymentSummaryStatus: string;
  startAt: string;
  endAt: string;
  bookingFlow: string;
  quotedTotalPaise: number;
  holdExpiresAt?: string;
  cancellationReason?: string;
};
export const localVenues = "/venues?lat=11.0168&lon=76.9558";
export function resolveMedia(url?: string | null): string {
  if (!url) return "";
  if (url.startsWith("/api/v1/")) {
    return (
      (process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080/api/v1").replace(
        /\/api\/v1\/?$/,
        "",
      ) + url
    );
  }
  return /^\/(?!\/)[a-zA-Z0-9_./?=&-]+$/.test(url) ? url : "";
}
