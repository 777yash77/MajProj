"use client";
import { Suspense } from "react";
import { useSearchParams } from "next/navigation";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import { useData, useAction, fields, send } from "@/lib/data";
import { Crest, Heading, Feedback, Result, Status } from "@/components/ui";
type Player = {
  displayName: string;
  publicPlayerId: string;
  bio: string;
  sportsCsv: string;
  positionsCsv: string;
  experienceBand: string;
  availabilityNote: string;
  recruitmentOpen: boolean;
  allowDirectChat: boolean;
  activeTeams: string[];
  stats?: {
    appearances: number;
    guestAppearances: number;
    wins: number;
    draws: number;
    losses: number;
  };
};
export default function Profile() {
  return (
    <Suspense>
      <PlayerView />
    </Suspense>
  );
}
function PlayerView() {
  const { user } = useAuth(),
    id = useSearchParams().get("id") || user?.userId,
    p = useData<Player>("/players/" + encodeURIComponent(id || "")),
    a = useAction();
  return (
    <>
      <Heading title="Player profile" kicker="Sports résumé">
        <Link href="/onboarding" className="btn">
          Sport preferences
        </Link>
      </Heading>
      <Feedback state={a} />
      <Result load={p}>
        {(v) => (
          <div className="split">
            <div className="stack">
              <section className="card flow">
                <div className="row">
                  <Crest name={v.displayName} />
                  <h2>{v.displayName}</h2>
                  <small>{v.publicPlayerId}</small>
                </div>
                <p>{v.bio}</p>
                <strong>Self-described</strong>
                <div className="row">
                  {[
                    v.sportsCsv,
                    v.positionsCsv,
                    v.experienceBand,
                    v.recruitmentOpen ? "Open to teams" : "",
                  ]
                    .filter(Boolean)
                    .map((t) => (
                      <Status key={t} value={t} />
                    ))}
                </div>
                {v.availabilityNote}
                <h3>Team memberships</h3>
                {v.activeTeams.join(" · ") || "No permanent teams."}
                <Link className="inline" href="/teams">
                  Browse teams →
                </Link>
              </section>
              <section className="card flow">
                <h2>Verified record</h2>
                {v.stats ? (
                  <div className="metrics">
                    {Object.entries(v.stats)
                      .filter(([k]) => k !== "winRatePct")
                      .map(([k, n]) => (
                        <div key={k}>
                          <small>
                            {k === "guestAppearances" ? "Guest appearances" : k}
                          </small>
                          <strong>{n}</strong>
                        </div>
                      ))}
                  </div>
                ) : (
                  "Stats are private."
                )}
              </section>
            </div>
            {id === user?.userId && (
              <form
                className="card flow"
                onSubmit={(e) => {
                  e.preventDefault();
                  const data = fields(e.currentTarget);
                  a.run(async () => {
                    await send(
                      "/me/profile",
                      {
                        ...data,
                        recruitmentOpen: !!data.recruitmentOpen,
                        showStatsPublic: !!data.showStatsPublic,
                        allowDirectChat: !!data.allowDirectChat,
                      },
                      "PUT",
                    );
                    p.reload();
                    return "Profile updated.";
                  });
                }}
              >
                <h2>Edit profile</h2>
                {(
                  [
                    "bio",
                    "sportsCsv",
                    "positionsCsv",
                    "availabilityNote",
                  ] as const
                ).map((k, i) => (
                  <label key={k}>
                    {["Bio", "Sports", "Positions", "Availability"][i]}
                    <input name={k} defaultValue={v[k] || ""} />
                  </label>
                ))}
                <label className="row">
                  <input
                    type="checkbox"
                    name="recruitmentOpen"
                    defaultChecked={v.recruitmentOpen}
                  />
                  Open to recruitment
                </label>
                <label className="row">
                  <input
                    type="checkbox"
                    name="allowDirectChat"
                    defaultChecked={v.allowDirectChat}
                  />
                  Allow direct chat
                </label>
                <label className="row">
                  <input
                    type="checkbox"
                    name="showStatsPublic"
                    defaultChecked={!!v.stats}
                  />
                  Show stats publicly
                </label>
                <button disabled={a.busy} className="btn lime">
                  Save profile
                </button>
              </form>
            )}
          </div>
        )}
      </Result>
    </>
  );
}
