"use client";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { useAuth } from "@/lib/auth";
import {
  Format,
  Named,
  Team,
  fields,
  instant,
  istDay,
  paise,
  send,
  useAction,
  useData,
} from "@/lib/data";
import { formatInr, formatIst } from "@/lib/api";
import {
  Heading,
  Options,
  Status,
  Result,
  Feedback,
  Icon,
  Crest,
} from "@/components/ui";
type Proposal = {
  id: string;
  format: string;
  venueName: string;
  startAt: string;
  endAt: string;
  expiresAt: string;
  decision: string;
  materialVersion: number;
  requiredPlayers: number;
  acceptedPlayers: number;
  sharePaise: number;
  matchScore: number;
};
type RequestResult = {
  status: string;
  format: string;
  budgetEstimate: {
    perPersonMaxPaise: number;
    requiredPlayers: number;
    budgetFeasibleAtFormatSize: boolean;
  };
  matchingOpenChallenges: {
    challengeId: string;
    challengeRef: string;
    startAt: string;
    opponentSharePaise: number;
  }[];
};
type Rival = {
  teamId: string;
  name: string;
  totalScore: number;
  distanceKm: number;
  ratingSimilarity: number;
  explanation: string;
};
function Proposals() {
  const proposals = useData<Proposal[]>("/play-now/proposals/mine"),
    a = useAction();
  return (
    <section className="card flow">
      <div className="between">
        <h2>Proposals</h2>
        <button className="inline" onClick={proposals.reload}>
          Refresh
        </button>
      </div>
      <Feedback state={a} />
      <Result load={proposals} empty="No active invitations.">
        {(list) =>
          list.map((p) => (
            <div key={p.id} className="item compact">
              <div className="between">
                <strong>
                  {p.format} · v{p.materialVersion}
                </strong>
                <Status value={p.decision} />
              </div>
              <div>
                {p.venueName || "Venue pending"} · {formatIst(p.startAt)} –{" "}
                {formatIst(p.endAt)}
              </div>
              <strong>{formatInr(p.sharePaise)} your share</strong>
              <small>
                {p.acceptedPlayers}/{p.requiredPlayers} accepted ·{" "}
                {p.matchScore}/100 balance · Expires {formatIst(p.expiresAt)}
              </small>
              {p.decision === "PENDING" && (
                <div className="row">
                  {["Accept", "Decline"].map((option) => (
                    <button
                      key={option}
                      disabled={a.busy}
                      className="btn"
                      onClick={() =>
                        a.run(async () => {
                          await send(
                            "/play-now/proposals/" +
                              p.id +
                              "/" +
                              option.toLowerCase(),
                            { expectedMaterialVersion: p.materialVersion },
                          );
                          proposals.reload();
                          return "Response recorded.";
                        })
                      }
                    >
                      {option}
                    </button>
                  ))}
                </div>
              )}
            </div>
          ))
        }
      </Result>
    </section>
  );
}
export default function Play() {
  return (
    <Suspense>
      <Search />
    </Suspense>
  );
}
function Search() {
  const code = useSearchParams().get("sport");
  const { user } = useAuth(),
    formats = useData<Format[]>("/sports/formats"),
    districts = useData<Named[]>("/districts"),
    mine = useData<Team[]>(user ? "/teams/mine" : null),
    requests = useData<
      {
        id: string;
        intent: string;
        windowStartAt: string;
        status: string;
        groupSize: number;
      }[]
    >(user ? "/play-now/requests/mine" : null);
  const [who, mode] = useState<"FREE_AGENT" | "GROUP" | "TEAM">("FREE_AGENT"),
    [intent, setIntent] = useState("FRIENDLY"),
    [sideSize, setSideSize] = useState(5),
    [step, setStep] = useState(1),
    [result, setResult] = useState<RequestResult>(),
    [rivals, setRivals] = useState<Rival[]>(),
    [sport, select] = useState(""),
    a = useAction();
  const format =
    sport ||
    formats.data?.find((f) => code && f.code.startsWith(code))?.id ||
    formats.data?.find((f) => f.teamBased && f.pilotOperational)?.id ||
    formats.data?.[0]?.id;
  const activeFormat = formats.data?.find((f) => f.id === format);
  const isTeamSport = activeFormat ? activeFormat.teamBased : true;
  const effectiveSide = isTeamSport ? Math.max(2, Math.min(30, sideSize)) : activeFormat?.teamSize || 1;
  function submit(form: HTMLFormElement, score: boolean) {
    const v = fields(form),
      window = {
        windowStartAt: instant(v.date, v.start),
        windowEndAt: instant(v.date, v.end),
        maxRadiusKm: Number(v.radius),
      };
    a.run(async () => {
      if (
        window.windowEndAt <= window.windowStartAt ||
        Date.parse(window.windowStartAt) < Date.now()
      )
        throw Error(
          "Choose a future time window ending after your start time.",
        );
      if (score) {
        setRivals(
          await send<Rival[]>("/play-now/recommend-opponents", {
            ...window,
            hostTeamId: v.host,
            playersPerSide: effectiveSide,
          }),
        );
        return;
      }
      const chosenIntent =
        isTeamSport && who !== "TEAM" && intent === "RANKED"
          ? "FRIENDLY"
          : intent;
      const response = await send<RequestResult>("/play-now/requests", {
        ...window,
        sportFormatId: format,
        districtId: v.district,
        intent: chosenIntent,
        entryMode: who,
        maxPricePerPersonPaise: paise(v.price),
        preferredPosition: v.position,
        goalkeeperOptIn: !!v.keeper,
        playersPerSide: effectiveSide,
        groupSize: who === "GROUP" ? Number(v.count) : 1,
        teamId: who === "TEAM" ? v.team : undefined,
      });
      setResult(response);
      requests.reload();
      setStep(3);
    });
  }
  return (
    <>
      <Heading title="Play" kicker="Matchmaking & agreements">
        <div className="row">
          <Link href="/contracts" className="btn lime">
            Open Contracts
          </Link>
          <Link href="/challenges" className="btn secondary">
            Challenges <Icon name="arrow" />
          </Link>
        </div>
      </Heading>
      <nav className="row workspaceNav" aria-label="Play workspace">
        <Link href="/play" aria-current="page">Find a game</Link>
        <Link href="/contracts">Open Contracts</Link>
        <Link href="/challenges">Challenges</Link>
        <Link href="/matches">Matches &amp; Check-In</Link>
        <Link href="/courts">Court games</Link>
        <Link href="/bookings">Bookings</Link>
      </nav>
      <div className="split">
        <div className="flow">
          <form
            className="card stack"
            onChange={() => setRivals(undefined)}
            onSubmit={(e) => {
              e.preventDefault();
              if (step === 1) setStep(2);
              else submit(e.currentTarget, false);
            }}
          >
            <div className="between">
              <h2>
                {
                  [
                    "",
                    "Choose your game",
                    "Set your availability",
                    "Request saved",
                  ][step]
                }
              </h2>
              <small>Step {step} of 3</small>
            </div>
            <progress value={step} max={3} aria-label="Match request steps" />
            <div hidden={step !== 1}>
              <div className="flow">
                <Result load={formats}>
                  {(list) => (
                    <label>
                      Sport
                      <select
                        required
                        value={format}
                        onChange={(e) => {
                          const nextFmt = list.find((x) => x.id === e.target.value);
                          select(e.target.value);
                          if (nextFmt && nextFmt.teamSize) {
                            setSideSize(Math.max(nextFmt.teamBased ? 2 : 1, nextFmt.teamSize));
                          }
                        }}
                      >
                        {list.map((f) => (
                          <option key={f.id} value={f.id}>
                            {f.name}
                            {!f.teamBased ? " (Court · 1v1 / 2v2)" : ""}
                          </option>
                        ))}
                      </select>
                    </label>
                  )}
                </Result>
                {!isTeamSport ? (
                  <div className="formatBanner flow">
                    <strong>
                      {activeFormat?.name} — {activeFormat?.teamSize === 1 ? "1v1 Singles" : "2v2 Doubles"}
                    </strong>
                    <p>
                      Racket sports support 1v1 singles and 2v2 doubles court invitations directly.
                    </p>
                    <Link href="/courts" className="btn lime">
                      Open court matchmaking <Icon name="arrow" />
                    </Link>
                  </div>
                ) : (
                  <>
                    <div className="two">
                      <label>
                        Players per side
                        <input
                          name="sideSize"
                          type="number"
                          value={effectiveSide}
                          onChange={(e) => setSideSize(Number(e.target.value) || 2)}
                          required
                          min={2}
                          max={30}
                        />
                      </label>
                      <div className="inset compact">
                        <small>Match format</small>
                        <strong>
                          {effectiveSide}v{effectiveSide} · {effectiveSide * 2} players
                        </strong>
                      </div>
                    </div>
                    <fieldset className="compact">
                      <legend>How are you joining?</legend>
                      <div className="segments">
                        {(
                          [
                            ["FREE_AGENT", "Join alone"],
                            ["GROUP", "Bring a group"],
                            ["TEAM", "Full team"],
                          ] as const
                        ).map(([val, text]) => (
                          <button
                            key={val}
                            type="button"
                            aria-pressed={who === val}
                            onClick={() => {
                              mode(val);
                              if (val !== "TEAM" && intent === "RANKED") {
                                setIntent("FRIENDLY");
                              }
                            }}
                          >
                            {text}
                          </button>
                        ))}
                      </div>
                    </fieldset>
                    {who === "FREE_AGENT" && (
                      <div className="formatBanner">
                        <strong>Free-agent pickup — not a 1v1 match.</strong>{" "}
                        {activeFormat?.name || "This team sport"} is always played with full sides (
                        {effectiveSide}v{effectiveSide}). You’ll be matched with other players and
                        groups to fill a squad.
                      </div>
                    )}
                    {who === "GROUP" && (
                      <label>
                        Group size including you (2 to {effectiveSide})
                        <input
                          type="number"
                          name="count"
                          defaultValue={Math.min(2, effectiveSide)}
                          min={2}
                          max={effectiveSide}
                          required
                        />
                        <small>
                          Each teammate still accepts their own proposal before the game locks.
                        </small>
                      </label>
                    )}
                    {who === "TEAM" && user && (
                      <label>
                        Your team
                        <select required name="team">
                          <option value="">Choose a team</option>
                          <Options
                            items={mine.data?.filter(
                              (t) => t.sportFormatId === format,
                            )}
                          />
                        </select>
                        <Link className="inline" href="/teams">
                          Manage teams
                        </Link>
                      </label>
                    )}
                    <label>
                      Style of play
                      <select
                        name="intent"
                        value={intent}
                        onChange={(e) => setIntent(e.target.value)}
                      >
                        <option value="FRIENDLY">Recreational (Friendly)</option>
                        <option value="RANKED" disabled={who !== "TEAM"}>
                          Competitive (Ranked · Full team only)
                        </option>
                        <option value="PRACTICE">Practice</option>
                      </select>
                      {who !== "TEAM" && (
                        <small>
                          Switch to “Full team” to request ranked district matches.
                        </small>
                      )}
                    </label>
                  </>
                )}
                {isTeamSport &&
                  (user ? (
                    <button className="btn lime" disabled={!format}>
                      Continue <Icon name="arrow" />
                    </button>
                  ) : (
                    <Link href="/login?next=play" className="btn lime">
                      Sign in to continue
                    </Link>
                  ))}
              </div>
            </div>
            <div hidden={step !== 2}>
              <div className="flow">
                <Result load={districts}>
                  {(d) => (
                    <label>
                      District
                      <select name="district" required>
                        <Options items={d} />
                      </select>
                    </label>
                  )}
                </Result>
                <label>
                  Date in India
                  <input
                    type="date"
                    required
                    min={istDay()}
                    name="date"
                    defaultValue={istDay(1)}
                  />
                </label>
                <div className="two">
                  <label>
                    From (IST)
                    <input
                      required
                      type="time"
                      name="start"
                      defaultValue="18:00"
                    />
                  </label>
                  <label>
                    Until (IST)
                    <input
                      required
                      type="time"
                      name="end"
                      defaultValue="21:00"
                    />
                  </label>
                  <label>
                    Distance limit (km)
                    <input
                      required
                      name="radius"
                      type="number"
                      min="1"
                      defaultValue="25"
                    />
                  </label>
                  <label>
                    Budget per player (₹)
                    <input
                      type="number"
                      min="1"
                      step=".01"
                      required
                      name="price"
                      defaultValue="200"
                    />
                  </label>
                </div>
                <details>
                  <summary>Position preferences</summary>
                  <label>
                    Preferred position
                    <input name="position" maxLength={40} />
                  </label>
                  {formats.data?.find((f) => f.id === format)
                    ?.supportsGoalkeeper && (
                    <label className="row">
                      <input name="keeper" type="checkbox" />I can play
                      goalkeeper
                    </label>
                  )}
                </details>
                <div className="row">
                  <button
                    type="button"
                    className="btn secondary"
                    onClick={() => setStep(1)}
                  >
                    Back
                  </button>
                  <button
                    className="btn lime"
                    disabled={a.busy || !districts.data?.length}
                  >
                    Save request & find games
                  </button>
                </div>
                <details>
                  <summary>Compare team opponents</summary>
                  <div className="flow">
                    <label>
                      Host team
                      <select name="host">
                        <Options
                          items={mine.data?.filter(
                            (t) => t.sportFormatId === format,
                          )}
                        />
                      </select>
                    </label>
                    <button
                      className="btn secondary"
                      type="button"
                      disabled={
                        a.busy ||
                        !mine.data?.some((t) => t.sportFormatId === format)
                      }
                      onClick={(e) => {
                        const form = e.currentTarget.form!;
                        if (form.reportValidity()) submit(form, true);
                      }}
                    >
                      Find compatible rivals
                    </button>
                    {rivals &&
                      (!rivals.length
                        ? "No rivals in range."
                        : rivals.map((r) => (
                            <div className="item compact" key={r.teamId}>
                              <div className="row">
                                <Crest name={r.name} />
                                <strong>
                                  {r.name} · {r.totalScore}/100
                                </strong>
                              </div>
                              <progress
                                value={r.totalScore}
                                max={100}
                                aria-label="Compatibility"
                              />
                              <small>{r.explanation}</small>
                            </div>
                          )))}
                    <small>
                      Distances use district centres. Confirm availability
                      directly with opponents.
                    </small>
                  </div>
                </details>
              </div>
            </div>
            {step === 3 && result && (
              <div className="flow" role="status">
                <div className="row">
                  <Status value={result.status} />
                  <strong>{result.format}</strong>
                </div>
                <h3>
                  Estimated {formatInr(result.budgetEstimate.perPersonMaxPaise)}{" "}
                  per player
                </h3>
                <p>
                  {result.budgetEstimate.requiredPlayers} players ·{" "}
                  {result.budgetEstimate.budgetFeasibleAtFormatSize
                    ? "Within budget"
                    : "Over budget"}{" "}
                  · The pilot estimate is separate from venue quotes.
                </p>
                {!result.matchingOpenChallenges.length && (
                  <p>No open challenges overlap this window.</p>
                )}
                {result.matchingOpenChallenges.map((c) => (
                  <Link key={c.challengeId} href="/challenges">
                    {c.challengeRef} · {formatIst(c.startAt)} ·{" "}
                    {formatInr(c.opponentSharePaise)} team share
                  </Link>
                ))}
                <button
                  type="button"
                  className="btn"
                  onClick={() => setStep(1)}
                >
                  New request
                </button>
              </div>
            )}
            <Feedback state={a} />
          </form>
        </div>
        <aside className="flow">
          {user ? (
            <>
              <Proposals />
              <section className="card flow">
                <h2>Recent requests</h2>
                <Result load={requests} empty="Your requests will appear here.">
                  {(list) =>
                    list.slice(0, 5).map((r) => (
                      <div key={r.id} className="item">
                        <Status value={r.status} /> {r.intent}
                        {r.groupSize > 1 && " · Group of " + r.groupSize}
                        <small>{formatIst(r.windowStartAt)}</small>
                      </div>
                    ))
                  }
                </Result>
              </section>
            </>
          ) : (
            <div className="strip flow">
              <img src="/football760.webp" alt="" />
              <h2>
                Find your
                <br />
                next game.
              </h2>
            </div>
          )}
        </aside>
      </div>
    </>
  );
}
