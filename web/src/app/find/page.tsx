"use client";
import Link from "next/link";
import { Suspense, useState, useEffect } from "react";
import { useSearchParams } from "next/navigation";
import { useData, useAction, fields, send, label } from "@/lib/data";
import {
  District,
  Preferences,
  TeamPick,
  codes,
  court,
  formatTeamDistance,
} from "@/lib/sports";
import {
  Heading,
  Crest,
  Feedback,
  Icon,
  Options,
  Result,
  Tier,
} from "@/components/ui";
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
  const picks = useData<TeamPick[]>(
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
function PickCard({ t }: { t: TeamPick }) {
  const a = useAction();
  const positions = t.recruiting?.positions?.trim();
  const schedule = t.recruiting?.schedule?.trim();
  const exp = t.recruiting?.experience?.trim();
  const intent = t.recruiting?.intent?.trim();
  return (
    <article className="card pgRecruitCard is-static">
      <div className="pgRecruitHead">
        <Link className="pgMemberMain" href={"/teams?id=" + t.id}>
          <Crest name={t.name} size={44} />
          <div style={{ minWidth: 0 }}>
            <strong>{t.name}</strong>
            <small className="pgRecruitSub">
              {t.publicTeamId} · {label(t.sport)} · {t.location} ·{" "}
              {formatTeamDistance(t.distanceKm)}
            </small>
          </div>
        </Link>
        {t.tier ? (
          <Tier tier={t.tier} />
        ) : (
          <span className="pgRecruitElo">{t.eloRating} Elo</span>
        )}
      </div>
      <div className="pgRecruitTags">
        {t.recruitmentOpen && <span className="pgRecruitBadge">Recruiting</span>}
        {positions && <span className="pgRecruitChip">{positions}</span>}
        {schedule && <span className="pgRecruitChip">{schedule}</span>}
        {exp && <span className="pgRecruitChip">{label(exp)}</span>}
        {intent && <span className="pgRecruitChip">{label(intent)}</span>}
      </div>
      <small className="muted">
        Captain {t.captain} · Capacity {t.capacity} · Elo {t.eloRating}
        {t.reliability != null ? ` · Reliability ${t.reliability.toFixed(1)}` : ""}
        {t.sportsmanship != null
          ? ` · Fair play ${t.sportsmanship.toFixed(1)}`
          : ""}
      </small>
      <div className="pgRecruitFoot">
        {t.recruitmentOpen ? (
          <Link href={"/teams?id=" + t.id} className="pgRecruitCta">
            View team profile <Icon name="arrow" size={14} />
          </Link>
        ) : (
          <span className="muted">Recruitment closed</span>
        )}
        {t.recruitmentOpen && (
          <button
            type="button"
            className="btn secondary"
            disabled={a.busy || !!a.note}
            onClick={() =>
              a.run(async () => {
                await send("/teams/" + t.id + "/applications", {});
                return "Application sent for team approval.";
              })
            }
          >
            {a.note ? "Requested" : "Request to join"}
          </button>
        )}
      </div>
      <Feedback state={a} />
    </article>
  );
}
