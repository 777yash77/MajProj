import Link from "next/link";
import { Fixture, Standing, Venue } from "@/lib/data";
import { formatInr, formatIst } from "@/lib/api";
import { Crest, Icon, Status, Tier } from "./ui";
export function VenueCard({
  venue: v,
  children,
}: {
  venue: Venue;
  children?: React.ReactNode;
}) {
  const demo =
    v.syntheticData && /^(Kovai Turf Arena|Pollachi Green Pitch)/.test(v.name);
  const href = "/discover?venue=" + v.id;
  return (
    <article className="card venue">
      {demo && (
        <figure>
          <img
            src={v.name.startsWith("Kovai") ? "/pitch0.webp" : "/pitch1.webp"}
            alt=""
            width="680"
            height="189"
            loading="lazy"
          />
          <figcaption>Demo venue</figcaption>
        </figure>
      )}
      <div className="pad compact">
        <h3>{v.name.replace(" (SYNTHETIC)", "")}</h3>
        <small className="row">
          <Icon name="pin" size={15} />
          {v.areaLabel}
          {v.distanceKm != null && " · " + v.distanceKm.toFixed(1) + " km"}
        </small>
        {!demo && v.syntheticData && <Status value="Synthetic" />}
        {children}
      </div>
      {!children && (
        <div className="between price">
          {v.resources.length > 0 && (
            <span>
              From{" "}
              <strong>
                {formatInr(
                  Math.min(...v.resources.map((r) => r.basePricePerHourPaise)),
                )}
              </strong>{" "}
              / hr
            </span>
          )}
          <Link
            prefetch={false}
            href={href}
            className="inline"
            aria-label={"View slots at " + v.name}
          >
            View slots <Icon name="arrow" size={16} />
          </Link>
        </div>
      )}
    </article>
  );
}
export function Board({
  rows,
  full = false,
}: {
  rows: Standing[];
  full?: boolean;
}) {
  return (
    <div className="card flow">
      <div className="between">
        <span className="row">
          <Icon name="cup" /> <strong>District standings</strong>
        </span>
        <small>Rank · Elo</small>
      </div>
      {rows.map((s) => (
        <Link
          prefetch={false}
          key={s.teamId + s.seasonId}
          className="item compact"
          href={"/teams?id=" + s.teamId}
        >
          <div className="between">
            <div className="row">
              <b>{s.rank}</b>
              <Crest name={s.teamName} />
              <div>
                <strong>{s.teamName}</strong>
                <small>
                  {s.provisional ? "Provisional" : "Ranked"} ·{" "}
                  {s.verifiedAssignedGames} played
                </small>
              </div>
            </div>
            <strong>{s.eloRating}</strong>
          </div>
          {full && (
            <>
              <div className="between">
                <Tier tier={s.tier} />
                <span>
                  {s.wins} W · {s.draws} D · {s.losses} L
                </span>
                <b>{s.leaderboardScore} pts</b>
              </div>
              <progress
                max={100}
                value={s.leaderboardScore}
                aria-label={s.teamName + " leaderboard score"}
              />
            </>
          )}
        </Link>
      ))}
      {!full && (
        <Link prefetch={false} href="/standings" className="inline">
          Full standings <Icon name="arrow" />
        </Link>
      )}
    </div>
  );
}
export function Score({ f }: { f: Fixture }) {
  return (
    <div className="flow">
      <div className="between">
        <Status value={f.matchMode} />
        <Status value={f.status} />
      </div>
      <div className="score">
        <div>
          <Crest name={f.homeTeamName} />
          <h3>{f.homeTeamName}</h3>
        </div>
        <b>{f.homeScore >= 0 ? f.homeScore + " – " + f.awayScore : "VS"}</b>
        <div>
          <Crest name={f.awayTeamName} />
          <h3>{f.awayTeamName}</h3>
        </div>
      </div>
      <small className="text-center">
        {formatIst(f.startAt)} · {f.venueName}
      </small>
    </div>
  );
}
