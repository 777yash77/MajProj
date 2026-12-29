"use client";
import { Suspense } from "react";
import { useSearchParams } from "next/navigation";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import { formatIst } from "@/lib/api";
import { Crest, Feedback, Heading, Result, Status } from "@/components/ui";
import { fields, send, useAction, useData } from "@/lib/data";

type ClubSummary = {
  id: string;
  publicClubId: string;
  name: string;
  description: string;
  distinctActivePlayers: number;
  aggregateRosterCapacity: number;
  planCode: string;
  teamIds: string[];
};

type ClubDetail = {
  club: ClubSummary;
  tagline: string;
  homeGround: string;
  logoUrl: string;
  teams: { id: string; publicTeamId: string; name: string; sportName: string; eloRating: number; logoUrl: string; memberCount: number }[];
  members: { userId: string; displayName: string; publicPlayerId: string; avatarUrl: string }[];
  announcements: { id: string; title: string; body: string; authorName: string; createdAt: string }[];
  matches: { id: string; fixtureRef: string; homeTeamName: string; awayTeamName: string; homeScore: number; awayScore: number; status: string; startAt: string }[];
  canManage: boolean;
  capPolicy: string;
};

export default function ClubsPage() {
  return (
    <Suspense>
      <ClubsHub />
    </Suspense>
  );
}

function ClubsHub() {
  const id = useSearchParams().get("id");
  const clubs = useData<ClubSummary[]>("/clubs");

  return (
    <>
      <Heading title="Sports Clubs" kicker="Multi-team organisations">
        <div className="row">
          <Link href="/discover" className="btn secondary">Explore</Link>
          <Link href="/teams" className="btn">Teams</Link>
        </div>
      </Heading>
      {id && <ClubView key={id} id={id} />}
      <Result load={clubs} empty="No clubs registered yet. Create one from Teams & Clubs.">
        {(items) => (
          <div className="tiles">
            {items.map((c) => (
              <Link key={c.id} href={"/clubs?id=" + c.id} className="card flow">
                <div className="row">
                  <Crest name={c.name} />
                  <div>
                    <h3>{c.name}</h3>
                    <small>{c.publicClubId} · {c.planCode}</small>
                  </div>
                </div>
                <p>{c.description || "Multi-sport club organisation."}</p>
                <small>
                  {c.teamIds.length} child teams · {c.distinctActivePlayers}/{c.aggregateRosterCapacity} distinct players
                </small>
              </Link>
            ))}
          </div>
        )}
      </Result>
    </>
  );
}

function ClubView({ id }: { id: string }) {
  const { user } = useAuth();
  const detail = useData<ClubDetail>("/clubs/" + encodeURIComponent(id) + "/details");
  const a = useAction();

  return (
    <Result load={detail}>
      {(d) => (
        <section className="card stack">
          <div className="between">
            <div className="row">
              <Crest name={d.club.name} src={d.logoUrl} size={64} />
              <div>
                <h2>{d.club.name}</h2>
                <small>{d.club.publicClubId}{d.homeGround ? ` · ${d.homeGround}` : ""}</small>
                {d.tagline && <p>{d.tagline}</p>}
              </div>
            </div>
            <span className="rolePill">
              {d.club.distinctActivePlayers}/{d.club.aggregateRosterCapacity} distinct players
            </span>
          </div>
          <p className="formatBanner">{d.capPolicy}</p>
          <Feedback state={a} />
          <div className="split">
            <div className="flow">
              <h3>Club teams ({d.teams.length})</h3>
              {d.teams.map((t) => (
                <Link key={t.id} href={"/teams?id=" + t.id} className="between item">
                  <span className="row">
                    <Crest name={t.name} src={t.logoUrl} size={34} />
                    <strong>{t.name}</strong>
                    <small>{t.sportName}</small>
                  </span>
                  <small>{t.memberCount} players · {t.eloRating} Elo</small>
                </Link>
              ))}
              <h3>Combined match history</h3>
              {d.matches.length === 0 ? (
                <small>No club fixtures yet.</small>
              ) : (
                d.matches.map((m) => (
                  <Link key={m.id} href={"/matches?id=" + m.id} className="between item">
                    <span>{m.homeTeamName} {m.status === "VERIFIED" ? `${m.homeScore}–${m.awayScore}` : "vs"} {m.awayTeamName}</span>
                    <Status value={m.status} />
                  </Link>
                ))
              )}
              <h3>Club members ({d.members.length} distinct)</h3>
              <div className="row">
                {d.members.map((m) => (
                  <Link key={m.userId} href={"/profile?id=" + m.userId} className="btn secondary">
                    <Crest name={m.displayName} src={m.avatarUrl} size={24} />
                    {m.displayName}
                  </Link>
                ))}
              </div>
            </div>
            <div className="flow">
              <h3>Shared announcements</h3>
              {d.announcements.length === 0 ? (
                <small>No club announcements yet.</small>
              ) : (
                d.announcements.map((ann) => (
                  <article key={ann.id} className="inset compact">
                    <strong>{ann.title}</strong>
                    <p>{ann.body}</p>
                    <small>{ann.authorName} · {formatIst(ann.createdAt)}</small>
                  </article>
                ))
              )}
              {user && d.canManage && (
                <form
                  className="inset flow"
                  onSubmit={(e) => {
                    e.preventDefault();
                    const v = fields(e.currentTarget);
                    const form = e.currentTarget;
                    a.run(async () => {
                      await send(`/clubs/${id}/announcements`, { title: v.title, body: v.body });
                      form.reset();
                      detail.reload();
                      return "Announcement posted to club.";
                    });
                  }}
                >
                  <strong>Post club announcement</strong>
                  <input name="title" required placeholder="Headline" maxLength={140} />
                  <textarea name="body" required rows={2} placeholder="Message for all club members…" />
                  <button className="btn lime" disabled={a.busy}>Publish</button>
                </form>
              )}
            </div>
          </div>
        </section>
      )}
    </Result>
  );
}
