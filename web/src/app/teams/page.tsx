"use client";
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
                    {list.map((p) => (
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

function Profile({ id, plans }: { id: string; plans: Plan[] }) {
  const { user } = useAuth();
  const sports = useData<(Named & { code: string })[]>("/sports/formats");
  const info = useData<Detail>("/teams/" + encodeURIComponent(id));
  const board = useData<Standing[]>("/standings");
  const rank = board.data?.find((r) => r.teamId === id);
  const badges = useData<
    { badgeCode: string; reason: string; awardedAt: string }[]
  >("/standings/teams/" + encodeURIComponent(id) + "/badges");
  const games = useData<Fixture[]>(user ? "/fixtures" : null);
  const a = useAction();
  const logoInput = useRef<HTMLInputElement>(null);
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

        return (
          <section className="card stack">
            <header
              className="teamMast between"
              style={{
                backgroundImage:
                  "linear-gradient(90deg,#0b1522 30%,#0b152266),url(/" +
                  (sports.data?.find((s) => s.id === t.sportFormatId)?.code ||
                    "FOOTBALL") +
                  ".webp)",
              }}
            >
              <div className="row">
                <Crest name={t.name} src={t.logoUrl} size={68} />
                <div>
                  <h2>{t.name}</h2>
                  {t.tagline && (
                    <p style={{ color: "#e5edf5", fontWeight: 700 }}>{t.tagline}</p>
                  )}
                  <small>
                    {t.publicTeamId} · {t.eloRating} Elo
                    {t.homeGround ? ` · ${t.homeGround}` : ""}
                    {t.jerseyColor ? ` · Kit: ${t.jerseyColor}` : ""}
                  </small>
                </div>
              </div>
              {rank && (
                <div className="row">
                  #{rank.rank} {rank.provisional ? "provisional" : ""}
                  <Tier tier={rank.tier} />
                </div>
              )}
            </header>
            <nav className="row workspaceNav" aria-label="Team workspace">
              <a href="#stats">Statistics</a>
              <a href="#roster">Roster</a>
              <Link href="/challenges">Challenges</Link>
              <Link href="/matches">Matches</Link>
              <Link href="/messages">Squad chat</Link>
            </nav>
            <p>{t.bio || "No team bio yet."}</p>
            <div className="metrics" id="stats">
              {Object.entries({
                "Verified games": t.stats.playedGames,
                Wins: t.stats.wins,
                Draws: t.stats.draws,
                Losses: t.stats.losses,
                "Admin losses": t.stats.adminLosses,
              }).map(([k, v]) => (
                <div key={k}>
                  <small>{k}</small>
                  <strong>{v}</strong>
                </div>
              ))}
            </div>
            <div className="two">
              <section className="compact" id="roster">
                <h3>
                  Roster · {rosterUsed}/{rosterCapacity}
                </h3>
                {activeMembers.map((m) => (
                  <Link
                    className="between item"
                    href={"/profile?id=" + m.userId}
                    key={m.userId}
                  >
                    <span className="row" style={{ gap: 10 }}>
                      <Crest name={m.displayName} src={m.avatarUrl} size={32} />
                      <strong>{m.displayName}</strong>
                      {m.isBetaBot && <span className="rolePill">Beta Bot User</span>}
                    </span>
                    <span className="rolePill">{ROLE_LABEL[m.role] || m.role}</span>
                  </Link>
                ))}
                {user &&
                  t.recruitmentOpen &&
                  !activeMembers.some((m) => m.userId === user.userId) && (
                    <button
                      className="btn"
                      disabled={a.busy}
                      onClick={() =>
                        a.run(async () => {
                          await send("/teams/" + id + "/applications", {});
                          return "Application sent.";
                        })
                      }
                    >
                      Apply to join
                    </button>
                  )}
                {t.canManage && (
                  <>
                    <div className="row">
                      <Link href="/matches" className="inline">
                        Match centre →
                      </Link>
                      <Link href="/messages" className="inline">
                        Team conversations →
                      </Link>
                    </div>
                    <details className="inset">
                      <summary>Edit team profile &amp; photo</summary>
                      <div className="flow">
                        <div className="row">
                          <Crest name={t.name} src={t.logoUrl} size={56} />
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
                                <Icon name="image" size={16} /> Upload team photo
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
                            <small>Editable only by Admin, Co-admins &amp; Captains.</small>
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
                          <button className="btn lime" disabled={a.busy}>
                            Save team profile
                          </button>
                        </form>
                      </div>
                    </details>
                    <Applications id={id} refresh={info.reload} />
                    {isAdmin && (
                      <details className="inset">
                        <summary>Team leadership (Admin only)</summary>
                        <div className="flow">
                          <small>
                            Co-admins: <strong>{coAdminCount}/2</strong> · Captains:{" "}
                            <strong>{captainCount}/2</strong>. Co-admins and Captains can edit team
                            profile, squad chat options, lineups, and send official messages.
                          </small>
                          {activeMembers
                            .filter((m) => m.permanent && m.role !== "ADMIN")
                            .map((m) => (
                              <div className="between item" key={m.userId}>
                                <div>
                                  <strong>{m.displayName}</strong>
                                  <small>{ROLE_LABEL[m.role] || m.role}</small>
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
                            ))}
                        </div>
                      </details>
                    )}
                    <button
                      className="btn secondary"
                      disabled={a.busy}
                      onClick={() =>
                        a.run(async () => {
                          await send(
                            "/teams/" + id,
                            { recruitmentOpen: !t.recruitmentOpen },
                            "PUT",
                          );
                          info.reload();
                        })
                      }
                    >
                      {t.recruitmentOpen ? "Close" : "Open"} recruitment
                    </button>
                    {!t.clubId && isAdmin && (
                      <details>
                        <summary>{planCode} · Change test plan</summary>
                        <div className="row">
                          {plans
                            .filter((p) => !p.clubPlan)
                            .map((p) => (
                              <button
                                key={p.code}
                                className="btn"
                                disabled={a.busy}
                                onClick={() =>
                                  a.run(async () => {
                                    await send(
                                      "/subscriptions/teams/" + id + "/change",
                                      { planCode: p.code, note: "Test mode" },
                                    );
                                    info.reload();
                                    return "Plan updated without charge.";
                                  })
                                }
                              >
                                {p.name}
                              </button>
                            ))}
                        </div>
                      </details>
                    )}
                  </>
                )}
                <Feedback state={a} />
              </section>
              <section className="flow">
                <h3>Fixtures &amp; form</h3>
                {fixtures?.length ? (
                  fixtures.slice(0, 6).map((f) => (
                    <Link href={"/matches?id=" + f.id} key={f.id}>
                      {f.homeTeamName}{" "}
                      {f.status === "VERIFIED"
                        ? f.homeScore + " – " + f.awayScore
                        : "vs"}{" "}
                      {f.awayTeamName}
                      <small>
                        {formatIst(f.startAt)} · {f.status}
                      </small>
                    </Link>
                  ))
                ) : (
                  <small>
                    {user ? "No fixtures listed." : "Sign in to see fixtures."}
                  </small>
                )}
                <Gallery team={t.id} />
                <h3>Achievements</h3>
                <Result load={badges} empty="No badges awarded yet.">
                  {(list) =>
                    list.map((b) => (
                      <p key={b.badgeCode + b.awardedAt}>
                        {b.reason} · {formatIst(b.awardedAt)}
                      </p>
                    ))
                  }
                </Result>
                <Link className="inline" href="/messages">
                  Team conversations →
                </Link>
              </section>
            </div>
          </section>
        );
      }}
    </Result>
  );
}
