"use client";
import Link from "next/link";
import { useRouter, usePathname } from "next/navigation";
import { useRef, useState, useEffect } from "react";
import { useAuth } from "@/lib/auth";
import { Icon, Empty } from "./ui";
const primary = [
  ["/", "Home"],
  ["/discover", "Venues"],
  ["/play", "Play Now"],
  ["/community", "Community"],
  ["/messages", "Messages"],
];
const extra = [
  ["/teams", "My Teams"],
  ["/standings", "Rankings"],
  ["/courts", "Court games"],
  ["/find", "Find teams"],
  ["/onboarding", "Preferences"],
  ["/challenges", "Challenges"],
  ["/matches", "My Matches"],
  ["/bookings", "Bookings"],
  ["/notifications", "Notifications"],
  ["/profile", "Player profile"],
];
export function Workspace({ children }: { children: React.ReactNode }) {
  const { user, loading } = useAuth(),
    path = usePathname();
  if (loading && ["/teams", "/community"].includes(path))
    return (
      <div className="skeleton" role="status">
        Loading account…
      </div>
    );
  if (
    !primary.some(([url]) => url === path && url !== "/messages") &&
    !["/login", "/play", "/challenges", "/teams", "/standings"].includes(path)
  ) {
    if (loading)
      return (
        <div className="skeleton" role="status">
          Checking session…
        </div>
      );
    if (!user)
      return (
        <Empty>
          <h1>Sign in to continue</h1>
          <Link href="/login" className="btn">
            Sign in
          </Link>
        </Empty>
      );
  }
  return (
    <div key={path === "/login" ? "login" : user?.userId} className="stack">
      {children}
    </div>
  );
}
export function Nav() {
  const { user, logout, hasRole } = useAuth(),
    path = usePathname(),
    router = useRouter();
  const dialog = useRef<HTMLDialogElement>(null);
  const [dark, setDark] = useState(false);
  useEffect(() => {
    setDark(document.documentElement.dataset.theme === "dark");
  }, []);
  const owner =
    hasRole("VENUE_OWNER") ||
    hasRole("VENUE_STAFF") ||
    hasRole("VENUE_SECURITY");
  const links = [
    ...primary,
    ...extra,
    ...(owner ? [["/owner", "Operations"]] : []),
    ...(hasRole("VENUE_OWNER") || hasRole("VENUE_SECURITY")
      ? [["/owner/monitoring", "VenueGuard"]]
      : []),
    ...(hasRole("PLATFORM_ADMIN") || hasRole("MODERATOR")
      ? [["/admin", "Administration"]]
      : []),
  ];
  function link([url, title]: string[]) {
    return (
      <Link
        key={url}
        prefetch={false}
        href={url}
        aria-current={path === url ? "page" : undefined}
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
          <nav aria-label="Primary">{primary.map(link)}</nav>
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
            ["/discover", "Venues", "pitch"],
            ["/play", "Play Now", "bolt"],
            ["/messages", "Messages", "chat"],
          ] as const
        ).map(([url, title, icon]) => (
          <Link
            key={url}
            href={url}
            prefetch={false}
            aria-current={path === url ? "page" : undefined}
          >
            <Icon name={icon} />
            {title}
          </Link>
        ))}
        <button onClick={menu}>
          <Icon name="menu" />
          More
        </button>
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
