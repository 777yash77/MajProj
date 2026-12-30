"use client";
import dynamic from "next/dynamic";
import { Gallery, preparePhoto } from "@/components/SportPhoto";
import { Applications } from "@/components/Applications";
import { Suspense, useRef, useState } from "react";
import { useSearchParams } from "next/navigation";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import { apiFetch } from "@/lib/api";
import {
  Named,
  Page,
  Team,
  Fixture,
  Standing,
  send,
  useAction,
  useData,
  fields,
} from "@/lib/data";
import { formatInr, formatIst } from "@/lib/api";
import {
  Crest,
  Feedback,
  Heading,
  Icon,
  Options,
  Result,
  Status,
  Tier,
} from "@/components/ui";

type Club = Named & {
  ownerUserId: string;
  teamIds: string[];
  distinctActivePlayers: number;
  aggregateRosterCapacity: number;
  description: string;
};
type Plan = Named & {
  code: string;
  monthlyPricePaise: number;
  rosterCapacity: number;
  clubPlan: boolean;
};
type Member = {
  userId: string;
  displayName: string;
  avatarUrl?: string;
  role: string;
  permanent: boolean;
  isBetaBot?: boolean;
};
type Detail = {
  team: Team;
  activeMembers: Member[];
  planCode: string;
  rosterCapacity: number;
  rosterUsed: number;
};

const ROLE_LABEL: Record<string, string> = {
  ADMIN: "Admin",
  CO_ADMIN: "Co-admin",
  CAPTAIN: "Captain",
  MEMBER: "Member",
  GUEST: "Guest",
};

const TeamAlbums=dynamic(()=>import("@/components/TeamAlbums"));
export default function Teams() {
  return (
    <Suspense>
      <Directory />
    </Suspense>
  );
}

function Directory() {
  const params = useSearchParams();
  const { user } = useAuth();
  const id = params.get("id");
  const [page, next] = useState(0);
  const teams = useData<Page<Team>>("/teams?page=" + page);
  const mine = useData<Team[]>(user ? "/teams/mine" : null);
  const clubs = useData<Club[]>(user ? "/clubs" : null);
  const plans = useData<Plan[]>("/subscriptions/plans");
  const formats =
    useData<(Named & { code: string; teamBased: boolean })[]>("/sports/formats");
  const districts = useData<Named[]>("/districts");
  const a = useAction();

  function create(form: HTMLFormElement, club = false) {
    const data = fields(form);
    a.run(async () => {
      const t = await send<Named>(club ? "/clubs" : "/teams", {
        ...data,
        clubId: data.clubId || undefined,
      });
      teams.reload();
      mine.reload();
      clubs.reload();
      form.reset();
      return club
        ? t.name + " created."
        : t.name + " created with an automatic squad group chat.";
    });
  }

  return (
    <>
      <Heading title="Teams & clubs" kicker="Local directory">
        <div className="row">
          <Link href="/find" className="btn secondary">
            Find teams
          </Link>
          <Link href="/challenges" className="btn">
            Challenges
          </Link>
        </div>
      </Heading>
      {id && <Profile key={id} id={id} plans={plans.data || []} />}
      <div className="split">
        <div className="stack">
          {user && (
            <section className="card flow">
              <h2>My teams</h2>
              <Result load={mine} empty="Choose a squad below to apply.">
                {(list) => (
                  <div className="row">
                    {list.map((t) => (
                      <Link
                        key={t.id}
                        className="btn secondary"
                        href={"/teams?id=" + t.id}
                      >
                        <Crest name={t.name} src={t.logoUrl} size={24} />
                        {t.name}
                      </Link>
                    ))}
                  </div>
                )}
              </Result>
            </section>
          )}
          <Result load={teams}>
            {(d) => (
              <>
                <div className="tiles">
                  {d.items.map((t) => (
                    <Link
                      className="card flow"
                      key={t.id}
                      href={"/teams?id=" + t.id}
                    >
                      <div className="row">
                        <Crest name={t.name} src={t.logoUrl} />
                        <div>
                          <h3>{t.name}</h3>
                          {t.tagline && <small>{t.tagline}</small>}
                        </div>
                      </div>
                      <p>{t.bio || "No team bio yet."}</p>
                      <div className="between">
                        <strong>{t.eloRating} Elo</strong>
                        <Status
                          value={t.recruitmentOpen ? "Recruiting" : t.status}
                        />
                      </div>
                    </Link>
                  ))}
                </div>
                {d.totalPages > 1 && (
                  <div className="between">
                    <button
                      className="btn"
                      disabled={!page}
                      onClick={() => next(page - 1)}
                    >
                      Previous
                    </button>
                    {page + 1}/{d.totalPages}
                    <button
                      className="btn"
                      disabled={page + 1 >= d.totalPages}
                      onClick={() => next(page + 1)}
                    >
                      Next
                    </button>
                  </div>
                )}
              </>
            )}
          </Result>
          {user && (
            <Result load={clubs} empty="No clubs yet.">
              {(list) =>
                list.map((c) => (
                  <section key={c.id} className="card compact">
                    <h2>{c.name}</h2>
                    <p>{c.description}</p>
                    <small>
                      {c.distinctActivePlayers} / {c.aggregateRosterCapacity}{" "}
                      distinct players · {c.teamIds.length} teams
                    </small>
                    <div className="row">
                      {c.teamIds.map((tid, i) => (
                        <Link
                          key={tid}
                          className="btn secondary"
                          href={"/teams?id=" + tid}
                        >
                          {teams.data?.items.find((t) => t.id === tid)?.name ||
                            "Team " + (i + 1)}
                        </Link>
                      ))}
                    </div>
                  </section>
                ))
              }
            </Result>
          )}
        </div>
        <aside className="flow">
          <Feedback state={a} />
          {user ? (
            [false, true].map((club) => (
              <details
                open={!club && params.get("goal") === "CREATE"}
                className="card"
                key={String(club)}
              >
                <summary>Create a {club ? "club" : "team"}</summary>
                <form
                  className="flow"
                  onSubmit={(e) => {
                    e.preventDefault();
                    create(e.currentTarget, club);
                  }}
                >
                  <label>
                    Name
                    <input required name="name" maxLength={70} />
                  </label>
                  <label>
                    District
                    <select required name="districtId">
                      <Options items={districts.data} />
                    </select>
                  </label>
                  {!club && (
                    <>
                      <label>
                        Sport
                        <select
                          key={formats.data?.length}
                          defaultValue={
                            formats.data?.find((f) =>
                              f.code.startsWith(
                                params.get("sport") || "FOOTBALL",
                              ),
                            )?.id
                          }
                          required
                          name="sportFormatId"
                        >
                          <Options
                            items={formats.data?.filter((f) => f.teamBased)}
                          />
                        </select>
                      </label>
                      <label>
                        Parent club
                        <select name="clubId">
                          <option value="">Independent</option>
                          <Options
                            items={clubs.data?.filter(
                              (c) => c.ownerUserId === user.userId,
                            )}
                          />
                        </select>
                      </label>
                      <small>
                        You become the team <strong>Admin</strong> (able to appoint up to 2 Co-admins
                        and 2 Captains). A squad group chat is created automatically.
                      </small>
                    </>
                  )}
                  <button className="btn lime" disabled={a.busy}>
                    Create {club ? "club" : "team"}
                  </button>
                </form>
              </details>
            ))
          ) : (
            <Link className="btn" href="/login">
              Sign in to join or create
            </Link>
          )}
          <section className="card flow">
            <h2>Roster plans</h2>
            <Result load={plans}>
              {(list) => (
                <table>
                  <thead>
                    <tr>
                      <th>Plan</th>
                      <th>Monthly</th>
                      <th>Players</th>
                    </tr>
                  </thead>
                  <tbody>
                    {[...list]
                      .sort((a, b) => a.monthlyPricePaise - b.monthlyPricePaise)
                      .map((p) => (
                      <tr key={p.code}>
                        <td>{p.name}</td>
                        <td>{formatInr(p.monthlyPricePaise)}</td>
                        <td>
                          {p.rosterCapacity}
                          {p.clubPlan ? " across teams" : ""}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </Result>
            <small>
              Test mode · No charges or ranking benefits. Permanent memberships
              are limited to three teams across sports.
            </small>
          </section>
        </aside>
      </div>
    </>
  );
}

type ProfileTab = "OVERVIEW" | "ROSTER" | "MATCHES" | "GALLERY" | "MANAGE";
type ManageSection = "BRANDING" | "RECRUITMENT" | "LEADERSHIP" | "PLAN";

function Profile({ id, plans }: { id: string; plans: Plan[] }) {
  const { user } = useAuth();
  const sports = useData<(Named & { code: string })[]>("/sports/formats");
  const info = useData<Detail>("/teams/" + encodeURIComponent(id));
  const board = useData<Standing[]>(id ? "/standings?teamId="+id : null);
  const rank = board.data?.find((r) => r.teamId === id);
  const badges = useData<
    { badgeCode: string; reason: string; awardedAt: string }[]
  >("/standings/teams/" + encodeURIComponent(id) + "/badges");
  const games = useData<Fixture[]>(user ? "/fixtures" : null);
  const a = useAction();
  const logoInput = useRef<HTMLInputElement>(null);
  const [tab, setTab] = useState<ProfileTab>("OVERVIEW");
  const [section, setSection] = useState<ManageSection>("BRANDING");
  const fixtures = games.data?.filter(
    (f) => f.homeTeamId === id || f.awayTeamId === id,
  );

  return (
    <Result load={info}>
      {({ team: t, activeMembers, rosterCapacity, rosterUsed, planCode }) => {
        const isAdmin =
          user?.userId === t.adminUserId || user?.userId === t.captainUserId;
        const coAdminCount = activeMembers.filter((m) => m.role === "CO_ADMIN").length;
        const captainCount = activeMembers.filter((m) => m.role === "CAPTAIN").length;
        const leaders = activeMembers.filter((m) =>
          ["ADMIN", "CO_ADMIN", "CAPTAIN"].includes(m.role),
        );
        const sportCode =
          sports.data?.find((s) => s.id === t.sportFormatId)?.code || "FOOTBALL";
        const sportAsset = sportCode.startsWith("CRICKET")
          ? "CRICKET"
          : sportCode.startsWith("VOLLEYBALL")
            ? "VOLLEYBALL"
            : sportCode.startsWith("BASKETBALL")
              ? "BASKETBALL"
              : sportCode.startsWith("BADMINTON")
                ? "BADMINTON"
                : sportCode.startsWith("TENNIS")
                  ? "TENNIS"
                  : "FOOTBALL";
        const decided = t.stats.wins + t.stats.draws + t.stats.losses;
        const winRate =
          decided > 0 ? Math.round((t.stats.wins * 100) / decided) : 0;
        const capPct =
          rosterCapacity > 0
            ? Math.min(100, Math.round((rosterUsed * 100) / rosterCapacity))
            : 0;
        const isMember =
          !!user && activeMembers.some((m) => m.userId === user.userId);
        const roleTagClass = (role: string) =>
          role === "ADMIN"
            ? "pgRoleTag is-admin"
            : role === "CAPTAIN"
              ? "pgRoleTag is-captain"
              : role === "MEMBER" || role === "GUEST"
                ? "pgRoleTag is-muted"
                : "pgRoleTag";

        return (
          <section className="card pgTeamCard" aria-label={t.name + " team profile"}>
            {/* Full-bleed FotMob / Strava Club inspired Hero Masthead */}
            <header
              className="pgTeamHero"
              style={{ backgroundImage: `url(/${sportAsset}.webp)` }}
            >
              <div className="pgTeamHeroInner">
                <div className="pgTeamIdentity">
                  <div className="pgTeamCrestFrame">
                    <Crest name={t.name} src={t.logoUrl} size={76} />
                  </div>
                  <div style={{ minWidth: 0 }}>
                    <div className="row" style={{ gap: 8, marginBottom: 6 }}>
                      <span
                        className={
                          t.recruitmentOpen
                            ? "pgHeroPill is-open"
                            : "pgHeroPill"
                        }
                      >
                        {t.recruitmentOpen ? "Recruiting" : "Roster closed"}
                      </span>
                      <span className="pgHeroPill">
                        {sportCode.replace(/_/g, " ")}
                      </span>
                      {rank && (
                        <span className="pgHeroPill">
                          {rank.provisional ? "Provisional" : "#"+rank.rank}
                        </span>
                      )}
                      {rank && !rank.provisional && <Tier tier={rank.tier} />}
                    </div>
                    <h2 className="pgTeamTitle">{t.name}</h2>
                    {t.tagline && (
                      <p className="pgTeamTagline">{t.tagline}</p>
                    )}
                    <div className="pgTeamMeta">
                      <span>{t.publicTeamId}</span>
                      {t.homeGround && (
                        <span className="row" style={{ gap: 4 }}>
                          <Icon name="pin" size={14} />
                          {t.homeGround}
                        </span>
                      )}
                      {t.jerseyColor && (
                        <span className="row" style={{ gap: 5 }}>
                          {t.jerseyColor.startsWith("#") && (
                            <span
                              className="pgKitSwatch"
                              style={{ background: t.jerseyColor }}
                              aria-hidden
                            />
                          )}
                          Kit {t.jerseyColor}
                        </span>
                      )}
                    </div>
                  </div>
                </div>

                <div className="pgTeamHeroActions">
                  {user && isMember && (
                    <Link href="/messages" className="btn ghost-dark">
                      <Icon name="chat" size={16} /> Squad chat
                    </Link>
                  )}
                  <Link href="/contracts" className="btn ghost-dark">
                    <Icon name="contract" size={16} /> Open contract
                  </Link>
                  {user && t.recruitmentOpen && !isMember && (
                    <button
                      type="button"
                      className="btn lime"
                      disabled={a.busy}
                      onClick={() =>
                        a.run(async () => {
                          await send("/teams/" + id + "/applications", {});
                          return "Application sent to team leadership.";
                        })
                      }
                    >
                      Apply to join
                    </button>
                  )}
                  {t.canManage && (
                    <button
                      type="button"
                      className="btn lime"
                      onClick={() => {
                        setTab("MANAGE");
                        setSection("BRANDING");
                      }}
                    >
                      <Icon name="settings" size={16} /> Manage
                    </button>
                  )}
                </div>
              </div>
            </header>

            {/* Hairline-divided Metric Strip (FACEIT / Sofascore style) */}
            <div className="pgStatStrip" id="stats">
              <div className="pgStatCell">
                <small>Elo rating</small>
                <strong>{t.eloRating}</strong>
              </div>
              <div className="pgStatCell">
                <small>Verified games</small>
                <strong>{t.stats.playedGames}</strong>
              </div>
              <div className="pgStatCell">
                <small>Record (W–D–L)</small>
                <span className="pgWdl">
                  <span className="is-w">{t.stats.wins}</span>–
                  <span className="is-d">{t.stats.draws}</span>–
                  <span className="is-l">{t.stats.losses}</span>
                </span>
              </div>
              <div className="pgStatCell">
                <small>Win rate</small>
                <strong>{decided > 0 ? `${winRate}%` : "—"}</strong>
              </div>
              <div className="pgStatCell">
                <small>Roster cap</small>
                <strong>
                  {rosterUsed}/{rosterCapacity}
                </strong>
                <div className="pgCompletionBar" style={{ height: 5 }}>
                  <div
                    className="pgCompletionFill"
                    style={{ width: `${capPct}%` }}
                  />
                </div>
              </div>
              <div className="pgStatCell">
                <small>Admin losses</small>
                <strong>{t.stats.adminLosses}</strong>
              </div>
            </div>

            {/* Real Interactive Tab Bar */}
            <div className="pgTeamTabs" role="tablist" aria-label="Team sections">
              {(
                [
                  ["OVERVIEW", "Overview", null],
                  ["ROSTER", "Roster", rosterUsed],
                  ["MATCHES", "Matches", fixtures?.length || 0],
                  ["GALLERY", "Gallery", null],
                  ...(t.canManage
                    ? ([["MANAGE", "Manage team", null]] as const)
                    : []),
                ] as const
              ).map(([key, labelText, count]) => (
                <button
                  key={key}
                  type="button"
                  role="tab"
                  className="pgTeamTab"
                  aria-selected={tab === key}
                  onClick={() => setTab(key)}
                >
                  {labelText}
                  {count !== null && (
                    <span className="pgTeamTabCount">{count}</span>
                  )}
                </button>
              ))}
            </div>

            <div className="pgTeamBody">
              <Feedback state={a} />

              {tab === "OVERVIEW" && (
                <div className="pgTeamOverviewGrid">
                  <div className="stack">
                    <div className="pgSubCard">
                      <div className="pgSubCardHeader">
                        <h3>About {t.name}</h3>
                        <span className="rolePill">{planCode}</span>
                      </div>
                      <p style={{ margin: 0 }}>
                        {t.bio ||
                          "No team description yet. Team leadership can add squad culture, regular timings, and home ground details from Manage team."}
                      </p>
                      {t.canManage && !t.bio && (
                        <button
                          type="button"
                          className="btn secondary"
                          style={{ width: "fit-content" }}
                          onClick={() => {
                            setTab("MANAGE");
                            setSection("BRANDING");
                          }}
                        >
                          <Icon name="edit" size={15} /> Add team bio &amp; photo
                        </button>
                      )}
                    </div>

                    <div className="pgSubCard">
                      <div className="pgSubCardHeader">
                        <h3>Leadership ({leaders.length})</h3>
                        <button
                          type="button"
                          className="inline"
                          onClick={() => setTab("ROSTER")}
                        >
                          Full roster ({rosterUsed}) →
                        </button>
                      </div>
                      <div className="pgRosterGrid">
                        {leaders.map((m) => (
                          <Link
                            key={m.userId}
                            href={"/profile?id=" + m.userId}
                            className="pgMemberCard"
                          >
                            <div className="pgMemberMain">
                              <Crest name={m.displayName} src={m.avatarUrl} size={36} />
                              <div style={{ minWidth: 0 }}>
                                <strong>{m.displayName}</strong>
                                {m.isBetaBot && (
                                  <span className="pgMemberMeta">
                                    <span className="pgBotTag">Beta Bot User</span>
                                  </span>
                                )}
                              </div>
                            </div>
                            <span className={roleTagClass(m.role)}>
                              {ROLE_LABEL[m.role] || m.role}
                            </span>
                          </Link>
                        ))}
                      </div>
                    </div>

                    <div className="pgSubCard">
                      <div className="pgSubCardHeader">
                        <h3>Fixtures &amp; form</h3>
                        <button
                          type="button"
                          className="inline"
                          onClick={() => setTab("MATCHES")}
                        >
                          View all →
                        </button>
                      </div>
                      {fixtures?.length ? (
                        fixtures.slice(0, 4).map((f) => (
                          <Link
                            href={"/matches?id=" + f.id}
                            key={f.id}
                            className="pgFixtureRow"
                          >
                            <div>
                              <strong>
                                {f.homeTeamName}{" "}
                                {f.status === "VERIFIED"
                                  ? `${f.homeScore}–${f.awayScore}`
                                  : "vs"}{" "}
                                {f.awayTeamName}
                              </strong>
                              <small style={{ display: "block" }}>
                                {formatIst(f.startAt)}
                              </small>
                            </div>
                            <Status value={f.status} />
                          </Link>
                        ))
                      ) : (
                        <div className="pgEmptyAction">
                          <Icon name="calendar" size={24} />
                          <strong>
                            {user
                              ? "No fixtures scheduled yet"
                              : "Sign in to view team fixtures"}
                          </strong>
                          <small className="muted">
                            {user
                              ? "Publish an open contract or challenge a nearby team to book your next match."
                              : "Verified schedules and results are visible to signed-in players."}
                          </small>
                          {user && (
                            <div className="row" style={{ gap: 8, marginTop: 4 }}>
                              <Link href="/contracts" className="btn lime">
                                Create contract
                              </Link>
                              <Link href="/challenges" className="btn secondary">
                                Browse challenges
                              </Link>
                            </div>
                          )}
                        </div>
                      )}
                    </div>
                  </div>

                  <aside className="stack">
                    <div className="pgSubCard">
                      <div className="pgSubCardHeader">
                        <h3>Matchday hub</h3>
                      </div>
                      <div className="pgQuickActionGrid">
                        <Link href="/matches" className="pgQuickTile">
                          <Icon name="matchCompleted" size={18} />
                          Match centre
                        </Link>
                        <Link href="/messages" className="pgQuickTile">
                          <Icon name="chat" size={18} />
                          Squad chat
                        </Link>
                        <Link href="/contracts" className="pgQuickTile">
                          <Icon name="contract" size={18} />
                          Contracts
                        </Link>
                        <Link href="/challenges" className="pgQuickTile">
                          <Icon name="bolt" size={18} />
                          Challenges
                        </Link>
                      </div>
                    </div>

                    <div className="pgSubCard">
                      <div className="pgSubCardHeader">
                        <h3>Achievements</h3>
                      </div>
                      <Result
                        load={badges}
                        empty={
                          badges.data?.length === 0 ? "No badges yet." : undefined
                        }
                      >
                        {(list) =>
                          list.length ? (
                            <div className="flow" style={{ gap: 10 }}>
                              {list.map((b) => (
                                <div
                                  className="pgMemberCard"
                                  key={b.badgeCode + b.awardedAt}
                                >
                                  <div>
                                    <strong>{b.reason}</strong>
                                    <small style={{ display: "block" }}>
                                      {formatIst(b.awardedAt)}
                                    </small>
                                  </div>
                                  <Icon name="medal" size={18} />
                                </div>
                              ))}
                            </div>
                          ) : (
                            <div className="pgEmptyAction">
                              <Icon name="medal" size={24} />
                              <strong>First emblem ahead</strong>
                              <small className="muted">
                                Play 4 verified games in 30 days to earn Active Team.
                              </small>
                            </div>
                          )
                        }
                      </Result>
                    </div>

                    <div className="pgSubCard">
                      <div className="pgSubCardHeader">
                        <h3>Team gallery</h3>
                        <button
                          type="button"
                          className="inline"
                          onClick={() => setTab("GALLERY")}
                        >
                          Open →
                        </button>
                      </div>
                      <Gallery team={t.id} />
                    </div>
                  </aside>
                </div>
              )}

              {tab === "ROSTER" && (
                <div className="stack" id="roster">
                  <div className="pgSubCardHeader">
                    <div>
                      <h3 style={{ margin: 0 }}>
                        Active squad · {rosterUsed}/{rosterCapacity}
                      </h3>
                      <small className="muted">
                        Co-admins: {coAdminCount}/2 · Captains: {captainCount}/2 · Plan:{" "}
                        <strong>{planCode}</strong>
                      </small>
                    </div>
                    {t.canManage && (
                      <button
                        type="button"
                        className="btn secondary"
                        onClick={() => {
                          setTab("MANAGE");
                          setSection("LEADERSHIP");
                        }}
                      >
                        <Icon name="users" size={15} /> Manage roles
                      </button>
                    )}
                  </div>
                  <div className="pgRosterGrid">
                    {activeMembers.map((m) => (
                      <Link
                        className="pgMemberCard"
                        href={"/profile?id=" + m.userId}
                        key={m.userId}
                      >
                        <span className="pgMemberMain">
                          <Crest name={m.displayName} src={m.avatarUrl} size={40} />
                          <span style={{ minWidth: 0 }}>
                            <strong>{m.displayName}</strong>
                            <span className="pgMemberMeta">
                              <span>{m.permanent ? "Permanent" : "Guest"}</span>
                              {m.isBetaBot && (
                                <span className="pgBotTag">Beta Bot User</span>
                              )}
                            </span>
                          </span>
                        </span>
                        <span className={roleTagClass(m.role)}>
                          {ROLE_LABEL[m.role] || m.role}
                        </span>
                      </Link>
                    ))}
                  </div>
                  {rosterUsed < 5 && (
                    <div className="pgEmptyAction">
                      <Icon name="users" size={24} />
                      <strong>Build out your squad</strong>
                      <small className="muted">
                        Invite local players or publish recruitment details so athletes nearby can apply.
                      </small>
                      <div className="row" style={{ gap: 8 }}>
                        <Link href="/find" className="btn secondary">
                          Discover players
                        </Link>
                        {t.canManage && (
                          <button
                            type="button"
                            className="btn lime"
                            onClick={() => {
                              setTab("MANAGE");
                              setSection("RECRUITMENT");
                            }}
                          >
                            Recruitment settings
                          </button>
                        )}
                      </div>
                    </div>
                  )}
                </div>
              )}

              {tab === "MATCHES" && (
                <div className="stack">
                  <div className="pgSubCardHeader">
                    <h3 style={{ margin: 0 }}>All fixtures &amp; results</h3>
                    <div className="row" style={{ gap: 8 }}>
                      <Link href="/matches" className="btn secondary">
                        Match centre
                      </Link>
                      <Link href="/contracts" className="btn lime">
                        Open contracts
                      </Link>
                    </div>
                  </div>
                  {fixtures?.length ? (
                    fixtures.map((f) => (
                      <Link
                        href={"/matches?id=" + f.id}
                        key={f.id}
                        className="pgFixtureRow"
                      >
                        <div>
                          <strong>
                            {f.homeTeamName}{" "}
                            {f.status === "VERIFIED"
                              ? `${f.homeScore}–${f.awayScore}`
                              : "vs"}{" "}
                            {f.awayTeamName}
                          </strong>
                          <small style={{ display: "block" }}>
                            {formatIst(f.startAt)}
                          </small>
                        </div>
                        <Status value={f.status} />
                      </Link>
                    ))
                  ) : (
                    <div className="pgEmptyAction">
                      <Icon name="calendar" size={26} />
                      <strong>
                        {user
                          ? "No fixtures yet for " + t.name
                          : "Sign in to view fixtures"}
                      </strong>
                      <small className="muted">
                        Start a friendly or competitive fixture through Open Contracts or Challenges.
                      </small>
                    </div>
                  )}
                </div>
              )}

              {tab === "GALLERY" && (
                <div className="stack">
                  <h3 style={{ margin: 0 }}>Team photo gallery</h3>
                  {user&&<TeamAlbums key={user.userId+t.id} team={t.id} manage={!!t.canManage}/>}
                  <Gallery team={t.id} />
                </div>
              )}

              {tab === "MANAGE" && t.canManage && (
                <div className="pgManageLayout">
                  <nav className="pgManageRail" aria-label="Team management sections">
                    <button
                      type="button"
                      className="pgManageBtn"
                      aria-pressed={section === "BRANDING"}
                      onClick={() => setSection("BRANDING")}
                    >
                      <Icon name="edit" size={16} /> Profile &amp; branding
                    </button>
                    <button
                      type="button"
                      className="pgManageBtn"
                      aria-pressed={section === "RECRUITMENT"}
                      onClick={() => setSection("RECRUITMENT")}
                    >
                      <Icon name="users" size={16} /> Requests &amp; recruiting
                    </button>
                    {isAdmin && (
                      <button
                        type="button"
                        className="pgManageBtn"
                        aria-pressed={section === "LEADERSHIP"}
                        onClick={() => setSection("LEADERSHIP")}
                      >
                        <Icon name="verify" size={16} /> Leadership roles
                      </button>
                    )}
                    {!t.clubId && isAdmin && (
                      <button
                        type="button"
                        className="pgManageBtn"
                        aria-pressed={section === "PLAN"}
                        onClick={() => setSection("PLAN")}
                      >
                        <Icon name="medal" size={16} /> Roster plan ({planCode})
                      </button>
                    )}
                  </nav>

                  <div>
                    {section === "BRANDING" && (
                      <div className="pgSubCard">
                        <div className="pgSubCardHeader">
                          <h3>Profile &amp; branding</h3>
                          <small className="muted">
                            Admin, Co-admins &amp; Captains only
                          </small>
                        </div>
                        <div className="row" style={{ gap: 16 }}>
                          <Crest name={t.name} src={t.logoUrl} size={64} />
                          <div className="compact">
                            <input
                              ref={logoInput}
                              id={"team-logo-" + id}
                              type="file"
                              accept="image/jpeg,image/png,image/webp"
                              className="srFile"
                              onChange={(e) => {
                                const file = e.target.files?.[0];
                                if (!file) return;
                                a.run(async () => {
                                  const photo = await preparePhoto(file);
                                  if (!photo) return;
                                  await send("/teams/" + id + "/photo", { photo }, "PUT");
                                  if (logoInput.current) logoInput.current.value = "";
                                  info.reload();
                                  return "Team profile picture updated.";
                                });
                              }}
                            />
                            <div className="row">
                              <label htmlFor={"team-logo-" + id} className="attachBtn">
                                <Icon name="image" size={16} /> Upload team logo
                              </label>
                              {t.logoUrl && (
                                <button
                                  type="button"
                                  className="inline"
                                  disabled={a.busy}
                                  onClick={() =>
                                    a.run(async () => {
                                      await apiFetch("/teams/" + id + "/photo", {
                                        method: "DELETE",
                                      });
                                      info.reload();
                                      return "Team photo removed.";
                                    })
                                  }
                                >
                                  Remove
                                </button>
                              )}
                            </div>
                            <small>EXIF-stripped and compressed server-side.</small>
                          </div>
                        </div>
                        <form
                          className="flow"
                          onSubmit={(e) => {
                            e.preventDefault();
                            const v = fields(e.currentTarget);
                            a.run(async () => {
                              await send(
                                "/teams/" + id,
                                {
                                  name: v.name,
                                  tagline: v.tagline,
                                  bio: v.bio,
                                  homeGround: v.homeGround,
                                  jerseyColor: v.jerseyColor,
                                },
                                "PUT",
                              );
                              info.reload();
                              return "Team profile updated.";
                            });
                          }}
                        >
                          <div className="two">
                            <label>
                              Team name
                              <input name="name" required maxLength={140} defaultValue={t.name} />
                            </label>
                            <label>
                              Tagline
                              <input
                                name="tagline"
                                maxLength={140}
                                defaultValue={t.tagline || ""}
                                placeholder="e.g. Fast passing, clean play"
                              />
                            </label>
                          </div>
                          <label>
                            Bio
                            <textarea
                              name="bio"
                              rows={3}
                              maxLength={1000}
                              defaultValue={t.bio || ""}
                              placeholder="Tell players about your squad, schedule and culture."
                            />
                          </label>
                          <div className="two">
                            <label>
                              Home ground
                              <input
                                name="homeGround"
                                maxLength={140}
                                defaultValue={t.homeGround || ""}
                                placeholder="Kovai Turf Arena"
                              />
                            </label>
                            <label>
                              Jersey / kit color
                              <input
                                name="jerseyColor"
                                maxLength={40}
                                defaultValue={t.jerseyColor || ""}
                                placeholder="Navy & Lime"
                              />
                            </label>
                          </div>
                          <button
                            className="btn lime"
                            disabled={a.busy}
                            style={{ width: "fit-content" }}
                          >
                            Save changes
                          </button>
                        </form>
                      </div>
                    )}

                    {section === "RECRUITMENT" && (
                      <div className="stack">
                        <div className="pgRecruitBanner">
                          <div>
                            <strong>
                              Recruitment is{" "}
                              {t.recruitmentOpen ? "OPEN" : "CLOSED"}
                            </strong>
                            <small style={{ display: "block" }}>
                              {t.recruitmentOpen
                                ? "Local players can discover and apply to join your squad."
                                : "New applications are paused while recruitment is closed."}
                            </small>
                          </div>
                          <button
                            type="button"
                            className={t.recruitmentOpen ? "btn secondary" : "btn lime"}
                            disabled={a.busy}
                            onClick={() =>
                              a.run(async () => {
                                await send(
                                  "/teams/" + id,
                                  { recruitmentOpen: !t.recruitmentOpen },
                                  "PUT",
                                );
                                info.reload();
                                return t.recruitmentOpen
                                  ? "Recruitment closed."
                                  : "Recruitment opened.";
                              })
                            }
                          >
                            {t.recruitmentOpen
                              ? "Close recruitment"
                              : "Open recruitment"}
                          </button>
                        </div>
                        <Applications id={id} refresh={info.reload} plain />
                      </div>
                    )}

                    {section === "LEADERSHIP" && isAdmin && (
                      <div className="pgSubCard">
                        <div className="pgSubCardHeader">
                          <h3>Team leadership</h3>
                          <small className="muted">Admin only</small>
                        </div>
                        <div className="pgLeaderMeters">
                          <div className="pgRecruitBanner">
                            <span>
                              <strong>Co-admins</strong>
                              <small style={{ display: "block" }}>
                                Edit profile, chat &amp; lineups
                              </small>
                            </span>
                            <strong>{coAdminCount}/2</strong>
                          </div>
                          <div className="pgRecruitBanner">
                            <span>
                              <strong>Captains</strong>
                              <small style={{ display: "block" }}>
                                Official messaging &amp; matchday
                              </small>
                            </span>
                            <strong>{captainCount}/2</strong>
                          </div>
                        </div>
                        {activeMembers.filter(
                          (m) => m.permanent && m.role !== "ADMIN",
                        ).length === 0 ? (
                          <div className="pgEmptyAction">
                            <Icon name="users" size={24} />
                            <strong>Add teammates first</strong>
                            <small className="muted">
                              Once permanent members join {t.name}, you can appoint up to 2 Co-admins and 2 Captains here.
                            </small>
                          </div>
                        ) : (
                          activeMembers
                            .filter((m) => m.permanent && m.role !== "ADMIN")
                            .map((m) => (
                              <div className="pgLeaderRow" key={m.userId}>
                                <div className="pgMemberMain">
                                  <Crest name={m.displayName} src={m.avatarUrl} size={36} />
                                  <div>
                                    <strong>{m.displayName}</strong>
                                    <small>{ROLE_LABEL[m.role] || m.role}</small>
                                  </div>
                                </div>
                                <div className="row" style={{ gap: 6 }}>
                                  <button
                                    type="button"
                                    className="btn secondary"
                                    disabled={a.busy}
                                    onClick={() =>
                                      a.run(async () => {
                                        await send("/teams/" + id + "/roles", {
                                          userId: m.userId,
                                          role:
                                            m.role === "CO_ADMIN"
                                              ? "MEMBER"
                                              : "CO_ADMIN",
                                        });
                                        info.reload();
                                      })
                                    }
                                  >
                                    {m.role === "CO_ADMIN"
                                      ? "Remove Co-admin"
                                      : "Set Co-admin"}
                                  </button>
                                  <button
                                    type="button"
                                    className="btn secondary"
                                    disabled={a.busy}
                                    onClick={() =>
                                      a.run(async () => {
                                        await send("/teams/" + id + "/roles", {
                                          userId: m.userId,
                                          role:
                                            m.role === "CAPTAIN"
                                              ? "MEMBER"
                                              : "CAPTAIN",
                                        });
                                        info.reload();
                                      })
                                    }
                                  >
                                    {m.role === "CAPTAIN"
                                      ? "Remove Captain"
                                      : "Set Captain"}
                                  </button>
                                  <button
                                    type="button"
                                    className="inline"
                                    onClick={() =>
                                      a.run(async () => {
                                        if (
                                          confirm(
                                            "Transfer team Admin role to " +
                                              m.displayName +
                                              "?",
                                          )
                                        ) {
                                          await send(
                                            "/teams/" + id + "/transfer-captain",
                                            { newCaptainUserId: m.userId },
                                          );
                                          info.reload();
                                        }
                                      })
                                    }
                                  >
                                    Transfer Admin
                                  </button>
                                </div>
                              </div>
                            ))
                        )}
                      </div>
                    )}

                    {section === "PLAN" && !t.clubId && isAdmin && (
                      <div className="pgSubCard">
                        <div className="pgSubCardHeader">
                          <h3>Roster plan</h3>
                          <small className="muted">
                            Test mode · No charges or ranking impact
                          </small>
                        </div>
                        <div className="pgPlanGrid">
                          {[...plans]
                            .filter((p) => !p.clubPlan)
                            .sort((a, b) => a.monthlyPricePaise - b.monthlyPricePaise)
                            .map((p) => {
                              const current = p.code === planCode;
                              return (
                                <div
                                  key={p.code}
                                  className={`pgPlanCard ${current ? "is-current" : ""}`}
                                >
                                  <div className="between">
                                    <strong>{p.name}</strong>
                                    {current && (
                                      <span className="pgRoleTag">Active</span>
                                    )}
                                  </div>
                                  <div className="pgPlanPrice">
                                    <strong>{formatInr(p.monthlyPricePaise)}</strong>
                                    <span>/mo</span>
                                  </div>
                                  <small className="muted">
                                    Up to {p.rosterCapacity} permanent players
                                  </small>
                                  <button
                                    type="button"
                                    className={current ? "btn secondary" : "btn lime"}
                                    disabled={a.busy || current}
                                    onClick={() =>
                                      a.run(async () => {
                                        await send(
                                          "/subscriptions/teams/" +
                                            id +
                                            "/change",
                                          {
                                            planCode: p.code,
                                            note: "Test mode",
                                          },
                                        );
                                        info.reload();
                                        return "Plan updated without charge.";
                                      })
                                    }
                                  >
                                    {current ? "Current plan" : "Select " + p.name}
                                  </button>
                                </div>
                              );
                            })}
                        </div>
                      </div>
                    )}
                  </div>
                </div>
              )}
            </div>
          </section>
        );
      }}
    </Result>
  );
}
