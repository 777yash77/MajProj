"use client";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useMemo, useState } from "react";
import { useAuth } from "@/lib/auth";
import {
  Format,
  Named,
  Team,
  fields,
  instant,
  istDay,
  label,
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
import { sportBackdrop, sportIcon } from "@/components/ClipsView";

const MAX_TEAMS = 3;

function shortSportName(f: Format): string {
  if (f.teamBased) return f.name;
  const up = f.code.toUpperCase();
  if (up.includes("BADMINTON")) return f.teamSize === 2 ? "Badminton 2v2" : "Badminton 1v1";
  if (up.includes("TABLE_TENNIS")) return f.teamSize === 2 ? "TT 2v2" : "TT 1v1";
  if (up.includes("TENNIS")) return f.teamSize === 2 ? "Tennis 2v2" : "Tennis 1v1";
  return f.name;
}

const SIDE_PRESETS: Record<string, number[]> = {
  CRICKET: [6, 8, 11],
  FOOTBALL: [5, 7, 11],
  BASKETBALL: [3, 5],
  VOLLEYBALL: [6],
  HOCKEY: [6, 11],
};

function teamMatchesFormat(team: Team, fmt?: Format): boolean {
  if (!fmt) return false;
  if (fmt.sportId && team.sportId) return team.sportId === fmt.sportId;
  if (team.sportCode && fmt.code) {
    return fmt.code.toUpperCase().startsWith(team.sportCode.toUpperCase());
  }
  return team.sportFormatId === fmt.id;
}

function teamRoleLabel(role?: string): string {
  switch ((role || "").toUpperCase()) {
    case "ADMIN":
      return "Admin";
    case "CO_ADMIN":
      return "Co-Admin";
    case "CAPTAIN":
      return "Captain";
    case "MEMBER":
      return "Member";
    case "GUEST":
      return "Guest";
    default:
      return "Leader";
  }
}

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
  playersPerSide?: number;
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
  const proposals = useData<Proposal[]>("/play-now/proposals/mine");
  const a = useAction();
  return (
    <section className="card flow">
      <div className="between">
        <div className="row" style={{ gap: 8 }}>
          <Icon name="bell" size={17} />
          <h2 style={{ fontSize: "1.05rem" }}>Match proposals</h2>
        </div>
        <button type="button" className="inline" onClick={proposals.reload}>
          Refresh
        </button>
      </div>
      <Feedback state={a} />
      <Result load={proposals} empty="No active invitations right now.">
        {(list) =>
          list.map((p) => (
            <div key={p.id} className="item compact">
              <div className="between">
                <strong>
                  {p.format} · v{p.materialVersion}
                </strong>
                <Status value={p.decision} />
              </div>
              <div style={{ fontSize: "0.88rem" }}>
                {p.venueName || "Venue pending"} · {formatIst(p.startAt)} –{" "}
                {formatIst(p.endAt)}
              </div>
              <strong>{formatInr(p.sharePaise)} your share</strong>
              <small className="muted">
                {p.acceptedPlayers}/{p.requiredPlayers} accepted ·{" "}
                {p.matchScore}/100 balance · Expires {formatIst(p.expiresAt)}
              </small>
              {p.decision === "PENDING" && (
                <div className="row">
                  {["Accept", "Decline"].map((option) => (
                    <button
                      key={option}
                      type="button"
                      disabled={a.busy}
                      className={
                        option === "Accept" ? "btn lime pgMiniBtn" : "btn secondary pgMiniBtn"
                      }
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
  const { user } = useAuth();
  const formats = useData<Format[]>("/sports/formats");
  const districts = useData<Named[]>("/districts");
  const mine = useData<Team[]>(user ? "/teams/mine" : null);
  const requests = useData<
    {
      id: string;
      intent: string;
      windowStartAt: string;
      status: string;
      groupSize: number;
      playersPerSide?: number;
      entryMode?: string;
    }[]
  >(user ? "/play-now/requests/mine" : null);

  const [intent, setIntent] = useState<"FRIENDLY" | "RANKED" | "PRACTICE">(
    "FRIENDLY",
  );
  const [sideSize, setSideSize] = useState(5);
  const [selectedTeamId, setSelectedTeamId] = useState("");
  const [step, setStep] = useState(1);
  const [result, setResult] = useState<RequestResult>();
  const [rivals, setRivals] = useState<Rival[]>();
  const [sport, select] = useState("");
  const a = useAction();

  // Deduplicate sports cleanly so each team sport appears once (and Racket sports cleanly)
  const formatList = useMemo(() => formats.data || [], [formats.data]);
  const format =
    sport ||
    formatList.find((f) => code && f.code.toUpperCase().startsWith(code.toUpperCase()))?.id ||
    formatList.find((f) => f.teamBased && f.pilotOperational)?.id ||
    formatList[0]?.id;
  const activeFormat = formatList.find((f) => f.id === format);
  const isTeamSport = activeFormat ? activeFormat.teamBased : true;
  const sportCode = (activeFormat?.code || "FOOTBALL").toUpperCase();
  const presets = SIDE_PRESETS[sportCode] || [5, 7, 11];
  const effectiveSide = isTeamSport
    ? Math.max(2, Math.min(30, sideSize))
    : activeFormat?.teamSize || 1;

  // Match teams by SPORT (never fragile format ID equality!)
  const myTeams = useMemo(() => mine.data || [], [mine.data]);
  const matchingTeams = useMemo(
    () => myTeams.filter((t) => teamMatchesFormat(t, activeFormat)),
    [myTeams, activeFormat],
  );
  const ledTeams = useMemo(
    () => matchingTeams.filter((t) => t.canManage),
    [matchingTeams],
  );
  const memberOnlyTeams = useMemo(
    () => matchingTeams.filter((t) => !t.canManage),
    [matchingTeams],
  );
  const otherSportTeams = useMemo(
    () => myTeams.filter((t) => !teamMatchesFormat(t, activeFormat)),
    [myTeams, activeFormat],
  );

  // Auto-select the first eligible team when switching sports
  useEffect(() => {
    if (ledTeams.length > 0 && !ledTeams.some((t) => t.id === selectedTeamId)) {
      setSelectedTeamId(ledTeams[0].id);
    } else if (ledTeams.length === 0 && selectedTeamId) {
      setSelectedTeamId("");
    }
  }, [ledTeams, selectedTeamId]);

  const activeTeam = ledTeams.find((t) => t.id === selectedTeamId);
  const permanentTeamCount = myTeams.filter((t) => t.myRole !== "GUEST").length;
  const canContinue = isTeamSport && !!user && !!activeTeam;

  function chooseFormat(nextFmt: Format) {
    select(nextFmt.id);
    setRivals(undefined);
    const nextCode = nextFmt.code.toUpperCase();
    const nextPresets = SIDE_PRESETS[nextCode];
    if (nextPresets?.length) {
      setSideSize(nextPresets[0]);
    } else if (nextFmt.teamSize) {
      setSideSize(Math.max(nextFmt.teamBased ? 2 : 1, nextFmt.teamSize));
    }
  }

  function submit(form: HTMLFormElement, score: boolean) {
    const v = fields(form);
    const windowObj = {
      windowStartAt: instant(v.date, v.start),
      windowEndAt: instant(v.date, v.end),
      maxRadiusKm: Number(v.radius),
    };
    a.run(async () => {
      if (!activeTeam) {
        throw Error(
          "Select an active team that you lead (Admin, Co-Admin, or Captain) to schedule this match.",
        );
      }
      if (
        windowObj.windowEndAt <= windowObj.windowStartAt ||
        Date.parse(windowObj.windowStartAt) < Date.now()
      ) {
        throw Error(
          "Choose a future time window ending after your start time.",
        );
      }
      if (score) {
        setRivals(
          await send<Rival[]>("/play-now/recommend-opponents", {
            ...windowObj,
            hostTeamId: activeTeam.id,
            playersPerSide: effectiveSide,
          }),
        );
        return;
      }
      const response = await send<RequestResult>("/play-now/requests", {
        ...windowObj,
        sportFormatId: format,
        districtId: v.district,
        intent,
        entryMode: "TEAM",
        maxPricePerPersonPaise: paise(v.price),
        preferredPosition: v.position,
        goalkeeperOptIn: !!v.keeper,
        playersPerSide: effectiveSide,
        teamId: activeTeam.id,
      });
      setResult(response);
      requests.reload();
      setStep(3);
    });
  }

  return (
    <>
      <Heading title="Play" kicker="Team matchmaking & agreements">
        <div className="row" style={{ gap: 8 }}>
          <Link href="/contracts" className="btn lime pgCompactAction">
            <Icon name="contract" size={16} />
            Open Contracts
          </Link>
          <Link href="/challenges" className="btn secondary pgCompactAction">
            Challenges <Icon name="arrow" size={15} />
          </Link>
        </div>
      </Heading>

      <nav className="row workspaceNav" aria-label="Play workspace">
        <Link href="/play" aria-current="page">
          Find a game
        </Link>
        <Link href="/contracts">Open Contracts</Link>
        <Link href="/challenges">Challenges</Link>
        <Link href="/matches">Matches &amp; Check-In</Link>
        <Link href="/courts">Court games</Link>
        <Link href="/bookings">Bookings</Link>
      </nav>

      {/* Premium Sport Context Banner */}
      <div className="pgPlayHero">
        <img
          src={sportBackdrop(sportCode)}
          alt=""
          className="pgPlayHeroImg"
          decoding="async"
        />
        <div className="pgPlayHeroScrim" />
        <div className="pgPlayHeroContent">
          <div className="pgPlayHeroLeft">
            <span className="pgPlayRulePill">
              <Icon name={isTeamSport ? "shield" : "INDIVIDUAL_SPORT"} size={13} />
              {isTeamSport
                ? "Team sport · Team leader schedules"
                : "Court sport · 1v1 / 2v2 direct"}
            </span>
            <h2>
              {activeFormat?.name || "Choose your sport"}
              {isTeamSport && (
                <span>
                  {" "}
                  · {effectiveSide}v{effectiveSide}
                </span>
              )}
            </h2>
            <p>
              {isTeamSport
                ? "No solo pickup games here — join a local team (up to 3 teams across all sports), and let your Admin, Co-Admin, or Captain lock in matches."
                : "Racket sports can be scheduled directly as 1v1 singles or 2v2 doubles without a permanent team."}
            </p>
          </div>
          {user && (
            <div className="pgCapMeter" aria-label="Active team capacity">
              <div className="between" style={{ gap: 12 }}>
                <span className="pgCapLabel">Your active teams</span>
                <strong>
                  {permanentTeamCount} / {MAX_TEAMS}
                </strong>
              </div>
              <div className="pgCapTrack">
                <span
                  style={{
                    transform: `scaleX(${Math.min(1, permanentTeamCount / MAX_TEAMS)})`,
                  }}
                />
              </div>
              <small>Max 3 permanent teams across all sports</small>
            </div>
          )}
        </div>
      </div>

      <div className="split">
        <div className="flow">
          <form
            className="card stack pgPlayForm"
            onChange={() => setRivals(undefined)}
            onSubmit={(e) => {
              e.preventDefault();
              if (step === 1) {
                if (canContinue) setStep(2);
              } else {
                submit(e.currentTarget, false);
              }
            }}
          >
            {/* Visual 3-Step Rail */}
            <ol className="pgStepper" aria-label="Match setup steps">
              {[
                { n: 1, label: "Sport & Team", icon: "shield" as const },
                { n: 2, label: "Schedule", icon: "calendar" as const },
                { n: 3, label: "Saved", icon: "checkCircle" as const },
              ].map((s) => {
                const state =
                  step === s.n ? "is-active" : step > s.n ? "is-done" : "";
                return (
                  <li key={s.n} className={`pgStepItem ${state}`}>
                    <span className="pgStepDot">
                      <Icon
                        name={step > s.n ? "check" : s.icon}
                        size={14}
                      />
                    </span>
                    <span className="pgStepLabel">{s.label}</span>
                  </li>
                );
              })}
            </ol>

            {/* STEP 1: Sport, Size, Eligible Team */}
            <div hidden={step !== 1} className="pgStepBody flow">
              <div className="flow" style={{ gap: 8 }}>
                <strong className="pgFieldTitle">Choose a sport</strong>
                <Result load={formats}>
                  {(list) => (
                    <div className="pgSportPicker" role="radiogroup" aria-label="Sport">
                      {list.map((f) => {
                        const selected = f.id === format;
                        return (
                          <button
                            key={f.id}
                            type="button"
                            role="radio"
                            aria-checked={selected}
                            className={
                              "pgSportTile" + (selected ? " is-selected" : "")
                            }
                            onClick={() => chooseFormat(f)}
                          >
                            <span className="pgSportTileIcon">
                              <Icon name={sportIcon(f.code)} size={20} />
                            </span>
                            <span className="pgSportTileText">
                              <strong>{shortSportName(f)}</strong>
                              <small>
                                {f.teamBased
                                  ? "Team sport"
                                  : f.teamSize === 2
                                    ? "Doubles"
                                    : "Singles"}
                              </small>
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </Result>
              </div>

              {!isTeamSport ? (
                <div className="pgCourtCard">
                  <div className="row" style={{ gap: 10 }}>
                    <span className="pgPromoIcon" style={{ background: "var(--soft)", color: "var(--green)" }}>
                      <Icon name={sportIcon(sportCode)} size={20} />
                    </span>
                    <div>
                      <strong>
                        {activeFormat?.name} —{" "}
                        {activeFormat?.teamSize === 1 ? "1v1 Singles" : "2v2 Doubles"}
                      </strong>
                      <p className="muted" style={{ margin: 0, fontSize: "0.86rem" }}>
                        Challenge local players directly on court sports — no permanent team required.
                      </p>
                    </div>
                  </div>
                  <Link href="/courts" className="btn lime pgCompactAction">
                    Open court matchmaking <Icon name="arrow" size={16} />
                  </Link>
                </div>
              ) : (
                <>
                  {/* Players per side with quick presets */}
                  <div className="flow" style={{ gap: 8 }}>
                    <div className="between">
                      <strong className="pgFieldTitle">Match format</strong>
                      <span className="pgMatchPill">
                        {effectiveSide}v{effectiveSide} · {effectiveSide * 2} players
                      </span>
                    </div>
                    <div className="pgPresetRow">
                      {presets.map((n) => (
                        <button
                          key={n}
                          type="button"
                          className={
                            "pgPresetChip" +
                            (effectiveSide === n ? " is-active" : "")
                          }
                          onClick={() => setSideSize(n)}
                        >
                          {n}v{n}
                        </button>
                      ))}
                      <label className="row pgCustomSide">
                        <span>Custom</span>
                        <input
                          aria-label="Players per side"
                          name="sideSize"
                          type="number"
                          value={effectiveSide}
                          onChange={(e) =>
                            setSideSize(Math.max(2, Math.min(30, Number(e.target.value) || 2)))
                          }
                          required
                          min={2}
                          max={30}
                        />
                      </label>
                    </div>
                  </div>

                  {/* Team Picker — strictly Team Leaders only, matched by sportId */}
                  <div className="flow" style={{ gap: 10 }}>
                    <div className="between">
                      <strong className="pgFieldTitle">Your team</strong>
                      <Link className="inline" href="/teams" style={{ fontSize: "0.82rem" }}>
                        Manage teams <Icon name="arrow" size={13} />
                      </Link>
                    </div>

                    {!user ? (
                      <div className="pgGuidanceCard">
                        <Icon name="shield" size={20} />
                        <div>
                          <strong>Sign in to select your team</strong>
                          <p>
                            {activeFormat?.name || "This sport"} matches are scheduled by team leaders (Admin, Co-Admin, or Captain).
                          </p>
                        </div>
                        <Link href="/login?next=play" className="btn lime pgMiniBtn">
                          Sign in
                        </Link>
                      </div>
                    ) : ledTeams.length > 0 ? (
                      <div className="pgTeamGrid" role="radiogroup" aria-label="Your eligible teams">
                        {ledTeams.map((t) => {
                          const picked = t.id === selectedTeamId;
                          return (
                            <button
                              key={t.id}
                              type="button"
                              role="radio"
                              aria-checked={picked}
                              className={
                                "pgTeamOption" + (picked ? " is-selected" : "")
                              }
                              onClick={() => setSelectedTeamId(t.id)}
                            >
                              <Crest name={t.name} src={t.logoUrl} size={42} />
                              <div className="pgTeamOptionText">
                                <div className="row" style={{ gap: 6 }}>
                                  <strong>{t.name}</strong>
                                  <span className="pgRoleTag">
                                    <Icon name="crown" size={11} />
                                    {teamRoleLabel(t.myRole)}
                                  </span>
                                </div>
                                <small>
                                  {t.sportName || activeFormat?.name} ·{" "}
                                  {t.permanentMemberCount} members · Elo {t.eloRating}
                                </small>
                              </div>
                              <span className="pgTeamCheck" aria-hidden>
                                <Icon name="checkCircle" size={20} filled={picked} />
                              </span>
                            </button>
                          );
                        })}
                      </div>
                    ) : memberOnlyTeams.length > 0 ? (
                      <div className="pgGuidanceCard is-warn">
                        <Icon name="crown" size={20} />
                        <div>
                          <strong>Ask your team leader to schedule</strong>
                          <p>
                            You’re a member of{" "}
                            <strong>
                              {memberOnlyTeams.map((t) => t.name).join(", ")}
                            </strong>
                            . Only an <strong>Admin, Co-Admin, or Captain</strong> can set matches for the team.
                          </p>
                          <div className="row" style={{ gap: 8, marginTop: 8 }}>
                            <Link href="/teams" className="btn secondary pgMiniBtn">
                              Open team
                            </Link>
                            <Link
                              href={`/messages`}
                              className="btn pgMiniBtn"
                            >
                              Message squad
                            </Link>
                          </div>
                        </div>
                      </div>
                    ) : (
                      <div className="pgGuidanceCard">
                        <Icon name="users" size={22} />
                        <div className="flow" style={{ gap: 8, width: "100%" }}>
                          <div>
                            <strong>
                              Join a local {activeFormat?.name || "team"} squad first
                            </strong>
                            <p>
                              Solo play isn’t available for {activeFormat?.name || "team sports"}. Join a local team (you can join up to{" "}
                              <strong>{MAX_TEAMS} active teams</strong> across all sports — currently{" "}
                              <strong>
                                {permanentTeamCount}/{MAX_TEAMS}
                              </strong>
                              ), and your team leader schedules the match.
                            </p>
                          </div>
                          {otherSportTeams.length > 0 && (
                            <div className="flow" style={{ gap: 6 }}>
                              <small className="muted">
                                You already lead/belong to teams in another sport:
                              </small>
                              <div className="row" style={{ gap: 6 }}>
                                {otherSportTeams.map((ot) => {
                                  const matchFmt = formatList.find((f) =>
                                    teamMatchesFormat(ot, f),
                                  );
                                  return matchFmt ? (
                                    <button
                                      key={ot.id}
                                      type="button"
                                      className="pgSwitchTeamChip"
                                      onClick={() => chooseFormat(matchFmt)}
                                    >
                                      <Icon name={sportIcon(matchFmt.code)} size={13} />
                                      Switch to {matchFmt.name} · {ot.name}
                                    </button>
                                  ) : null;
                                })}
                              </div>
                            </div>
                          )}
                          <div className="row" style={{ gap: 8 }}>
                            <Link
                              href={`/find?sport=${sportCode}&open=true`}
                              className="btn lime pgMiniBtn"
                            >
                              <Icon name="search" size={14} />
                              Find local {activeFormat?.name} teams
                            </Link>
                            {permanentTeamCount < MAX_TEAMS ? (
                              <Link
                                href="/teams"
                                className="btn secondary pgMiniBtn"
                              >
                                <Icon name="plus" size={14} />
                                Create a team
                              </Link>
                            ) : (
                              <small className="muted">
                                Team limit reached ({MAX_TEAMS}/{MAX_TEAMS}).
                              </small>
                            )}
                          </div>
                        </div>
                      </div>
                    )}
                  </div>

                  {/* Style of Play Cards */}
                  <div className="flow" style={{ gap: 8 }}>
                    <strong className="pgFieldTitle">Style of play</strong>
                    <div className="pgIntentGrid" role="radiogroup" aria-label="Style of play">
                      {(
                        [
                          {
                            id: "FRIENDLY",
                            title: "Friendly",
                            desc: "Casual match, no Elo impact",
                            icon: "friendly" as const,
                          },
                          {
                            id: "RANKED",
                            title: "Ranked",
                            desc: "Verified official district Elo",
                            icon: "cup" as const,
                          },
                          {
                            id: "PRACTICE",
                            title: "Practice",
                            desc: "Warm-up or scrimmage",
                            icon: "bolt" as const,
                          },
                        ] as const
                      ).map((opt) => {
                        const active = intent === opt.id;
                        return (
                          <button
                            key={opt.id}
                            type="button"
                            role="radio"
                            aria-checked={active}
                            className={
                              "pgIntentCard" + (active ? " is-active" : "")
                            }
                            onClick={() => setIntent(opt.id)}
                          >
                            <Icon name={opt.icon} size={18} />
                            <div>
                              <strong>{opt.title}</strong>
                              <small>{opt.desc}</small>
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  {user ? (
                    <button
                      type="submit"
                      className="btn lime pgContinueBtn"
                      disabled={!canContinue}
                    >
                      Continue to schedule <Icon name="arrow" size={16} />
                    </button>
                  ) : (
                    <Link
                      href="/login?next=play"
                      className="btn lime pgContinueBtn"
                    >
                      Sign in to continue
                    </Link>
                  )}
                </>
              )}
            </div>

            {/* STEP 2: Window, District, Budget, Compare Rivals */}
            <div hidden={step !== 2} className="pgStepBody flow">
              {activeTeam && (
                <div className="pgSelectedSummary">
                  <Crest name={activeTeam.name} src={activeTeam.logoUrl} size={36} />
                  <div>
                    <strong>{activeTeam.name}</strong>
                    <small>
                      {activeFormat?.name} · {effectiveSide}v{effectiveSide} ·{" "}
                      {label(intent)}
                    </small>
                  </div>
                  <button
                    type="button"
                    className="inline"
                    onClick={() => setStep(1)}
                  >
                    Change
                  </button>
                </div>
              )}

              <div className="two">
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
                  Date (IST)
                  <input
                    type="date"
                    required
                    min={istDay()}
                    name="date"
                    defaultValue={istDay(1)}
                  />
                </label>
              </div>
              <div className="two">
                <label>
                  From (IST)
                  <input required type="time" name="start" defaultValue="18:00" />
                </label>
                <label>
                  Until (IST)
                  <input required type="time" name="end" defaultValue="21:00" />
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

              <details className="pgSoftDetails">
                <summary>Optional squad notes</summary>
                <div className="flow">
                  <label>
                    Preferred position to fill
                    <input name="position" maxLength={40} placeholder="e.g. Goalkeeper, All-rounder" />
                  </label>
                  {activeFormat?.supportsGoalkeeper && (
                    <label className="row">
                      <input name="keeper" type="checkbox" /> I can play
                      goalkeeper
                    </label>
                  )}
                </div>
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
                  type="submit"
                  className="btn lime"
                  disabled={a.busy || !districts.data?.length || !activeTeam}
                >
                  {a.busy ? "Saving…" : "Save team request"}
                </button>
              </div>

              <details className="pgSoftDetails">
                <summary>Compare compatible rival teams</summary>
                <div className="flow">
                  <button
                    className="btn secondary pgMiniBtn"
                    type="button"
                    disabled={a.busy || !activeTeam}
                    onClick={(e) => {
                      const form = e.currentTarget.form!;
                      if (form.reportValidity()) submit(form, true);
                    }}
                  >
                    <Icon name="findOpponent" size={15} />
                    Find compatible rivals for {activeTeam?.name}
                  </button>
                  {rivals &&
                    (!rivals.length ? (
                      <small className="muted">No rivals in range right now.</small>
                    ) : (
                      rivals.map((r) => (
                        <div className="item compact" key={r.teamId}>
                          <div className="between">
                            <div className="row" style={{ gap: 8 }}>
                              <Crest name={r.name} size={32} />
                              <strong>{r.name}</strong>
                            </div>
                            <span className="pgMatchPill">{r.totalScore}/100</span>
                          </div>
                          <progress
                            value={r.totalScore}
                            max={100}
                            aria-label="Compatibility"
                          />
                          <small className="muted">{r.explanation}</small>
                        </div>
                      ))
                    ))}
                  <small className="muted">
                    Distances use district centres. Confirm timing directly with opponents.
                  </small>
                </div>
              </details>
            </div>

            {/* STEP 3: Confirmation */}
            {step === 3 && result && (
              <div className="pgStepBody pgSavedCard" role="status">
                <div className="pgSavedIcon">
                  <Icon name="checkCircle" size={32} filled />
                </div>
                <div className="row" style={{ gap: 8 }}>
                  <Status value={result.status} />
                  <strong>
                    {result.format}
                    {result.playersPerSide
                      ? ` · ${result.playersPerSide}v${result.playersPerSide}`
                      : ""}
                  </strong>
                </div>
                <h3>
                  Estimated {formatInr(result.budgetEstimate.perPersonMaxPaise)}{" "}
                  per player
                </h3>
                <p className="muted" style={{ margin: 0 }}>
                  {result.budgetEstimate.requiredPlayers} players ·{" "}
                  {result.budgetEstimate.budgetFeasibleAtFormatSize
                    ? "Within budget"
                    : "Over budget"}{" "}
                  · Separate from venue quotes.
                </p>
                {!result.matchingOpenChallenges.length ? (
                  <small className="muted">
                    No open challenges overlap this window yet — you’ll be notified when one opens.
                  </small>
                ) : (
                  <div className="flow" style={{ width: "100%" }}>
                    {result.matchingOpenChallenges.map((c) => (
                      <Link
                        key={c.challengeId}
                        href="/challenges"
                        className="pgRailLink"
                      >
                        <Icon name="challenge" size={16} />
                        <span>
                          {c.challengeRef} · {formatIst(c.startAt)} ·{" "}
                          {formatInr(c.opponentSharePaise)} share
                        </span>
                        <Icon name="arrow" size={14} />
                      </Link>
                    ))}
                  </div>
                )}
                <div className="row">
                  <button
                    type="button"
                    className="btn secondary"
                    onClick={() => setStep(1)}
                  >
                    New request
                  </button>
                  <Link href="/contracts" className="btn lime">
                    Browse Open Contracts
                  </Link>
                </div>
              </div>
            )}

            <Feedback state={a} />
          </form>
        </div>

        {/* Right Side Rail */}
        <aside className="flow">
          {user ? (
            <>
              <Proposals />
              <section className="card flow">
                <div className="row" style={{ gap: 8 }}>
                  <Icon name="clock" size={17} />
                  <h2 style={{ fontSize: "1.05rem" }}>Recent requests</h2>
                </div>
                <Result load={requests} empty="Your team requests will appear here.">
                  {(list) =>
                    list.slice(0, 5).map((r) => (
                      <div key={r.id} className="item compact">
                        <div className="between">
                          <Status value={r.status} />
                          <small className="muted">
                            {r.playersPerSide
                              ? `${r.playersPerSide}v${r.playersPerSide}`
                              : "Team"}
                          </small>
                        </div>
                        <strong style={{ fontSize: "0.9rem" }}>
                          {label(r.intent)}
                          {r.entryMode === "TEAM"
                            ? " · Team match"
                            : r.groupSize > 1
                              ? ` · Group of ${r.groupSize}`
                              : ""}
                        </strong>
                        <small className="muted">{formatIst(r.windowStartAt)}</small>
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
                Lead your
                <br />
                next match.
              </h2>
            </div>
          )}

          <div className="card compact flow pgClipsPromo">
            <strong style={{ fontSize: "0.92rem" }}>Quick shortcuts</strong>
            <Link href="/find?open=true" className="pgDarkLink">
              <Icon name="findOpponent" size={16} />
              <span>Find local teams to join</span>
              <Icon name="arrow" size={14} />
            </Link>
            <Link href="/teams" className="pgDarkLink">
              <Icon name="users" size={16} />
              <span>Manage your squads ({permanentTeamCount}/{MAX_TEAMS})</span>
              <Icon name="arrow" size={14} />
            </Link>
            <Link href="/matches" className="pgDarkLink">
              <Icon name="matchCentre" size={16} />
              <span>Match Centre &amp; check-in</span>
              <Icon name="arrow" size={14} />
            </Link>
          </div>
        </aside>
      </div>
    </>
  );
}
