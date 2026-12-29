"use client";
import Link from "next/link";
import { Suspense, useState, useEffect } from "react";
import { useSearchParams } from "next/navigation";
import { useData, useAction, fields, send, label } from "@/lib/data";
import { District, Preferences, codes, court } from "@/lib/sports";
import {
  Heading,
  Crest,
  Feedback,
  Options,
  Result,
  Tier,
} from "@/components/ui";
type Pick = {
  id: string;
  name: string;
  sport: string;
  publicTeamId: string;
  captain: string;
  location: string;
  capacity: number;
  eloRating: number;
  recruitmentOpen: boolean;
  reason: string;
  tier: string;
  reliability?: number;
  sportsmanship?: number;
};
export default function Page() {
  return (
    <Suspense>
      <Find />
    </Suspense>
  );
}
function Find() {
  const params = useSearchParams(),
    prefs = useData<Preferences>("/me/preferences"),
    districts = useData<District[]>("/districts");
  const [query, set] = useState(""),
    [search, debounce] = useState(""),
    [filters, filter] = useState(
      "sport=" +
        encodeURIComponent(params.get("sport") || "") +
        "&open=" +
        (params.get("goal") === "NEED"),
    ),
    [page, next] = useState(0);
  useEffect(() => {
    const t = setTimeout(() => {
      debounce(query);
      next(0);
    }, 260);
    return () => clearTimeout(t);
  }, [query]);
  const picks = useData<Pick[]>(
    "/discovery/teams?" +
      filters +
      "&page=" +
      page +
      "&q=" +
      encodeURIComponent(search),
  );
  return (
    <>
      <Heading title="Find your team" kicker="Local recruitment">
        <Link className="btn" href="/teams?goal=CREATE">
          Create team
        </Link>
      </Heading>
      <div className="split">
        <div className="flow">
          <label>
            Team name, team ID or location
            <input
              type="search"
              value={query}
              onChange={(e) => set(e.target.value)}
              placeholder="Try Kovai or PG-T-2001"
            />
          </label>
          <Result
            load={picks}
            empty="No matches. Try a wider radius or fewer filters."
          >
            {(list) => list.map((t) => <PickCard t={t} key={t.id} />)}
          </Result>
          <div className="between">
            {page > 0 && (
              <button className="btn" onClick={() => next(page - 1)}>
                Previous
              </button>
            )}
            {picks.data?.length === 20 && (
              <button className="btn" onClick={() => next(page + 1)}>
                Next
              </button>
            )}
          </div>
        </div>
        <form
          className="card flow"
          onSubmit={(e) => {
            e.preventDefault();
            next(0);
            const p = new URLSearchParams(fields(e.currentTarget));
            if (!p.get("districtId")) p.delete("districtId");
            filter(p.toString());
          }}
        >
          <h2>Team filters</h2>
          <label>
            Sport
            <select name="sport" defaultValue={params.get("sport") || ""}>
              <option value="">All sports</option>
              {codes
                .filter((c) => !court(c))
                .map((c) => (
                  <option key={c} value={c}>
                    {label(c)}
                  </option>
                ))}
            </select>
          </label>
          <label>
            District of origin
            <select name="districtId">
              <option value="">My district</option>
              <Options items={districts.data} />
            </select>
          </label>
          <label>
            Radius (km)
            <input
              key={prefs.data?.radiusKm}
              name="radius"
              defaultValue={prefs.data?.radiusKm || 25}
              min={1}
              max={500}
              required
              type="number"
            />
          </label>
          <label className="row">
            <input
              type="checkbox"
              name="open"
              value="true"
              defaultChecked={params.get("goal") === "NEED"}
            />
            Recruiting only
          </label>
          <details>
            <summary>Skill, roles & schedule</summary>
            <div className="flow">
              {Object.entries({
                tier: "Tier",
                minRating: "Minimum Elo",
                position: "Position",
                experience: "Experience",
                intent: "Style of play",
                schedule: "Schedule",
                reliability: "Minimum reliability (1–5)",
                sportsmanship: "Minimum sportsmanship (1–5)",
              }).map(([name, title]) => (
                <label key={name}>
                  {title}
                  <input
                    name={name}
                    type={title.startsWith("Minimum") ? "number" : "text"}
                  />
                </label>
              ))}
            </div>
          </details>
          <button className="btn lime">Apply filters</button>
        </form>
      </div>
    </>
  );
}
function PickCard({ t }: { t: Pick }) {
  const a = useAction();
  return (
    <article className="card flow">
      <div className="between">
        <Link className="row" href={"/teams?id=" + t.id}>
          <Crest name={t.name} />
          <div>
            <h3>{t.name}</h3>
            <small>
              {t.publicTeamId} · {label(t.sport)} · {t.location}
            </small>
          </div>
        </Link>
        {t.tier && <Tier tier={t.tier} />}
      </div>
      <p>{t.reason}</p>
      <small>
        Captain {t.captain} · Plan capacity {t.capacity} · Elo {t.eloRating} ·
        Reliability {t.reliability ?? "unrated"} · Sportsmanship{" "}
        {t.sportsmanship ?? "unrated"}
      </small>
      {t.recruitmentOpen ? (
        <details>
          <summary>Request membership</summary>
          <form
            className="flow"
            onSubmit={(e) => {
              e.preventDefault();
              const v = fields(e.currentTarget);
              a.run(async () => {
                await send("/teams/" + t.id + "/applications", v);
                return "Sent for captain approval.";
              });
            }}
          >
            <label>
              Introduction (optional)
              <input name="message" maxLength={300} />
            </label>
            <button disabled={a.busy || !!a.note} className="btn">
              Send request
            </button>
          </form>
        </details>
      ) : (
        "Recruitment closed"
      )}
      <Feedback state={a} />
    </article>
  );
}
