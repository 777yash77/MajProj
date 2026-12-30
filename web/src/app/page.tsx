"use client";
import { useState } from "react";
import { Preferences, District, route, goals, court } from "@/lib/sports";
import { codes } from "@/lib/sports";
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
import { Empty, Icon, Result, Section, Status } from "@/components/ui";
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
  const recommended = useData<{ id: string; name: string; reason: string }[]>(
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
        <div className="card flow">
          <div className="between">
            <div className="segments">
              {preferences.sports.map((s) => (
                <button
                  key={s.code}
                  aria-pressed={active.code === s.code}
                  onClick={() => change(s.code)}
                >
                  <Icon name={s.code} /> {label(s.code)}
                </button>
              ))}
            </div>
            <Link prefetch={false} href="/onboarding" className="inline">
              Edit preferences
            </Link>
          </div>
          <div className="between">
            <div>
              <h2>
                {court(active.code) ? "Court players" : "Recruiting teams"}
              </h2>
              <small>
                {d?.name} · {active.radiusKm || preferences.radiusKm} km
              </small>
            </div>
            <Link prefetch={false} className="btn" href={route(active)}>
              {active.goal ? goals[active.goal] : "Discover"}{" "}
              <Icon name="arrow" />
            </Link>
          </div>
          {court(active.code) ? (
            <Result
              load={opponents}
              empty="No compatible players yet. Publish a court invitation to start."
            >
              {(items) =>
                items.slice(0, 3).map((o) => (
                  <Link
                    prefetch={false}
                    key={o.userId}
                    href={"/courts?sport=" + active.code}
                  >
                    {o.name} · {o.distanceKm} km
                  </Link>
                ))
              }
            </Result>
          ) : (
            <Result
              load={recommended}
              empty="No recruiting teams in this radius."
            >
              {(items) =>
                items.slice(0, 3).map((t) => (
                  <Link prefetch={false} key={t.id} href={"/teams?id=" + t.id}>
                    <strong>{t.name}</strong> · {t.reason}
                  </Link>
                ))
              }
            </Result>
          )}
        </div>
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
