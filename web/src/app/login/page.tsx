"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { apiFetch } from "@/lib/api";
import { useAuth } from "@/lib/auth";

export default function LoginPage() {
  const router = useRouter();
  const { login, register } = useAuth();
  const [mode, setMode] = useState<"login" | "register">("login");
  const [demo, selectDemo] = useState(false);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [adultConfirmed, setAdultConfirmed] = useState(false);
  const [asOwner, setAsOwner] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setBusy(true);
    try {
      const u =
        mode === "login"
          ? await login(email, password)
          : await register({
              email,
              password,
              displayName,
              adultConfirmed,
              registerAsVenueOwner: asOwner,
            });
      if (mode === "register") {
        router.replace("/onboarding");
        return;
      }
      const prefs = await apiFetch<{ completed: boolean; revision: number }>(
        "/me/preferences",
      );
      if (!prefs.completed && (prefs.revision > 0 || !demo))
        router.replace("/onboarding");
      else if (u.roles.includes("VENUE_SECURITY"))
        router.replace("/owner/monitoring");
      else if (
        u.roles.includes("VENUE_OWNER") ||
        u.roles.includes("VENUE_STAFF")
      )
        router.replace("/owner");
      else if (u.roles.includes("PLATFORM_ADMIN")) router.replace("/admin");
      else if (
        new URLSearchParams(window.location.search).get("next") === "play"
      )
        router.replace("/play");
      else router.replace(prefs.completed ? "/" : "/discover");
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Authentication failed");
    } finally {
      setBusy(false);
    }
  };

  const quickFill = (demoEmail: string) => {
    setMode("login");
    selectDemo(true);
    setEmail(demoEmail);
    setPassword("PlayGrid@Dev2026");
  };

  return (
    <div className="wizard stack">
      <div className="strip">
        <img src="/football760.webp" alt="" />
        <span className="overline">PlayGrid · Coimbatore</span>
        <h1>{mode === "login" ? "Welcome back" : "Join the game"}</h1>
      </div>
      <div className="card flow">
        <div className="flex gap-2">
          <button
            type="button"
            className={`btn ${mode === "login" ? "" : "btn-secondary"}`}
            onClick={() => setMode("login")}
          >
            Sign in
          </button>
          <button
            type="button"
            className={`btn ${mode === "register" ? "" : "btn-secondary"}`}
            onClick={() => setMode("register")}
          >
            Register
          </button>
        </div>

        {error && (
          <div
            role="alert"
            className="rounded border border-red-400 bg-red-50 p-2 text-sm text-red-800"
          >
            {error}
          </div>
        )}
        <form onSubmit={submit} className="space-y-3">
          {mode === "register" && (
            <div>
              <label
                className="mb-1 block text-sm font-medium"
                htmlFor="displayName"
              >
                Display Name
              </label>
              <input
                id="displayName"
                className="input"
                required
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
              />
            </div>
          )}
          <div>
            <label className="mb-1 block text-sm font-medium" htmlFor="email">
              Email
            </label>
            <input
              id="email"
              type="email"
              className="input"
              required
              value={email}
              onChange={(e) => {
                selectDemo(false);
                setEmail(e.target.value);
              }}
            />
          </div>
          <div>
            <label
              className="mb-1 block text-sm font-medium"
              htmlFor="password"
            >
              Password
            </label>
            <input
              id="password"
              type="password"
              className="input"
              minLength={8}
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>
          {mode === "register" && (
            <>
              <label className="flex items-center gap-2 text-sm">
                <input
                  type="checkbox"
                  checked={adultConfirmed}
                  onChange={(e) => setAdultConfirmed(e.target.checked)}
                />
                I confirm I am an adult (18+). No minors in pilot.
              </label>
              <label className="flex items-center gap-2 text-sm">
                <input
                  type="checkbox"
                  checked={asOwner}
                  onChange={(e) => setAsOwner(e.target.checked)}
                />
                Also register as Venue Owner (admin approval required before
                listings go live)
              </label>
            </>
          )}
          <button type="submit" disabled={busy} className="btn w-full">
            {busy
              ? "Please wait..."
              : mode === "login"
                ? "Sign in"
                : "Create Account"}
          </button>
        </form>
      </div>

      <details className="card text-sm">
        <summary>Local demo accounts</summary>
        <p>Fictional accounts · Available only with local demo data</p>
        <p className="text-slate-600">
          Password: <code>PlayGrid@Dev2026</code>
        </p>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => quickFill("captain.a@playgrid.local")}
          >
            Captain A
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => quickFill("captain.b@playgrid.local")}
          >
            Captain B
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => quickFill("solo@playgrid.local")}
          >
            Solo Player
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => quickFill("owner.cbe@playgrid.local")}
          >
            Owner CBE
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => quickFill("owner.pollachi@playgrid.local")}
          >
            Owner Pollachi
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => quickFill("staff.cbe@playgrid.local")}
          >
            Desk Staff
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => quickFill("admin@playgrid.local")}
          >
            Admin
          </button>
        </div>
      </details>
    </div>
  );
}
