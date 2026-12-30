"use client";
import { useState } from "react";
import {
  Preferences,
  District,
  TeamPick,
  route,
  goals,
  goalActions,
  formatTeamDistance,
  court,
  codes,
} from "@/lib/sports";
import { Format, label } from "@/lib/data";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import {
  Challenge,
  Fixture,
  Post,
  Standing,
  Venue,
  localVenues,
  useData,
} from "@/lib/data";
import { formatInr, formatIst } from "@/lib/api";
import { Board, Score, VenueCard } from "@/components/Sports";
import { Crest, Empty, Icon, Result, Section, Status, Tier } from "@/components/ui";
export default function Home() {
  const { user } = useAuth(),
    prefs = useData<Preferences>(user ? "/me/preferences" : null),
    districts = useData<District[]>(user ? "/districts" : null),
    formats = useData<Format[]>(user ? "/sports/formats" : null);
  const [selected, change] = useState(""),
    preferences = prefs.data,
    active = preferences?.completed
      ? preferences.sports.find((s) => s.code === selected) ||
        preferences.sports[0]
      : null,
    d = districts.data?.find((t) => t.id === preferences?.districtId);
  const relevant =
    formats.data?.filter(
      (f) =>
        active &&
        f.code.startsWith(active.code) &&
        (!active.mode || f.code.endsWith(active.mode)),
    ) || [];
  const venues = useData<Venue[]>(
    d && active
      ? "/venues?lat=" +
          d.centerLat +
          "&lon=" +
          d.centerLon +
          "&radiusKm=" +
          (active.radiusKm || preferences?.radiusKm) +
          (relevant.length === 1 ? "&sportFormatId=" + relevant[0].id : "")
      : localVenues,
  );
  const recommended = useData<TeamPick[]>(
      active && !court(active.code)
        ? "/discovery/teams?open=true&sport=" + active.code
        : null,
    ),
    opponents = useData<{ userId: string; name: string; distanceKm: number }[]>(
      active && court(active.code)
        ? "/courts/players?sport=" + active.code
        : null,
    );
  const board = useData<Standing[]>("/standings"),
    games = useData<Fixture[]>(user ? "/fixtures" : null),
    challenges = useData<Challenge[]>("/challenges?status=OPEN" + (d ? "&districtId="+d.id : "") + (active && relevant.length===1 ? "&sportFormatId="+relevant[0].id : "")),
    feed = useData<Post[]>("/posts?audience=DISTRICT"),
    alerts = useData<{ title: string; simulated: boolean }[]>(
      user ? "/notifications?unreadOnly=true&limit=1" : null,
    );
  return (
    <>
      <section className="hero flow">
        <picture>
          <source media="(max-width:760px)" srcSet="/football760.webp" />
          <img
            src="/football1500.webp"
            width="1500"
            height="600"
            fetchPriority="high"
            alt=""
          />
        </picture>
        <div className="overline">
          {user ? "Welcome, " + user.displayName : "Coimbatore · Local sports"}
        </div>
        <h1>
          Your city.
          <br />
          <em>Your game.</em>
        </h1>
        <p>Find a match, book a turf and take on local teams.</p>
        <div className="row">
          <Link
            prefetch={false}
            className="btn lime"
            href={
              active
                ? (court(active.code) ? "/courts" : "/play") +
                  "?sport=" +
                  active.code
                : "/play"
            }
          >
            <Icon name="bolt" />
            Play Now
          </Link>
          <Link
            prefetch={false}
            className="btn ghost"
            href={active ? "/discover?sport=" + active.code : "/discover"}
          >
            Find venues <Icon name="arrow" />
          </Link>
        </div>
      </section>
      {!active && (
        <section className="sportsRail" aria-label="Explore sports">
          {codes.map((code) => (
            <Link
              key={code}
              href={(court(code) ? "/courts" : "/play") + "?sport=" + code}
              prefetch={false}
            >
              <picture>
                <source media="(max-width: 480px)" srcSet={"/" + code + "-small.webp"} />
                <img
                  alt=""
                  loading="lazy"
                  fetchPriority="low"
                  sizes="(max-width: 760px) 31vw, (max-width: 1024px) 30vw, 180px"
                  srcSet={"/" + code + "-small.webp 192w, /" + code + ".webp 384w"}
                  src={"/" + code + "-small.webp"}
                  width="384"
                  height="384"
                />
              </picture>
              <span>
                <Icon name={code} size={17} />
                {label(code)}
              </span>
            </Link>
          ))}
        </section>
      )}
      {active && preferences ? (
        <section className="card pgHubCard" aria-label={court(active.code) ? "Court players nearby" : "Recruiting teams"}>
          <div className="pgHubTop">
            <div className="pgSportTabs" role="tablist" aria-label="Preferred sports">
              {preferences.sports.map((s) => (
                <button
                  key={s.code}
                  type="button"
                  role="tab"
                  className="pgSportTab"
                  aria-selected={active.code === s.code}
                  onClick={() => change(s.code)}
                >
                  <Icon name={s.code} size={16} />
                  <span>{label(s.code)}</span>
                </button>
              ))}
            </div>
            <Link prefetch={false} href="/onboarding" className="pgHubPrefsLink">
              <Icon name="settings" size={14} /> Edit preferences
            </Link>
          </div>

          <div className="pgHubHeader">
            <div>
              <h2 className="pgHubTitle">
                {court(active.code)
                  ? `${label(active.code)} players nearby`
                  : `Recruiting ${label(active.code)} teams`}
              </h2>
              <div className="pgHubMeta">
                <span className="row" style={{ gap: 4 }}>
                  <Icon name="pin" size={14} />
                  {d?.name || "Your district"} · Within{" "}
                  {active.radiusKm || preferences.radiusKm} km
                </span>
                {active.goal && (
                  <span className="pgHubGoalPill">{goals[active.goal]}</span>
                )}
              </div>
            </div>
            <Link prefetch={false} className="btn secondary" href={route(active)}>
              {active.goal ? goalActions[active.goal] : "Explore"}{" "}
              <Icon name="arrow" size={15} />
            </Link>
          </div>

          {court(active.code) ? (
            <Result
              load={opponents}
              empty={
                <div className="pgEmptyAction">
                  <Icon name="users" size={24} />
                  <strong>No compatible {label(active.code)} players yet</strong>
                  <small className="muted">
                    Publish a court invitation so nearby players can join your session.
                  </small>
                  <Link
                    prefetch={false}
                    href={"/courts?sport=" + active.code}
                    className="btn lime"
                  >
                    Post court invite
                  </Link>
                </div>
              }
            >
              {(items) => (
                <div className="pgRecruitGrid">
                  {items.slice(0, 6).map((o) => (
                    <Link
                      prefetch={false}
                      key={o.userId}
                      href={"/courts?sport=" + active.code}
                      className="pgRecruitCard"
                    >
                      <div className="pgRecruitHead">
                        <div className="pgMemberMain">
                          <Crest name={o.name} size={40} />
                          <div style={{ minWidth: 0 }}>
                            <strong>{o.name}</strong>
                            <small className="pgRecruitSub">
                              {formatTeamDistance(o.distanceKm)}
                            </small>
                          </div>
                        </div>
                        <span className="pgRecruitBadge">Open</span>
                      </div>
                      <div className="pgRecruitFoot">
                        <span className="muted">{label(active.code)} partner</span>
                        <span className="pgRecruitCta">
                          Invite <Icon name="arrow" size={14} />
                        </span>
                      </div>
                    </Link>
                  ))}
                </div>
              )}
            </Result>
          ) : (
            <Result
              load={recommended}
              empty={
                <div className="pgEmptyAction">
                  <Icon name="users" size={24} />
                  <strong>No recruiting {label(active.code)} teams nearby</strong>
                  <small className="muted">
                    Expand your radius in preferences or explore all local squads.
                  </small>
                  <div className="row" style={{ gap: 8 }}>
                    <Link prefetch={false} href={"/find?sport=" + active.code} className="btn secondary">
                      Browse all teams
                    </Link>
                    <Link prefetch={false} href="/onboarding" className="btn lime">
                      Adjust radius
                    </Link>
                  </div>
                </div>
              }
            >
              {(items) => (
                <div className="pgRecruitGrid">
                  {items.slice(0, 6).map((t) => {
                    const positions = t.recruiting?.positions?.trim();
                    const schedule = t.recruiting?.schedule?.trim();
                    const exp = t.recruiting?.experience?.trim();
                    return (
                      <Link
                        prefetch={false}
                        key={t.id}
                        href={"/teams?id=" + t.id}
                        className="pgRecruitCard"
                      >
                        <div className="pgRecruitHead">
                          <div className="pgMemberMain">
                            <Crest name={t.name} size={42} />
                            <div style={{ minWidth: 0 }}>
                              <strong>{t.name}</strong>
                              <small className="pgRecruitSub">
                                {t.location} · {formatTeamDistance(t.distanceKm)}
                              </small>
                            </div>
                          </div>
                          {t.tier ? (
                            <Tier tier={t.tier} />
                          ) : (
                            <span className="pgRecruitElo">{t.eloRating} Elo</span>
                          )}
                        </div>
                        <div className="pgRecruitTags">
                          <span className="pgRecruitBadge">Recruiting</span>
                          {positions && (
                            <span className="pgRecruitChip">{positions}</span>
                          )}
                          {schedule && (
                            <span className="pgRecruitChip">{schedule}</span>
                          )}
                          {exp && (
                            <span className="pgRecruitChip">{label(exp)}</span>
                          )}
                        </div>
                        <div className="pgRecruitFoot">
                          <span className="muted pgRecruitCaptain">
                            Captain {t.captain}
                          </span>
                          <span className="pgRecruitCta">
                            View team <Icon name="arrow" size={14} />
                          </span>
                        </div>
                      </Link>
                    );
                  })}
                </div>
              )}
            </Result>
          )}
        </section>
      ) : (
        user && (
          <Link prefetch={false} href="/onboarding" className="btn">
            Personalise your sports →
          </Link>
        )
      )}
      {alerts.data?.[0] && (
        <Link prefetch={false} className="notice row" href="/notifications">
          <Icon name="bell" />
          {alerts.data[0].simulated && "Simulation · "}
          {alerts.data[0].title}
          <Icon name="arrow" />
        </Link>
      )}
      <div className="split">
        <div className="stack">
          {user && (
            <div className="flow">
              <Section title="Upcoming matches" href="/matches" />
              <Result load={games} empty="No fixtures scheduled yet.">
                {(items) => {
                  const next = items
                    .filter((i) => !["VERIFIED","EXPIRED","CANCELLED","ABANDONED"].includes(i.status) && Date.parse(i.startAt) > Date.now())
                    .sort((a, b) => a.startAt.localeCompare(b.startAt))[0];
                  return next ? (
                    <Link href={"/matches?id="+next.id} className="card flow">
                      <Score f={next} /><strong className="inline">Open match →</strong>
                    </Link>
                  ) : (
                    <Empty>No upcoming fixtures.</Empty>
                  );
                }}
              </Result>
            </div>
          )}
          <section className="flow nearby">
            <Section
              title="Nearby venues"
              href={active ? "/discover?sport=" + active.code : "/discover"}
            />
            <Result
              load={{
                ...venues,
                data: venues.data?.filter(
                  (v) =>
                    !active ||
                    v.resources.some((r) =>
                      relevant.some((f) => r.sportFormatIds.includes(f.id)),
                    ),
                ),
              }}
              empty="No approved venues in this area."
            >
              {(list) => (
                <div className="two">
                  {list.slice(0, 2).map((v) => (
                    <VenueCard key={v.id} venue={v} />
                  ))}
                </div>
              )}
            </Result>
            <small>
              Distances from {active ? d?.name : "central Coimbatore"} ·
              Illustrated demo venues
            </small>
          </section>
          <section className="card flow">
            <div className="between">
              <div className="row">
                <Icon name="contract" size={22} />
                <div>
                  <h3>Open Contracts</h3>
                  <small>Single matches, 5-match series &amp; shared turf splits.</small>
                </div>
              </div>
              <Link prefetch={false} href="/contracts" className="btn secondary">
                Browse <Icon name="arrow" size={16} />
              </Link>
            </div>
          </section>
          <section className="flow">
            <Section title="Open challenges" href="/challenges" />
            <Result
              load={{
                ...challenges,
                data: challenges.data?.filter(
                  (c) =>
                    !active || relevant.some((f) => f.id === c.sportFormatId),
                ),
              }}
              empty={
                <>
                  <Icon name="pitch" size={30} />
                  No open challenges yet.
                  <Link prefetch={false} href="/discover" className="inline">
                    Book a turf to host a match <Icon name="arrow" />
                  </Link>
                </>
              }
            >
              {(items) =>
                items.some((c) => c.status === "OPEN") ? (
                  items
                    .filter((c) => c.status === "OPEN")
                    .slice(0, 3)
                    .map((c) => (
                      <Link
                        prefetch={false}
                        href="/challenges"
                        key={c.id}
                        className="card between"
                      >
                        <strong>{c.hostTeamName}</strong>
                        {formatIst(c.startAt)} ·{" "}
                        {formatInr(c.opponentSharePaise)} per team
                      </Link>
                    ))
                ) : (
                  <Empty>No open challenges.</Empty>
                )
              }
            </Result>
          </section>
        </div>
        <aside className="stack">
          <section className="flow leaders">
            <Section title="Top teams" href="/teams" action="Explore teams" />
            <Result load={board} empty="No standings published yet.">
              {(rows) => <Board rows={rows.slice(0, 3)} />}
            </Result>
          </section>
          <section className="flow">
            <Section title="Community" href="/community" />
            <Result load={feed} empty="No district updates yet.">
              {(posts) =>
                posts.slice(0, 2).map((p) => (
                  <Link
                    prefetch={false}
                    className="card compact"
                    key={p.id}
                    href="/community"
                  >
                    <div className="between">
                      <strong>{p.authorName}</strong>
                      <Status value={p.postType} />
                    </div>
                    <p>{p.body}</p>
                    <small>{formatIst(p.createdAt)}</small>
                  </Link>
                ))
              }
            </Result>
          </section>
        </aside>
      </div>
    </>
  );
}
