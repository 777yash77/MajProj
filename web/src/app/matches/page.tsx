"use client";
import { Suspense, useCallback, useState } from "react";
import { useSearchParams, useRouter } from "next/navigation";
import Link from "next/link";
import {
  Fixture,
  fields,
  send,
  useData,
  useAction,
  Booking,
  Team,
  Page,
  label,
} from "@/lib/data";
import {
  Heading,
  Feedback,
  Result,
  Options,
  Icon,
  Status,
} from "@/components/ui";
import { MatchProgressTimeline, GeoCheckInVisual } from "@/components/motion";
import { Score } from "@/components/Sports";
import { formatInr, formatIst } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { useLive } from "@/lib/live";

type Player = {
  userId: string;
  name: string;
  teamId: string;
  substitute: boolean;
  participation: string;
  attendance?: string;
};
type Prep = {
  version: number;
  players: number;
  substitutes: number;
  rules: string;
  scoring: string;
  instructions: string;
  competitive: boolean;
  managed: string[];
  eligible?: Pick<Player,"userId" | "name" | "teamId" | "substitute">[];
  submitted?: {homeScore:number; awayScore:number};
  participantDispute?: boolean;
  lineup: Player[];
  contractLinked?: boolean;
  canAssist: boolean;
  windowOpen: boolean;
  status: string;
  resource: string;
  approval: string;
  payment: string;
  pricePaise: number;
  bookingId: string;
  sport: string;
  radius: number;
  endAt: string;
  bookingStatus: string;
};
type Reload = () => void;
export default function Matches() {
  return (
    <Suspense>
      <Centre />
    </Suspense>
  );
}
function Centre() {
  const id = useSearchParams().get("id"),
    games = useData<Fixture[]>(
      "/fixtures" + (id && id !== "new" ? "?id=" + encodeURIComponent(id) : ""),
      true,
    ),
    prep = useData<Prep>(
      id && id !== "new" ? "/preparation/" + encodeURIComponent(id) : null,
      true,
    );
  const reloadGames = games.reload,
    reloadPrep = prep.reload;
  const refresh = useCallback(() => {
    reloadGames();
    reloadPrep();
  }, [reloadGames, reloadPrep]);
  const live = useLive(refresh);
  const f = games.data?.find((g) => g.id === id);
  return (
    <>
      <Heading title="Match centre" kicker={"PlayGrid Check-In · " + live}>
        {id ? (
          <Link className="btn secondary" href="/matches">
            All matches
          </Link>
        ) : (
          <Link className="btn lime" href="/matches?id=new">
            Organise match
          </Link>
        )}
      </Heading>
      {id === "new" ? (
        <Agreement reload={refresh} />
      ) : id && f ? (
        <div key={id} className="stack">
          <MatchProgressTimeline status={prep.data?.status || f.status} />
          <section className="card">
            <Score f={f} />
          </section>
          <Result load={prep}>
            {(p) => (
              <>
                <GeoCheckInVisual
                  verified={["READY_TO_START", "IN_PROGRESS", "COMPLETED", "VERIFIED"].includes(p.status)}
                  radiusMetres={p.radius}
                  statusText={
                    p.windowOpen
                      ? "Check-in window is open — verify at the ground."
                      : "Check-in opens 30 minutes before kickoff."
                  }
                />
                <Room f={f} p={p} refresh={refresh} />
              </>
            )}
          </Result>
          {prep.data && (["IN_PROGRESS","RESULT_PENDING","CHECK_IN_OPEN"].includes(prep.data.status) || prep.data.participantDispute) &&
            <ScoreForm f={f} p={prep.data} refresh={refresh} />}
        </div>
      ) : (
        <Result
          load={games}
          empty="No matches yet. Start with a confirmed venue booking."
        >
          {(list) => (
            <div className="two">
              {list.map((game) => (
                <Link
                  className="card flow"
                  key={game.id}
                  href={"/matches?id=" + game.id}
                >
                  <Score f={game} />
                  <span className="inline">
                    Match details <Icon name="arrow" />
                  </span>
                </Link>
              ))}
            </div>
          )}
        </Result>
      )}
    </>
  );
}
function Agreement({
  reload,
  f,
  p,
}: {
  reload: Reload;
  f?: Fixture;
  p?: Prep;
}) {
  const mine = useData<Team[]>("/teams/mine"),
    teams = useData<Page<Team>>("/teams?size=50"),
    bookings = useData<Booking[]>("/bookings/mine"),
    router = useRouter(),
    a = useAction();
  const [chosen, choose] = useState(f?.homeTeamId || "");
  const slots = bookings.data?.filter((b) => b.bookingStatus === "CONFIRMED");
  return (
    <form
      className="card flow"
      onSubmit={(e) => {
        e.preventDefault();
        const v = fields(e.currentTarget);
        a.run(async () => {
          const { id } = await send<{ id: string }>(
            "/preparation" + (f ? "/" + f.id : ""),
            {
              ...v,
              home: f?.homeTeamId || v.home,
              away: f?.awayTeamId || v.away,
              competitive: v.mode === "competitive",
              players: +v.players,
              substitutes: +v.substitutes,
              version: p?.version || 0,
            },
            f ? "PUT" : "POST",
          );
          reload();
          router.replace("/matches?id=" + id);
          return "Sent for opponent approval.";
        });
      }}
    >
      <h2>{p ? "Update terms" : "Agree on a match"}</h2>
      <p>
        Choose a booking to set the venue, start and duration.{" "}
        <Link className="inline" href="/discover">
          Book a slot →
        </Link>
      </p>
      <label>
        Confirmed booking
        <select required name="bookingId" defaultValue={p?.bookingId}>
          <option value="">Select a slot</option>
          {slots?.map((b) => (
            <option key={b.id} value={b.id}>
              {b.bookingRef} · {formatIst(b.startAt)} – {formatIst(b.endAt)}
            </option>
          ))}
        </select>
      </label>
      {!f && (
        <div className="two">
          <label>
            Your team
            <select
              required
              name="home"
              value={chosen}
              onChange={(e) => choose(e.target.value)}
            >
              <option value="">Select team</option>
              <Options items={mine.data?.filter((t) => t.canManage)} />
            </select>
          </label>
          <label>
            Opponent
            <select key={chosen} required name="away">
              <option value="">Select opponent</option>
              <Options
                items={teams.data?.items.filter((t) => {
                  const chosenTeam = mine.data?.find((m) => m.id === chosen);
                  if (!chosenTeam || t.id === chosen) return false;
                  return chosenTeam.sportId && t.sportId
                    ? t.sportId === chosenTeam.sportId
                    : t.sportFormatId === chosenTeam.sportFormatId;
                })}
              />
            </select>
          </label>
        </div>
      )}
      <div className="two">
        <label>
          Players per side
          <input
            type="number"
            required
            min={2}
            max={30}
            name="players"
            defaultValue={p?.players || undefined}
          />
        </label>
        <label>
          Maximum substitutes per side
          <input
            type="number"
            required
            min={0}
            max={20}
            name="substitutes"
            defaultValue={p?.substitutes || 0}
          />
        </label>
      </div>
      <label>
        Match type
        <select
          name="mode"
          defaultValue={p?.competitive ? "competitive" : "casual"}
        >
          <option value="casual">Recreational</option>
          <option value="competitive">Competitive · unranked</option>
        </select>
      </label>
      <label>
        Match rules
        <textarea name="rules" defaultValue={p?.rules} />
      </label>
      <label>
        Scoring conditions
        <input name="scoring" defaultValue={p?.scoring} />
      </label>
      <label>
        Instructions
        <input name="instructions" defaultValue={p?.instructions} />
      </label>
      <Feedback state={bookings} />
      <Feedback state={mine} />
      <Feedback state={teams} />
      <Feedback state={a} />
      <button className="btn lime" disabled={a.busy}>
        {p ? "Reset lineups and request new approval" : "Send to opponent"}
      </button>
    </form>
  );
}
function Room({ f, p, refresh }: { f: Fixture; p: Prep; refresh: Reload }) {
  const { user } = useAuth(),
    a = useAction(),
    [scanning, scan] = useState(false);
  const me = p.lineup.find((l) => l.userId === user?.userId);
  const active = [
    "OPPONENT_CONFIRMED",
    "LINEUPS_CONFIRMED",
    "AWAITING_CHECK_IN",
    "READY_TO_START",
  ].includes(p.status);
  const base = "/preparation/" + f.id;
  const act = (path: string, data: object = {}) =>
    a.run(async () => {
      await send(base + "/" + path, { ...data, version: p.version });
      refresh();
      return "Match updated.";
    });
  function gps() {
    a.run(async () => {
      if (!navigator.geolocation)
        throw Error("Use HTTPS and enable location, or ask venue staff.");
      scan(true);
      try {
        const pos = await new Promise<GeolocationPosition>((resolve, reject) =>
          navigator.geolocation.getCurrentPosition(
            resolve,
            () =>
              reject(
                Error(
                  "Location unavailable. Enable precise location or ask venue staff.",
                ),
              ),
            { timeout: 12000, maximumAge: 0, enableHighAccuracy: true },
          ),
        );
        await send(base + "/gps", {
          latitude: pos.coords.latitude,
          longitude: pos.coords.longitude,
          accuracy: pos.coords.accuracy,
          observedAt: new Date(pos.timestamp).toISOString(),
          version: p.version,
        });
        refresh();
        return "Attendance verified.";
      } finally {
        scan(false);
      }
    });
  }
  return (
    <>
      <section className="card flow">
        <div className="between">
          <h2>
            {p.sport} · {p.competitive ? "Competitive" : "Recreational"} · v
            {p.version}
          </h2>
          <Status value={p.status} />
        </div>
        <p>
          {p.resource} · {label(p.approval)} venue · Ends {formatIst(p.endAt)}
        </p>
        {p.payment && (
          <p>
            {formatInr(p.pricePaise)} · {label(p.bookingStatus)} · Payment{" "}
            {label(p.payment)}
          </p>
        )}
        {p.players && (
          <strong>
            {p.players} starters + up to {p.substitutes} substitutes per side
          </strong>
        )}
        {[p.rules, p.scoring, p.instructions].map(
          (s, i) =>
            s && (
              <p key={i}>
                <strong>{["Rules", "Scoring", "Instructions"][i]}</strong> {s}
              </p>
            ),
        )}
        <Feedback state={a} />
        <div className="row">
          {p.status === "DRAFT" &&
            p.version > 0 &&
            !!p.players &&
            p.managed.includes(f.awayTeamId) && (
              <button className="btn lime" onClick={() => act("approve")}>
                Approve version {p.version}
              </button>
            )}
          {active && me?.participation === "INVITED" && (
            <>
              <button className="btn lime" onClick={() => act("confirm")}>
                Confirm participation
              </button>
              <button className="btn secondary" onClick={() => act("decline")}>
                Unavailable
              </button>
            </>
          )}
          {p.status === "READY_TO_START" && p.managed.length > 0 && (
            <button className="btn lime" onClick={() => act("start")}>
              Start match
            </button>
          )}
          {(active || p.status === "DRAFT") && !!p.managed.length && (
            <button
              className="inline"
              onClick={() =>
                confirm("Cancel this match? The booking remains separate.") &&
                act("cancel")
              }
            >
              Cancel match
            </button>
          )}
        </div>
        {active && (
          <div className="checkBand flow">
            <h3 className="row">
              <Icon name="verify" /> PlayGrid Check-In
            </h3>
            <p>
              Within {p.radius} m of the venue, from 30 minutes before kickoff
              until 15 minutes after. We request one reading and store only the
              attendance result.
            </p>
            {scanning && (
              <div role="status" className="row">
                <span className="scanner" />
                Checking location…
              </div>
            )}
            {me?.attendance ? (
              <strong>✓ Checked in</strong>
            ) : (
              me?.participation === "CONFIRMED" && (
                <button
                  className="btn lime"
                  disabled={!p.windowOpen || a.busy}
                  onClick={gps}
                >
                  Check in
                </button>
              )
            )}
          </div>
        )}
        {!p.contractLinked && p.managed.includes(f.homeTeamId) &&
          (active || p.status === "DRAFT") && (
            <details>
              <summary>
                {p.version ? "Revise agreement" : "Set match terms"}
              </summary>
              <Agreement f={f} p={p} reload={refresh} />
            </details>
          )}
      </section>
      <div className="two items-start">
        {[f.homeTeamId, f.awayTeamId].map((id, i) => {
          const list = p.lineup.filter((l) => l.teamId === id),
            count = list.filter((l) => !l.substitute && l.attendance).length;
          return (
            <section className="card flow" key={id}>
              <h2>{i ? f.awayTeamName : f.homeTeamName}</h2>
              {p.players && (
                <>
                  <strong aria-live="polite">
                    {count}/{p.players} starters verified
                  </strong>
                  <progress value={count} max={p.players} />
                </>
              )}
              {list.map((l) => (
                <div className="between item" key={l.userId}>
                  <span>
                    {l.name}
                    <small>{l.substitute ? "Substitute" : "Starter"}</small>
                  </span>
                  <Status value={l.attendance ? "Verified" : l.participation} />
                  {p.canAssist &&
                    active &&
                    p.windowOpen &&
                    !l.attendance &&
                    l.participation === "CONFIRMED" && (
                      <button
                        className="inline"
                        onClick={() => {
                          const reason = prompt(
                            "Record why you verified this player in person",
                          );
                          if (reason)
                            act("assist", { player: l.userId, reason });
                        }}
                      >
                        Verify in person
                      </button>
                    )}
                </div>
              ))}
              {active && p.managed.includes(id) && (
                <Selection
                  team={id}
                  list={list}
                  base={base}
                  refresh={refresh}
                  version={p.version}
                />
              )}
            </section>
          );
        })}
      </div>
    </>
  );
}
function Selection({
  team,
  list,
  base,
  refresh,
  version,
}: {
  team: string;
  list: Player[];
  base: string;
  refresh: Reload;
  version: number;
}) {
  const roster = useData<{
      activeMembers: {
        userId: string;
        displayName: string;
        permanent: boolean;
      }[];
    }>("/teams/" + team),
    a = useAction();
  return (
    <details>
      <summary>Edit lineup</summary>
      <form
        className="flow"
        onSubmit={(e) => {
          e.preventDefault();
          const values = Object.entries(fields(e.currentTarget));
          a.run(async () => {
            const ids = (role: string) =>
              values.filter(([, v]) => v === role).map(([id]) => id);
            await send(
              base + "/lineup",
              {
                teamId: team,
                version,
                starters: ids("start"),
                substitutes: ids("sub"),
              },
              "PUT",
            );
            refresh();
            return "Lineup saved. New players invited.";
          });
        }}
      >
        {roster.data?.activeMembers
          .filter((m) => m.permanent)
          .map((m) => {
            const l = list.find((p) => p.userId === m.userId);
            return (
              <label className="two" key={m.userId}>
                {m.displayName}
                <select
                  name={m.userId}
                  defaultValue={!l ? "" : l.substitute ? "sub" : "start"}
                >
                  <option value="">Off</option>
                  <option value="start">Starter</option>
                  <option value="sub">Substitute</option>
                </select>
              </label>
            );
          })}
        <Feedback state={roster} />
        <Feedback state={a} />
        <button className="btn" disabled={a.busy}>
          Save lineup
        </button>
      </form>
    </details>
  );
}
function ScoreForm({ f, p, refresh }: { f: Fixture; p: Prep; refresh: Reload }) {
  const a = useAction();
  return (
    <section className="card flow">
      <h2>Match report</h2>
      <Feedback state={a} />
      {["CHECK_IN_OPEN", "SCHEDULED"].includes(f.status) && (
        <form
          className="row"
          onSubmit={(e) => {
            e.preventDefault();
            const v = fields(e.currentTarget);
            a.run(async () => {
              await send("/fixtures/" + f.id + "/check-in", v);
              refresh();
              return "Checked in.";
            });
          }}
        >
          <Sides f={f} />
          <label>
            Check-in code
            <input name="code" required />
          </label>
          <button className="btn">Check in</button>
        </form>
      )}
      {p.submitted && !p.participantDispute ? (
        <p role="status">Your report is locked at {p.submitted.homeScore} – {p.submitted.awayScore}. Waiting for the other team.</p>
      ) : p.managed.length === 1 ? (
      <form
        className="flow"
        onSubmit={(e) => {
          e.preventDefault();
          const v = fields(e.currentTarget);
          const playedUserIds = new FormData(e.currentTarget).getAll("played");
          a.run(async () => {
            await send("/fixtures/" + f.id + "/scores", {
              teamId: p.managed[0],
              playedUserIds,
              homeScore: +v.homeScore,
              awayScore: +v.awayScore,
            });
            refresh();
            return "Submitted.";
          });
        }}
      >
        <p>{p.participantDispute ? "The participation reports differ. Confirm the players again. Your original score stays locked for moderator review." : "Select everyone who played for both sides. Leave unused substitutes unchecked. Both teams must agree before appearances count."}</p>
        <div className="two">
          {[f.homeTeamId, f.awayTeamId].map((team) => (
            <fieldset className="compact" key={team}>
              <legend>{team === f.homeTeamId ? f.homeTeamName : f.awayTeamName}</legend>
              {p.eligible?.filter(person => person.teamId === team).map(person => (
                <label className="row" key={person.userId}>
                  <input type="checkbox" name="played" value={person.userId} />
                  {person.name}{person.substitute ? " · Sub" : ""}
                </label>
              ))}
            </fieldset>
          ))}
        </div>
        <div className="two">
          {["home", "away"].map((k) => (
            <label key={k}>
              {k} score
              <input required type="number" min={0} name={k + "Score"} readOnly={!!p.submitted} defaultValue={k === "home" ? p.submitted?.homeScore : p.submitted?.awayScore} />
            </label>
          ))}
        </div>
        <button className="btn" disabled={a.busy}>Confirm result &amp; participants</button>
      </form>) : <p>Each team needs an independent representative to submit its report.</p>}
    </section>
  );
}
function Sides({ f }: { f: Fixture }) {
  return (
    <label>
      Representing
      <select name="teamId">
        <option value={f.homeTeamId}>{f.homeTeamName}</option>
        <option value={f.awayTeamId}>{f.awayTeamName}</option>
      </select>
    </label>
  );
}
