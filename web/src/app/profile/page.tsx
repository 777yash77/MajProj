"use client";
import { Suspense, useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { useSearchParams } from "next/navigation";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import { apiFetch, apiResponse, formatIst } from "@/lib/api";
import {
  useData,
  useAction,
  fields,
  send,
  resolveMedia,
  label,
  message,
  FollowEventDetail,
  emitFollowChange,
  followActionText,
} from "@/lib/data";
import { Crest, Heading, Feedback, Result, Status, Icon } from "@/components/ui";
import { preparePhoto, SportPhoto } from "@/components/SportPhoto";

const PROFILE_THEMES = ["CLASSIC", "STADIUM", "MIDNIGHT", "MINIMAL", "COMPETITIVE", "COMMUNITY"] as const;
const ACCENT_PRESETS = [
  ["PITCH_GREEN", "Pitch Green"],
  ["ELECTRIC_LIME", "Electric Lime"],
  ["ROYAL_BLUE", "Royal Blue"],
  ["CRIMSON", "Crimson"],
  ["AMBER", "Amber"],
  ["SLATE", "Slate"],
] as const;
const LAYOUT_MODES = ["BALANCED", "COMPACT", "SHOWCASE"] as const;

type Player = {
  userId: string;
  publicPlayerId: string;
  displayName: string;
  username?: string | null;
  avatarUrl?: string | null;
  coverUrl?: string | null;
  bio: string;
  sportsCsv: string;
  positionsCsv: string;
  experienceBand: string;
  availabilityNote: string;
  tempAvailability?: string | null;
  jerseyNumber?: number | null;
  preferredHandFoot?: string | null;
  recruitmentOpen: boolean;
  lookingForTeam?: boolean;
  availableAsGuest?: boolean;
  profileVisibility?: string;
  allowDirectChat: boolean;
  showStatsPublic?: boolean;
  profileTheme?: string;
  accentPreset?: string;
  profileLayout?: string;
  featuredTeamId?: string | null;
  pinnedPostId?: string | null;
  isBetaBot?: boolean;
  accountOrigin?: string;
  activeTeams: string[];
  stats?: {
    appearances: number;
    guestAppearances: number;
    wins: number;
    draws: number;
    losses: number;
    winRatePct?: number;
  };
};

type Overview = {
  styles: string[];
  styleOptions?: string[];
  privateProfile: boolean;
  sports: { name: string; appearances: number }[];
  memberships: { teamName: string; clubName?: string; role: string; status: string; joinedAt: string; leftAt?: string }[];
  achievements: { code: string; title: string; claimedAt: string }[];
  posts: { photoDescription?: string; id: string; body: string; sportCode: string; postType: string; createdAt: string }[];
  matches: { id: string; fixtureRef: string; homeTeamName: string; awayTeamName: string; homeScore: number; awayScore: number; status: string; startAt: string }[];
  followers: number;
  followingCount: number;
  isFollowing: boolean;
  followsYou?: boolean;
  mutual?: boolean;
};
type ConnectionRow = {
  kind: "PLAYER" | "TEAM" | "CLUB";
  targetId: string;
  userId?: string | null;
  displayName: string;
  username?: string | null;
  publicPlayerId?: string | null;
  avatarUrl?: string | null;
  isBetaBot?: boolean;
  isFollowing: boolean;
  followsYou: boolean;
  mutual: boolean;
  isSelf: boolean;
};

type CompletionStep = {
  code: string;
  label: string;
  weight: number;
  coins: number;
  completed: boolean;
  claimed: boolean;
  fieldAnchor: string;
};

type CompletionStatus = {
  percentage: number;
  completedSteps: number;
  totalSteps: number;
  coinsEarnedProfile: number;
  coinsRemainingProfile: number;
  nextActionCode?: string | null;
  nextActionMessage?: string | null;
  steps: CompletionStep[];
};

type Tab = "OVERVIEW" | "POSTS" | "TEAMS" | "HISTORY" | "ACHIEVEMENTS" | "EDIT";

export default function Profile() {
  return (
    <Suspense>
      <PlayerView />
    </Suspense>
  );
}

function usePrivatePhoto(path?: string | null) {
  const [photo, setPhoto] = useState<{ path: string; url: string }>();
  useEffect(() => {
    if (!path?.startsWith("/api/v1/players/")) return;
    const controller = new AbortController();
    let url = "";
    apiResponse(path.slice(7), { signal: controller.signal }).then(async response => {
      if (!response.ok) return;
      const blob = await response.blob();
      if (controller.signal.aborted) return;
      url = URL.createObjectURL(blob);
      setPhoto({ path, url });
    }).catch(() => { /* The crest falls back to initials. */ });
    return () => { controller.abort(); if (url) URL.revokeObjectURL(url); };
  }, [path]);
  return path && photo?.path === path ? photo.url : "";
}

function PlayingStyle({info,refresh}:{info:Overview;refresh:()=>void}){
  const action=useAction();
  const [selected,select]=useState(info.styles||[]);
  const [edit,editing]=useState(false);
  if(!info.styleOptions&&!selected.length)return null;
  return <div className="playStyle">
    <div className="between"><small>Playing style · Self-selected</small>
      {info.styleOptions&&<button className="inline" onClick={()=>{editing(!edit);select(info.styles||[])}}>{edit?"Cancel":"Edit playing style"}</button>}
    </div>
    <div className="row">{(edit?info.styleOptions:selected)?.map((name,i)=>{
      const index=selected.indexOf(name);
      const icon=<svg viewBox="0 0 24 24" width={18} height={18} fill="none" stroke="currentColor" strokeWidth={2} aria-hidden>
        <path d={styleArt[name]}/></svg>;
      return edit?<button type="button" key={name} aria-pressed={index!==-1} disabled={action.busy || (selected.length>=3&&index<0)} onClick={()=>select(index>=0?selected.filter(n=>n!==name):[...selected,name])}>{icon}{name}{index===0&&" · Primary"}</button>:<span key={name} className={i===0?"primary":""}>{icon}{name}</span>
    })}</div>
    {edit&&<><p>Choose your main style first, then up to two more. Tap again to remove.</p>
      <button className="btn" disabled={action.busy} onClick={()=>action.run(async()=>{await send("/me/profile/styles",selected,"PUT");editing(false);refresh()})}>Save style</button><Feedback state={action}/></>}
  </div>
}

const styleArt:Record<string,string>={
  "Fierce Competitor": "M14 2 5 14h6l-1 8 9-13h-6Z",
  "Cool and Composed": "M2 9Q7 4 12 9T22 9M2 15Q7 10 12 15T22 15",
  "Tactical Thinker": "M3 20 12 11 20 4M13 4H20V11M4 4l5 5M4 9l5-5",
  "Team Player": "M2 18v-3l5-3 5 3 5-3 5 3v3M7 4a3 3 0 1 0 .1 0M17 4a3 3 0 1 0 .1 0",
  "Here for Fun": "M4 11q8 19 16 0M8 6v3M16 6v3",
  "Weekend Warrior": "M3 5h18v16H3zM3 10h18M8 2v6M16 2v6M8 15l3 3 5-5",
  "Fitness Enthusiast": "M2 12h5l3-8 4 16 3-8h5",
  "Social Player": "M3 4h18v13h-9l-6 4v-4H3zM7 10h10",
  "Rising Talent": "M12 2l3 7 7 1-5 5 1 7-6-4-6 4 1-7-5-5 7-1z",
  "All-Rounder": "M12 2a10 10 0 1 0 .1 0M2 12h20M12 2v20",
  "Competitive Athlete": "M5 3h14v7q-7 10-14 0zM12 15v6M6 21h12",
  "Friendly Challenger": "M2 8l7-3 5 2 3-1 5 2M2 16l7 4 8-7-5-4-4 4"
};

function PlayerView() {
  const { user } = useAuth();
  const params = useSearchParams();
  const id = params.get("id") || user?.userId;
  const isSelf = !!id && id === user?.userId;
  const requestedTab = params.get("tab");
  const focusField = params.get("focus");
  const p = useData<Player>(id ? "/players/" + encodeURIComponent(id) : null, true);
  const ov = useData<Overview>(id ? "/players/" + encodeURIComponent(id) + "/overview" : null);
  const comp = useData<CompletionStatus>(isSelf ? "/rewards/profile-completion" : null);
  const a = useAction();
  const [tab, setTab] = useState<Tab>(
    requestedTab === "EDIT" && isSelf ? "EDIT" : "OVERVIEW",
  );
  const [previewTheme, setPreviewTheme] = useState<string | null>(null);
  const [previewAccent, setPreviewAccent] = useState<string | null>(null);
  const [previewLayout, setPreviewLayout] = useState<string | null>(null);
  const [dirty, setDirty] = useState(false);
  const [dismissedCard, setDismissedCard] = useState(false);
  const [followState, setFollowState] = useState<{
    followers: number;
    followingCount: number;
    isFollowing: boolean;
    followsYou: boolean;
    mutual: boolean;
  } | null>(null);
  const [followBusy, setFollowBusy] = useState(false);
  const [followErr, setFollowErr] = useState("");
  const [connTab, setConnTab] = useState<"followers" | "following" | null>(null);
  const photoInput = useRef<HTMLInputElement>(null);
  const coverInput = useRef<HTMLInputElement>(null);

  useEffect(() => {
    setFollowState(null);
    setFollowErr("");
  }, [id]);

  useEffect(() => {
    if (!ov.data) return;
    setFollowState({
      followers: ov.data.followers,
      followingCount: ov.data.followingCount,
      isFollowing: ov.data.isFollowing,
      followsYou: !!ov.data.followsYou,
      mutual: !!(ov.data.mutual ?? (ov.data.isFollowing && ov.data.followsYou)),
    });
  }, [ov.data]);

  useEffect(() => {
    const onFollow = (e: Event) => {
      const d = (e as CustomEvent<FollowEventDetail>).detail;
      if (!d || !id) return;
      if (d.kind === "PLAYER" && d.targetId === id) {
        setFollowState((prev) =>
          prev
            ? {
                ...prev,
                isFollowing: d.isFollowing,
                followsYou: d.followsYou ?? prev.followsYou,
                mutual:
                  d.mutual ??
                  (d.isFollowing && (d.followsYou ?? prev.followsYou)),
                followers: d.followers ?? prev.followers,
              }
            : prev,
        );
      }
      if (isSelf && d.viewerFollowingCount !== undefined) {
        setFollowState((prev) =>
          prev ? { ...prev, followingCount: d.viewerFollowingCount! } : prev,
        );
      }
    };
    window.addEventListener("pg-follow", onFollow);
    return () => window.removeEventListener("pg-follow", onFollow);
  }, [id, isSelf]);

  async function toggleProfileFollow(targetUserId: string) {
    if (!followState || followBusy) return;
    const next = !followState.isFollowing;
    const prev = followState;
    setFollowBusy(true);
    setFollowErr("");
    setFollowState({
      ...prev,
      isFollowing: next,
      mutual: next && prev.followsYou,
      followers: Math.max(0, prev.followers + (next ? 1 : -1)),
    });
    try {
      const res = await send<FollowEventDetail>("/social/follow", {
        kind: "PLAYER",
        targetId: targetUserId,
        active: next,
      });
      setFollowState((cur) =>
        cur
          ? {
              ...cur,
              isFollowing: res.isFollowing,
              followsYou: res.followsYou ?? cur.followsYou,
              mutual:
                res.mutual ??
                (res.isFollowing && (res.followsYou ?? cur.followsYou)),
              followers: res.followers ?? cur.followers,
            }
          : cur,
      );
      emitFollowChange({
        kind: "PLAYER",
        targetId: targetUserId,
        isFollowing: res.isFollowing,
        followsYou: res.followsYou,
        mutual: res.mutual,
        followers: res.followers,
        viewerFollowingCount: res.viewerFollowingCount,
      });
    } catch (e) {
      setFollowState(prev);
      setFollowErr(message(e));
    } finally {
      setFollowBusy(false);
    }
  }

  const restricted = p.data?.profileVisibility !== "PUBLIC";
  const privateCover = usePrivatePhoto(restricted ? p.data?.coverUrl : null);
  const privateAvatar = usePrivatePhoto(restricted ? p.data?.avatarUrl : null);
  useEffect(() => {
    if (!dirty) return;
    const warn = (event: BeforeUnloadEvent) => { event.preventDefault(); event.returnValue = ""; };
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [dirty]);

  return (
    <>
      <Heading title="Profile" kicker="Sports résumé & settings">
        <div className="row">
          <Link href="/onboarding" className="btn secondary">
            Sport preferences
          </Link>
          <button
            type="button"
            className="btn secondary"
            onClick={() =>
              a.run(async () => {
                if (typeof navigator !== "undefined" && navigator.clipboard && id) {
                  await navigator.clipboard.writeText(`${window.location.origin}/profile?id=${id}`);
                  return "Profile link copied.";
                }
                return "Share this page URL from your browser.";
              })
            }
          >
            Share
          </button>
          <Link href="/teams" className="btn">
            Teams &amp; clubs
          </Link>
        </div>
      </Heading>
      <Feedback state={a} />
      <Result load={p}>
        {(v) => {
          const pct = comp.data?.percentage;
          const safeCover = restricted ? privateCover : resolveMedia(v.coverUrl);
          const avatar = (size: number) => privateAvatar
            ? <img alt="" className="privatePortrait" width={size} height={size} src={privateAvatar} />
            : <Crest name={v.displayName} src={restricted ? undefined : v.avatarUrl} size={size} />;
          const activeTheme = previewTheme || v.profileTheme || "CLASSIC";
          const activeAccent = previewAccent || v.accentPreset || "PITCH_GREEN";
          const activeLayout = previewLayout || v.profileLayout || "BALANCED";
          const pinnedPost = v.pinnedPostId ? ov.data?.posts?.find((x) => x.id === v.pinnedPostId) : undefined;
          return (
            <div
              className={`stack pgProfileShell pgTheme-${activeTheme} pgAccent-${activeAccent}`}
              data-layout={activeLayout}
            >
              <section className="card" style={{ padding: 0, overflow: "hidden" }}>
                <div
                  className="profileCover"
                  style={
                    safeCover
                      ? { backgroundImage: `linear-gradient(180deg, rgba(16,24,32,.15), rgba(16,24,32,.65)), url(${safeCover})` }
                      : { backgroundImage: "var(--p-banner)" }
                  }
                >
                  {isSelf && (
                    <div className="row" style={{ position: "absolute", right: 14, top: 14 }}>
                      <input
                        ref={coverInput}
                        type="file"
                        accept="image/jpeg,image/png,image/webp"
                        className="srFile"
                        id="player-cover-file"
                        onChange={(e) => {
                          const file = e.target.files?.[0];
                          if (!file) return;
                          a.run(async () => {
                            const photo = await preparePhoto(file);
                            if (!photo) return;
                            await send("/me/profile/cover", { photo }, "PUT");
                            if (coverInput.current) coverInput.current.value = "";
                            p.reload();
                            comp.reload();
                            return "Cover photo updated.";
                          });
                        }}
                      />
                      <label htmlFor="player-cover-file" className="attachBtn" style={{ background: "rgba(16,24,32,.78)", color: "#fff", borderColor: "rgba(255,255,255,.3)" }}>
                        <Icon name="image" size={16} /> Cover
                      </label>
                    </div>
                  )}
                </div>
                <div className="pad flow">
                  <div className="between">
                    <div className="row">
                      {avatar(76)}
                      <div>
                        <h2>{v.displayName}</h2>
                        <small>
                          {v.username ? `@${v.username} · ` : ""}
                          {v.publicPlayerId}
                          {v.jerseyNumber != null ? ` · #${v.jerseyNumber}` : ""}
                          {v.preferredHandFoot ? ` · ${v.preferredHandFoot}` : ""}
                        </small>
                        <div className="row" style={{ gap: 6, marginTop: 6 }}>
                          {v.isBetaBot && <span className="rolePill">Beta Bot User</span>}
                          {v.lookingForTeam && <span className="rolePill">Looking for team</span>}
                          {v.availableAsGuest && <span className="rolePill">Available as guest</span>}
                          {v.tempAvailability && <Status value={v.tempAvailability} />}
                        </div>
                      </div>
                    </div>
                    <div className="row" style={{ flexWrap: "wrap", gap: 8 }}>
                      {followState && (
                        <div className="row" style={{ gap: 6 }}>
                          <button
                            type="button"
                            className="pgConnLink"
                            onClick={() => setConnTab("followers")}
                          >
                            <strong>{followState.followers}</strong>{" "}
                            {followState.followers === 1 ? "follower" : "followers"}
                          </button>
                          <span aria-hidden>·</span>
                          <button
                            type="button"
                            className="pgConnLink"
                            onClick={() => setConnTab("following")}
                          >
                            <strong>{followState.followingCount}</strong> following
                          </button>
                        </div>
                      )}
                      {user && !isSelf && followState && (
                        <>
                          {followState.mutual ? (
                            <span className="rolePill">Mutual</span>
                          ) : followState.followsYou && !followState.isFollowing ? (
                            <span className="rolePill">Follows you</span>
                          ) : null}
                          <button
                            type="button"
                            className={
                              followState.isFollowing
                                ? "btn secondary"
                                : "btn lime"
                            }
                            disabled={followBusy}
                            onClick={() => toggleProfileFollow(v.userId)}
                          >
                            {followBusy
                              ? "Updating…"
                              : followActionText(
                                  followState.isFollowing,
                                  followState.followsYou,
                                )}
                          </button>
                        </>
                      )}
                      {isSelf && (
                        <button className="btn lime" onClick={() => setTab("EDIT")}>
                          <Icon name="edit" size={16} /> Edit profile
                        </button>
                      )}
                    </div>
                  </div>
                  {followErr && (
                    <p className="error" role="alert">
                      {followErr}
                    </p>
                  )}
                  {connTab && (
                    <ConnectionsModal
                      userId={v.userId}
                      initialTab={connTab}
                      onClose={() => setConnTab(null)}
                    />
                  )}
                  {ov.data && <PlayingStyle key={id} info={ov.data} refresh={ov.reload}/>}
                  {isSelf && pct !== undefined && pct < 100 && !dismissedCard && (
                    <div className="item compact flow" role="region" aria-label="Profile completion">
                      <div className="between">
                        <div>
                          <strong>Your sports profile is {pct}% complete</strong>
                          <small style={{ display: "block" }}>
                            {comp.data?.nextActionMessage || "Complete missing fields to unlock PlayGrid Coins."}
                          </small>
                        </div>
                        <div className="row" style={{ gap: 6 }}>
                          <Link href="/rewards" className="btn secondary">Rewards</Link>
                          <button type="button" className="btn lime" onClick={() => setTab("EDIT")}>Complete profile</button>
                          <button
                            type="button"
                            className="inline"
                            onClick={() => setDismissedCard(true)}
                            aria-label="Hide profile completion prompt"
                          >
                            Hide
                          </button>
                        </div>
                      </div>
                      <div className="pgCompletionBar" role="progressbar" aria-valuenow={pct} aria-valuemin={0} aria-valuemax={100}>
                        <div className="pgCompletionFill" style={{ width: `${pct}%` }} />
                      </div>
                      {comp.data && (
                        <small>
                          {comp.data.coinsEarnedProfile} coins earned · {comp.data.coinsRemainingProfile} coins remaining (non-monetary; never affects rankings).
                        </small>
                      )}
                    </div>
                  )}
                  {isSelf && pct === 100 && comp.data && (
                    <div className="row" style={{ gap: 8 }}>
                      <span className="rolePill">100% Profile Complete</span>
                      <Link href="/rewards" className="inline">View rewards &amp; coins →</Link>
                    </div>
                  )}
                  <nav className="row workspaceNav" aria-label="Profile sections">
                    {(
                      [
                        ["OVERVIEW", "Overview"],
                        ["POSTS", "Posts"],
                        ["TEAMS", "Teams"],
                        ["HISTORY", "Matches"],
                        ["ACHIEVEMENTS", "Achievements"],
                        ...(isSelf ? ([["EDIT", "Customize & settings"]] as const) : []),
                      ] as const
                    ).map(([key, title]) => (
                      <button
                        key={key}
                        type="button"
                        className="tabLink"
                        aria-current={tab === key ? "page" : undefined}
                        onClick={() => setTab(key)}
                      >
                        {title}
                      </button>
                    ))}
                  </nav>
                </div>
              </section>

              {tab === "OVERVIEW" && (
                <div className="split">
                  <section className="card flow">
                    <h3>About</h3>
                    <p>{v.bio || "No bio added yet."}</p>
                    <div className="row">
                      {[v.sportsCsv, v.positionsCsv, v.experienceBand]
                        .filter(Boolean)
                        .map((t) => (
                          <Status key={t} value={t} />
                        ))}
                    </div>
                    {v.availabilityNote && (
                      <small><strong>Availability:</strong> {v.availabilityNote}</small>
                    )}
                    {pinnedPost && (
                      <div className="item compact">
                        <small><Icon name="pin" size={13} /> Pinned post · {formatIst(pinnedPost.createdAt)}</small>
                        <p>{pinnedPost.body}</p>
                      </div>
                    )}
                    <div className="row">
                      <Link className="inline" href="/teams">Browse teams →</Link>
                      <Link className="inline" href="/messages">Messages →</Link>
                    </div>
                  </section>
                  <section className="card flow">
                    <h3>Verified record</h3>
                    {v.stats ? (
                      <div className="metrics">
                        {Object.entries(v.stats)
                          .filter(([k]) => k !== "winRatePct")
                          .map(([k, n]) => (
                            <div key={k}>
                              <small>
                                {k === "guestAppearances"
                                  ? "Guest games"
                                  : k.charAt(0).toUpperCase() + k.slice(1)}
                              </small>
                              <strong>{n}</strong>
                            </div>
                          ))}
                      </div>
                    ) : (
                      <p className="muted">Statistics are set to private.</p>
                    )}
                  </section>
                </div>
              )}

              {tab === "POSTS" && (
                <section className="card flow">
                  <h3>Posts &amp; highlights</h3>
                  {ov.error && <p role="alert">{ov.error}</p>}
                  {ov.data?.posts?.length ? (
                    ov.data.posts.map((post) => (
                      <article key={post.id} className="item compact">
                        <small>{label(post.sportCode || "GENERAL")} · {label(post.postType)} · {formatIst(post.createdAt)}</small>
                        {v.pinnedPostId === post.id && <strong className="rolePill">Pinned</strong>}
                        <p>{post.body}</p>
                        {post.photoDescription && <SportPhoto id={post.id} description={post.photoDescription} />}
                      </article>
                    ))
                  ) : (
                    <p className="muted">No public posts yet. Share highlights from Community.</p>
                  )}
                </section>
              )}

              {tab === "TEAMS" && (
                <section className="card flow">
                  <h3>Permanent teams ({v.activeTeams.length}/3)</h3>
                  <p>{v.activeTeams.join(" · ") || "No permanent teams yet."}</p>
                  <small>Temporary guest appearances do not count toward the 3-team limit.</small>
                  <Link href="/teams" className="btn secondary" style={{ width: "fit-content" }}>
                    Manage teams
                  </Link>
                </section>
              )}

              {tab === "HISTORY" && (
                <section className="card flow">
                  {isSelf && !!ov.data?.memberships?.length && <>
                    <h3>Membership history</h3>
                    {ov.data.memberships.map((team,i) => <div className="item compact" key={i}>
                      <strong>{team.teamName}{team.clubName && " · " + team.clubName}</strong>
                      <p>{label(team.role)} · {label(team.status)}</p>
                      <small>{formatIst(team.joinedAt)}{team.leftAt && " – " + formatIst(team.leftAt)}</small>
                    </div>)}
                  </>}
                  <h3>Verified match history</h3>
                  <div className="row">{ov.data?.sports?.map(s => <span key={s.name} className="rolePill">{s.name} · {s.appearances}</span>)}</div>
                  {ov.data?.matches?.length ? (
                    ov.data.matches.map((m) => (
                      <Link key={m.id} href={"/matches?id=" + m.id} className="between item">
                        <span>
                          <strong>{m.homeTeamName}</strong>{" "}
                          {m.status === "VERIFIED" ? `${m.homeScore}–${m.awayScore}` : "vs"}{" "}
                          <strong>{m.awayTeamName}</strong>
                          <small>{m.fixtureRef} · {formatIst(m.startAt)}</small>
                        </span>
                        <Status value={m.status} />
                      </Link>
                    ))
                  ) : (
                    <p className="muted">Games appear here after both sides agree who played and the result is verified.</p>
                  )}
                </section>
              )}

              {tab === "ACHIEVEMENTS" && (
                <section className="card flow">
                  <h3>Earned milestones</h3>
                  {ov.data?.achievements?.map(item => <div key={item.code} className="between item compact">
                    <strong>{item.title}</strong><small>{formatIst(item.claimedAt)}</small>
                  </div>)}
                  {ov.data && !ov.data.achievements?.length && <p className="muted">{isSelf ? "Join a team, share a post or complete a verified match to earn a milestone." : "No milestones shared yet."}</p>}
                  {isSelf && <Link className="inline" href="/rewards">View reward history →</Link>}
                </section>
              )}

              {tab === "EDIT" && isSelf && (
                <section className="card flow">
                  <div className="between">
                    <h3>Customize profile &amp; privacy</h3>
                    {dirty && <span className="rolePill">Unsaved changes</span>}
                  </div>
                  <div className="row">
                    {avatar(64)}
                    <div className="compact">
                      <input
                        ref={photoInput}
                        type="file"
                        accept="image/jpeg,image/png,image/webp"
                        className="srFile"
                        id="player-avatar-file"
                        onChange={(e) => {
                          const file = e.target.files?.[0];
                          if (!file) return;
                          a.run(async () => {
                            const photo = await preparePhoto(file);
                            if (!photo) return;
                            await send("/me/profile/photo", { photo }, "PUT");
                            if (photoInput.current) photoInput.current.value = "";
                            p.reload();
                            comp.reload();
                            return "Profile picture updated.";
                          });
                        }}
                      />
                      <div className="row">
                        <label htmlFor="player-avatar-file" className="attachBtn">
                          <Icon name="image" size={16} /> Upload avatar
                        </label>
                        {v.avatarUrl && (
                          <button
                            type="button"
                            className="inline"
                            disabled={a.busy}
                            onClick={() =>
                              a.run(async () => {
                                await apiFetch("/me/profile/photo", { method: "DELETE" });
                                p.reload();
                                comp.reload();
                                return "Profile photo removed.";
                              })
                            }
                          >
                            Remove
                          </button>
                        )}
                      </div>
                      <small>EXIF-stripped and compressed on the server.</small>
                    </div>
                  </div>
                  <form
                    className="flow"
                    onChange={() => setDirty(true)}
                    onSubmit={(e) => {
                      e.preventDefault();
                      const data = fields(e.currentTarget);
                      a.run(async () => {
                        await send(
                          "/me/profile",
                          {
                            displayName: data.displayName,
                            username: data.username,
                            bio: data.bio,
                            sportsCsv: data.sportsCsv,
                            positionsCsv: data.positionsCsv,
                            experienceBand: data.experienceBand,
                            availabilityNote: data.availabilityNote,
                            tempAvailability: data.tempAvailability,
                            jerseyNumber: data.jerseyNumber ? Number(data.jerseyNumber) : null,
                            preferredHandFoot: data.preferredHandFoot,
                            profileVisibility: data.profileVisibility,
                            recruitmentOpen: !!data.recruitmentOpen,
                            lookingForTeam: !!data.lookingForTeam,
                            availableAsGuest: !!data.availableAsGuest,
                            showStatsPublic: !!data.showStatsPublic,
                            allowDirectChat: !!data.allowDirectChat,
                            profileTheme: activeTheme,
                            accentPreset: activeAccent,
                            profileLayout: activeLayout,
                            pinnedPostId: data.pinnedPostId || undefined,
                            clearPinnedPost: !data.pinnedPostId && !!v.pinnedPostId,
                          },
                          "PUT",
                        );
                        setDirty(false);
                        setPreviewTheme(null);
                        setPreviewAccent(null);
                        setPreviewLayout(null);
                        p.reload();
                        comp.reload();
                        ov.reload();
                        setTab("OVERVIEW");
                        return "Profile appearance and settings saved.";
                      });
                    }}
                  >
                    <div className="compact flow">
                      <small><strong>Live profile theme preview</strong> (changes reflect in header immediately)</small>
                      <div className="segments">
                        {PROFILE_THEMES.map((t) => (
                          <button
                            key={t}
                            type="button"
                            aria-pressed={activeTheme === t}
                            onClick={() => { setPreviewTheme(t); setDirty(true); }}
                          >
                            {label(t)}
                          </button>
                        ))}
                      </div>
                      <div className="two">
                        <label>
                          Accent color (contrast-safe)
                          <select
                            value={activeAccent}
                            onChange={(e) => { setPreviewAccent(e.target.value); setDirty(true); }}
                          >
                            {ACCENT_PRESETS.map(([code, title]) => (
                              <option key={code} value={code}>{title}</option>
                            ))}
                          </select>
                        </label>
                        <label>
                          Layout density
                          <select
                            value={activeLayout}
                            onChange={(e) => { setPreviewLayout(e.target.value); setDirty(true); }}
                          >
                            {LAYOUT_MODES.map((m) => (
                              <option key={m} value={m}>{label(m)}</option>
                            ))}
                          </select>
                        </label>
                      </div>
                      {ov.data?.posts && ov.data.posts.length > 0 && (
                        <label>
                          Pinned post
                          <select name="pinnedPostId" defaultValue={v.pinnedPostId || ""}>
                            <option value="">None</option>
                            {ov.data.posts.map((post) => (
                              <option key={post.id} value={post.id}>
                                {post.body.slice(0, 64)}
                              </option>
                            ))}
                          </select>
                        </label>
                      )}
                    </div>
                    <div className="two">
                      <label>
                        Display name
                        <input name="displayName" required maxLength={80} defaultValue={v.displayName} />
                      </label>
                      <label>
                        Unique username
                        <input name="username" maxLength={32} pattern="[a-zA-Z0-9_]{3,32}" placeholder="e.g. aravind_fc" defaultValue={v.username || ""} />
                      </label>
                    </div>
                    <label>
                      Biography
                      <textarea name="bio" rows={3} maxLength={500} defaultValue={v.bio || ""} placeholder="Your play style, favorite moments, or what teams you're looking for." />
                    </label>
                    <div className="two">
                      <label>
                        Preferred sports
                        <input name="sportsCsv" defaultValue={v.sportsCsv || ""} placeholder="FOOTBALL,CRICKET" />
                      </label>
                      <label>
                        Positions
                        <input name="positionsCsv" defaultValue={v.positionsCsv || ""} placeholder="Midfielder, Keeper" />
                      </label>
                      <label>
                        Skill level
                        <select name="experienceBand" defaultValue={v.experienceBand || "INTERMEDIATE"}>
                          <option value="BEGINNER">Beginner</option>
                          <option value="INTERMEDIATE">Intermediate</option>
                          <option value="COMPETITIVE">Competitive</option>
                          <option value="SEMI_PRO">Semi-Pro</option>
                        </select>
                      </label>
                      <label>
                        Profile visibility
                        <select name="profileVisibility" defaultValue={v.profileVisibility || "PUBLIC"}>
                          <option value="PUBLIC">Public</option>
                          <option value="PLAYERS_ONLY">Signed-in players only</option>
                          <option value="PRIVATE">Private</option>
                        </select>
                      </label>
                      <label>
                        Jersey number (0–99)
                        <input name="jerseyNumber" type="number" min={0} max={99} defaultValue={v.jerseyNumber ?? ""} />
                      </label>
                      <label>
                        Preferred foot / hand
                        <input name="preferredHandFoot" maxLength={30} defaultValue={v.preferredHandFoot || ""} placeholder="Right / Left / Both" />
                      </label>
                      <label>
                        Regular availability
                        <input name="availabilityNote" maxLength={140} defaultValue={v.availabilityNote || ""} placeholder="Weekday evenings, weekends" />
                      </label>
                      <label>
                        Temporary status
                        <input name="tempAvailability" maxLength={80} defaultValue={v.tempAvailability || ""} placeholder="Available This Weekend" />
                      </label>
                    </div>
                    <div className="two">
                      <label className="row"><input type="checkbox" name="recruitmentOpen" defaultChecked={v.recruitmentOpen} /> Open to recruitment</label>
                      <label className="row"><input type="checkbox" name="lookingForTeam" defaultChecked={!!v.lookingForTeam} /> Looking for Team badge</label>
                      <label className="row"><input type="checkbox" name="availableAsGuest" defaultChecked={!!v.availableAsGuest} /> Available as temporary guest</label>
                      <label className="row"><input type="checkbox" name="allowDirectChat" defaultChecked={v.allowDirectChat} /> Allow direct messages</label>
                      <label className="row"><input type="checkbox" name="showStatsPublic" defaultChecked={v.showStatsPublic ?? !!v.stats} /> Show verified stats publicly</label>
                    </div>
                    <div className="row">
                      <button disabled={a.busy} className="btn lime">Save profile</button>
                      <button
                        type="button"
                        className="btn secondary"
                        disabled={a.busy}
                        onClick={() =>
                          a.run(async () => {
                            await send("/rewards/profile-completion/review-privacy", {});
                            comp.reload();
                            return "Privacy preferences reviewed.";
                          })
                        }
                      >
                        Confirm privacy review (+10 coins)
                      </button>
                      <button
                        type="button"
                        className="btn secondary"
                        disabled={a.busy}
                        onClick={() => {
                          setPreviewTheme("CLASSIC");
                          setPreviewAccent("PITCH_GREEN");
                          setPreviewLayout("BALANCED");
                          setDirty(true);
                        }}
                      >
                        Reset theme
                      </button>
                    </div>
                    {focusField && (
                      <small>Suggested field to complete: <strong>{focusField}</strong></small>
                    )}
                  </form>
                </section>
              )}
            </div>
          );
        }}
      </Result>
    </>
  );
}

function ConnectionsModal({
  userId,
  initialTab,
  onClose,
}: {
  userId: string;
  initialTab: "followers" | "following";
  onClose: () => void;
}) {
  const { user } = useAuth();
  const [tab, setTab] = useState<"followers" | "following">(initialTab);
  const [rows, setRows] = useState<ConnectionRow[] | null>(null);
  const [err, setErr] = useState("");
  const [busyId, setBusyId] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    setRows(null);
    setErr("");
    apiFetch<ConnectionRow[]>(
      `/social/players/${encodeURIComponent(userId)}/connections?tab=${tab}`,
      { signal: controller.signal },
    )
      .then((data) => {
        if (!controller.signal.aborted) setRows(data);
      })
      .catch((e) => {
        if (!controller.signal.aborted) setErr(message(e));
      });
    return () => controller.abort();
  }, [userId, tab]);

  async function toggleRow(row: ConnectionRow) {
    const key = `${row.kind}:${row.targetId}`;
    if (busyId === key) return;
    const next = !row.isFollowing;
    setBusyId(key);
    setErr("");
    setRows((cur) =>
      cur
        ? cur.map((r) =>
            r.kind === row.kind && r.targetId === row.targetId
              ? { ...r, isFollowing: next, mutual: next && r.followsYou }
              : r,
          )
        : cur,
    );
    try {
      const res = await send<FollowEventDetail>("/social/follow", {
        kind: row.kind,
        targetId: row.targetId,
        active: next,
      });
      setRows((cur) =>
        cur
          ? cur.map((r) =>
              r.kind === row.kind && r.targetId === row.targetId
                ? {
                    ...r,
                    isFollowing: res.isFollowing,
                    followsYou: res.followsYou ?? r.followsYou,
                    mutual:
                      res.mutual ??
                      (res.isFollowing && (res.followsYou ?? r.followsYou)),
                  }
                : r,
            )
          : cur,
      );
      emitFollowChange({
        kind: row.kind,
        targetId: row.targetId,
        isFollowing: res.isFollowing,
        followsYou: res.followsYou,
        mutual: res.mutual,
        followers: res.followers,
        viewerFollowingCount: res.viewerFollowingCount,
      });
    } catch (e) {
      setRows((cur) =>
        cur
          ? cur.map((r) =>
              r.kind === row.kind && r.targetId === row.targetId ? row : r,
            )
          : cur,
      );
      setErr(message(e));
    } finally {
      setBusyId(null);
    }
  }

  return createPortal(
    <div
      className="pgConnBackdrop"
      role="dialog"
      aria-modal="true"
      aria-label="Followers and following"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="pgConnModal">
        <div className="pgConnModalHead">
          <div className="segments" role="tablist">
            <button
              type="button"
              role="tab"
              aria-pressed={tab === "followers"}
              aria-selected={tab === "followers"}
              onClick={() => setTab("followers")}
            >
              Followers
            </button>
            <button
              type="button"
              role="tab"
              aria-pressed={tab === "following"}
              aria-selected={tab === "following"}
              onClick={() => setTab("following")}
            >
              Following
            </button>
          </div>
          <button
            type="button"
            className="btn secondary"
            onClick={onClose}
            aria-label="Close connections"
          >
            Close
          </button>
        </div>
        <div className="pgConnList">
          {err && (
            <p className="error" role="alert">
              {err}
            </p>
          )}
          {rows === null && !err && (
            <small className="muted">Loading {tab}…</small>
          )}
          {rows && rows.length === 0 && (
            <small className="muted">
              {tab === "followers"
                ? "No followers yet."
                : "Not following anyone yet."}
            </small>
          )}
          {rows?.map((r) => {
            const href =
              r.kind === "PLAYER"
                ? `/profile?id=${r.targetId}`
                : r.kind === "TEAM"
                  ? `/teams?id=${r.targetId}`
                  : "/clubs";
            const busy = busyId === `${r.kind}:${r.targetId}`;
            return (
              <div className="pgConnRow" key={`${r.kind}:${r.targetId}`}>
                <Link
                  href={href}
                  onClick={onClose}
                  className="pgMemberMain"
                  style={{ textDecoration: "none", color: "inherit", flex: 1 }}
                >
                  <Crest name={r.displayName} src={r.avatarUrl} size={38} />
                  <div style={{ minWidth: 0 }}>
                    <div className="row" style={{ gap: 6 }}>
                      <strong>{r.displayName}</strong>
                      {r.isBetaBot && (
                        <span className="pgBotTag">Beta Bot User</span>
                      )}
                      {r.kind !== "PLAYER" && (
                        <span className="pgBotTag">{label(r.kind)}</span>
                      )}
                    </div>
                    <small className="muted">
                      {r.mutual
                        ? "Mutual"
                        : r.followsYou
                          ? "Follows you"
                          : r.username
                            ? `@${r.username}`
                            : r.publicPlayerId || label(r.kind)}
                    </small>
                  </div>
                </Link>
                {user && !r.isSelf && (
                  <button
                    type="button"
                    className={
                      r.isFollowing
                        ? "pgFollowBtn is-following"
                        : r.followsYou
                          ? "pgFollowBtn is-back"
                          : "pgFollowBtn"
                    }
                    disabled={busy}
                    onClick={() => toggleRow(r)}
                  >
                    {followActionText(r.isFollowing, r.followsYou)}
                  </button>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>,
    document.body,
  );
}
