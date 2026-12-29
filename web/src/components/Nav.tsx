"use client";
import Link from "next/link";
import { useRouter, usePathname } from "next/navigation";
import { useRef, useState, useEffect } from "react";
import { useAuth } from "@/lib/auth";
import { Icon, Empty } from "./ui";

// PlayGrid 3.0 simplified 5 primary destinations: Home, Explore, Play, Messages, Profile.
const primary: [string, string, string[]][] = [
  ["/", "Home", ["/", "/community"]],
  ["/discover", "Explore", ["/discover", "/find", "/teams", "/clubs", "/standings"]],
  ["/play", "Play", ["/play", "/contracts", "/challenges", "/matches", "/bookings", "/courts"]],
  ["/messages", "Messages", ["/messages"]],
  ["/profile", "Profile", ["/profile", "/onboarding", "/notifications", "/rewards"]],
];

const extra = [
  ["/rewards", "Rewards & Coins"],
  ["/contracts", "Open Contracts"],
  ["/challenges", "Open Challenges"],
  ["/teams", "Teams"],
  ["/clubs", "Clubs"],
  ["/find", "Find Players & Teams"],
  ["/community", "Community Feed"],
  ["/matches", "Matches & Check-In"],
  ["/courts", "Court Sports (1v1 / 2v2)"],
  ["/bookings", "Bookings & Payments"],
  ["/standings", "Rankings"],
  ["/notifications", "Notifications"],
  ["/onboarding", "Sport Preferences"],
];

const PUBLIC_PATHS = [
  "/",
  "/discover",
  "/play",
  "/contracts",
  "/challenges",
  "/teams",
  "/clubs",
  "/standings",
  "/login",
  "/community",
];

export function Workspace({ children }: { children: React.ReactNode }) {
  const { user, loading } = useAuth();
  const path = usePathname();
  if (loading && ["/teams", "/community", "/contracts", "/discover"].includes(path)) {
    return (
      <div className="skeleton" role="status">
        Loading account…
      </div>
    );
  }
  if (!PUBLIC_PATHS.includes(path)) {
    if (loading) {
      return (
        <div className="skeleton" role="status">
          Checking session…
        </div>
      );
    }
    if (!user) {
      return (
        <Empty>
          <h1>Sign in to continue</h1>
          <p className="muted">Access your messages, profile, matches, and bookings.</p>
          <Link href="/login" className="btn lime">
            Sign in
          </Link>
        </Empty>
      );
    }
  }
  return (
    <div key={path === "/login" ? "login" : user?.userId} className="stack">
      {children}
    </div>
  );
}

export function Nav() {
  const { user, logout, hasRole } = useAuth();
  const path = usePathname();
  const router = useRouter();
  const dialog = useRef<HTMLDialogElement>(null);
  const [dark, setDark] = useState(false);
  useEffect(() => {
    const saved = localStorage.getItem("pg-theme");
    if (saved) {
      document.documentElement.dataset.theme = saved;
      setDark(saved === "dark");
    } else if (window.matchMedia?.("(prefers-color-scheme: dark)").matches) {
      document.documentElement.dataset.theme = "dark";
      setDark(true);
    }
  }, []);

  const owner =
    hasRole("VENUE_OWNER") ||
    hasRole("VENUE_STAFF") ||
    hasRole("VENUE_SECURITY");
  const links = [
    ...primary.map(([url, label]) => [url, label]),
    ...extra,
    ...(owner ? [["/owner", "Venue Operations"]] : []),
    ...(hasRole("VENUE_OWNER") || hasRole("VENUE_SECURITY")
      ? [["/owner/monitoring", "VenueGuard"]]
      : []),
    ...(hasRole("PLATFORM_ADMIN") || hasRole("MODERATOR")
      ? [["/admin", "Platform Admin"]]
      : []),
  ];

  function isActive(url: string) {
    const group = primary.find(([p]) => p === url);
    if (group) return group[2].includes(path);
    return path === url;
  }

  function link([url, title]: string[]) {
    return (
      <Link
        key={url}
        prefetch={false}
        href={url}
        aria-current={isActive(url) ? "page" : undefined}
        onClick={() => dialog.current?.close()}
      >
        {title}
      </Link>
    );
  }

  const menu = () => dialog.current?.showModal();

  return (
    <>
      <header className="top">
        <div className="wrap between">
          <Link className="logo" href="/">
            <svg viewBox="0 0 38 30" fill="currentColor" width="37" aria-hidden>
              <path d="M9 2h17q14 0 8 12-3 7-14 7h-4l2-7h6q4 0 3-5H7zM6 13h8L9 28H1z" />
            </svg>
            PlayGrid
          </Link>
          <nav aria-label="Primary">{primary.map(([u, l]) => link([u, l]))}</nav>
          <div className="row tools">
            <span className="row place">
              <Icon name="pin" size={16} />
              Coimbatore
            </span>
            <button
              aria-label={dark ? "Light theme" : "Dark theme"}
              className="icon"
              onClick={() => {
                const next = dark ? "light" : "dark";
                document.documentElement.dataset.theme = next;
                setDark(!dark);
                localStorage.setItem("pg-theme", next);
              }}
            >
              <Icon name={dark ? "sun" : "moon"} />
            </button>
            {user ? (
              <Link
                href="/notifications"
                className="icon"
                aria-label="Notifications"
              >
                <Icon name="bell" />
              </Link>
            ) : (
              <Link prefetch={false} href="/login" className="btn lime">
                Sign in
              </Link>
            )}
            <button className="icon" aria-label="Open menu" onClick={menu}>
              <Icon name="menu" />
            </button>
          </div>
        </div>
      </header>
      <nav className="dock" aria-label="Quick navigation">
        {(
          [
            ["/", "Home", "home"],
            ["/discover", "Explore", "explore"],
            ["/play", "Play", "bolt"],
            ["/messages", "Messages", "message"],
            ["/profile", "Profile", "people"],
          ] as const
        ).map(([url, title, icon]) => {
          const active = isActive(url);
          return (
            <Link
              key={url}
              href={url}
              prefetch={false}
              aria-current={active ? "page" : undefined}
            >
              <Icon name={icon} filled={active} />
              {title}
            </Link>
          );
        })}
      </nav>
      <dialog
        ref={dialog}
        aria-label="All destinations"
        onClick={(e) => {
          if (e.target === dialog.current) dialog.current.close();
        }}
      >
        <div className="pad stack">
          <div className="between">
            <strong>{user?.displayName || "PlayGrid"}</strong>
            <button
              className="icon"
              aria-label="Close menu"
              onClick={() => dialog.current?.close()}
            >
              <Icon name="close" />
            </button>
          </div>
          <nav className="menu">{links.map(link)}</nav>
          {user && (
            <button
              className="btn secondary"
              onClick={async () => {
                dialog.current?.close();
                await logout();
                router.replace("/login");
              }}
            >
              Sign out
            </button>
          )}
        </div>
      </dialog>
    </>
  );
}
