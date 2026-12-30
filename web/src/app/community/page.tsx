"use client";
import { PhotoInput, preparePhoto, SportPhoto } from "@/components/SportPhoto";
import {
  ClipsView,
  ClipPost,
  parsePostCopy,
  postTypeMeta,
  sportBackdrop,
  sportIcon,
} from "@/components/ClipsView";
import { memo, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useAuth } from "@/lib/auth";
import { Heading, Feedback, Icon, IconName, Crest, Result } from "@/components/ui";
import { SkeletonCard } from "@/components/motion";
import { apiFetch, formatIst } from "@/lib/api";
import {
  fields,
  Team,
  FollowEventDetail,
  emitFollowChange,
  followActionText,
  send,
  useAction,
  useData,
  label,
  message,
} from "@/lib/data";
import { codes } from "@/lib/sports";
import Link from "next/link";

type SectionKey = "feed" | "clips" | "recruitment" | "matchday";

const SECTIONS: { key: SectionKey; label: string; icon: IconName }[] = [
  { key: "feed", label: "Feed", icon: "home" },
  { key: "clips", label: "Clips", icon: "clips" },
  { key: "recruitment", label: "Recruit", icon: "recruitment" },
  { key: "matchday", label: "Matchday", icon: "cup" },
];

type Reply = {
  id: string;
  authorName: string;
  isBetaBot?: boolean;
  parentId: string;
  body: string;
  createdAt: string;
};

function relativeTime(iso: string): string {
  const ms = Date.now() - new Date(iso).getTime();
  if (!Number.isFinite(ms) || ms < 0) return formatIst(iso);
  const mins = Math.floor(ms / 60000);
  if (mins < 1) return "Just now";
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  if (days < 14) return `${days}d ago`;
  return formatIst(iso);
}

export default function Community() {
  const { user } = useAuth();
  const [section, setSection] = useState<SectionKey>("feed");
  const [tab, set] = useState("FOR_YOU");
  const [sport, filter] = useState("");
  const [text, search] = useState("");
  const [q, query] = useState("");
  const [author, view] = useState("");
  const [includeBots, setIncludeBots] = useState(true);
  const draftKey = "pg-post-draft:" + user?.userId + ":" + section;
  const [composerOpen, setComposerOpen] = useState(false);
  const [version, bump] = useState(0);
  const a = useAction();
  const [photoVersion, resetPhoto] = useState(0);
  const teams = useData<Team[]>(user ? "/teams/mine" : null);
  const clubs = useData<{ id: string; name: string }[]>(user ? "/clubs" : null);
  const audience = ["NATIONAL", "STATE"].includes(tab) ? tab : "DISTRICT";
  const [linked, link] = useState("");

  useEffect(() => {
    const timer = setTimeout(() => query(text), 260);
    return () => clearTimeout(timer);
  }, [text]);

  useEffect(() => {
    const sp = new URLSearchParams(location.search);
    link(sp.get("id") || "");
    const t = sp.get("tab")?.toUpperCase();
    if (
      t &&
      [
        "FOR_YOU",
        "LATEST",
        "FOLLOWING",
        "DISTRICT",
        "STATE",
        "NATIONAL",
        "SAVED",
      ].includes(t)
    ) {
      set(t);
    }
    const sec = sp.get("section")?.toLowerCase();
    if (sec && ["feed", "clips", "recruitment", "matchday"].includes(sec)) {
      setSection(sec as SectionKey);
    }
  }, []);

  function selectSection(next: SectionKey) {
    setSection(next);
    const url = new URL(location.href);
    url.searchParams.set("section", next);
    history.replaceState(null, "", url.toString());
  }

  function selectTab(next: string) {
    set(next);
    view("");
    link("");
    const url = new URL(location.href);
    url.searchParams.set("tab", next);
    url.searchParams.delete("id");
    history.replaceState(null, "", url.toString());
  }

  const handleTagClick = useCallback((tag: string) => {
    search(tag);
    query(tag);
    if (section === "clips") {
      selectSection("feed");
    }
  }, [section]);

  const effectiveAudience =
    section === "recruitment" || section === "matchday" ? "LATEST" : tab;

  const allowedTypes = useMemo(() => {
    if (section === "recruitment") return ["RECRUITMENT", "INVITATION"];
    if (section === "matchday")
      return ["RESULT", "HIGHLIGHT", "TRAINING", "ACHIEVEMENT"];
    return null;
  }, [section]);

  const path =
    "/posts?audience=" +
    effectiveAudience +
    "&sport=" +
    sport +
    "&q=" +
    encodeURIComponent(q) +
    "&includeBots=" +
    includeBots +
    (author ? "&author=" + author : "") +
    (linked ? "&postId=" + linked : "");

  const defaultPostType =
    section === "recruitment"
      ? "RECRUITMENT"
      : section === "matchday"
        ? "RESULT"
        : "UPDATE";

  return (
    <>
      <Heading title="Community" kicker="Sidelines · Clips · Recruiting">
        {user ? (
          <button
            type="button"
            className="btn lime pgCompactAction"
            onClick={() => {
              if (section === "clips") selectSection("feed");
              setComposerOpen((o) => !o);
            }}
          >
            <Icon name={composerOpen ? "close" : "createPost"} size={16} />
            {composerOpen ? "Close" : "New post"}
          </button>
        ) : (
          <Link className="btn lime pgCompactAction" href="/login">
            Sign in to post
          </Link>
        )}
      </Heading>

      {/* Primary Community Section Switcher */}
      <div className="pgCommSections" role="tablist" aria-label="Community sections">
        {SECTIONS.map((s) => {
          const active = section === s.key;
          return (
            <button
              key={s.key}
              type="button"
              role="tab"
              aria-selected={active}
              className={"pgCommTab" + (active ? " is-active" : "")}
              onClick={() => selectSection(s.key)}
            >
              <Icon name={s.icon} size={16} filled={active && s.key === "clips"} />
              <span>{s.label}</span>
            </button>
          );
        })}
      </div>

      {/* Audience strip (only for Feed) + compact inline search/sport bar */}
      <div className="pgCommToolbar">
        {section === "feed" ? (
          <div className="segments feedTabs">
            {[
              "FOR_YOU",
              "LATEST",
              "FOLLOWING",
              "DISTRICT",
              "STATE",
              "NATIONAL",
              "SAVED",
            ]
              .filter((t) => user || !["FOLLOWING", "SAVED"].includes(t))
              .map((t) => (
                <button
                  key={t}
                  aria-pressed={tab === t}
                  onClick={() => selectTab(t)}
                >
                  {label(t)}
                </button>
              ))}
          </div>
        ) : section === "recruitment" ? (
          <div className="pgSectionBanner is-recruit">
            <div className="pgSectionBannerText">
              <Icon name="recruitment" size={18} />
              <div>
                <strong>Recruitment &amp; Match Calls</strong>
                <small>Open roster spots, guest calls, and friendly invites.</small>
              </div>
            </div>
            <div className="row" style={{ gap: 8 }}>
              <Link href="/find?open=true" className="btn secondary pgMiniBtn">
                Recruiting teams
              </Link>
              <Link href="/challenges" className="btn pgMiniBtn">
                Open challenges
              </Link>
            </div>
          </div>
        ) : section === "matchday" ? (
          <div className="pgSectionBanner is-matchday">
            <div className="pgSectionBannerText">
              <Icon name="cup" size={18} />
              <div>
                <strong>Matchday &amp; Highlights</strong>
                <small>Results, training recaps, highlights, and milestones.</small>
              </div>
            </div>
            <div className="row" style={{ gap: 8 }}>
              <Link href="/matches" className="btn secondary pgMiniBtn">
                Match Centre
              </Link>
              <Link href="/standings" className="btn pgMiniBtn">
                Rankings
              </Link>
            </div>
          </div>
        ) : null}

        <div className="pgCommFilterBar">
          <div className="pgSearchBox">
            <Icon name="search" size={16} />
            <input
              type="search"
              aria-label="Search posts"
              placeholder="Search posts or #tags…"
              value={text}
              onChange={(e) => search(e.target.value)}
            />
          </div>
          <select
            value={sport}
            onChange={(e) => filter(e.target.value)}
            aria-label="Filter sport"
            className="pgSportSelect"
          >
            <option value="">Every sport</option>
            {codes.map((c) => (
              <option key={c} value={c}>
                {label(c)}
              </option>
            ))}
          </select>
          <label className="row pgBotToggle">
            <input
              type="checkbox"
              checked={includeBots}
              onChange={(e) => setIncludeBots(e.target.checked)}
            />
            <span>Beta Bots</span>
          </label>
          {linked && (
            <button
              type="button"
              className="inline"
              onClick={() => link("")}
            >
              Show all
            </button>
          )}
          {author && (
            <button
              type="button"
              className="inline"
              onClick={() => view("")}
            >
              Clear author ×
            </button>
          )}
        </div>
      </div>

      {/* Collapsible Composer */}
      {user && composerOpen && section !== "clips" && (
        <form
          key={draftKey + audience + defaultPostType}
          className="card flow pgComposeDrawer"
          onSubmit={(e) => {
            e.preventDefault();
            const f = e.currentTarget;
            a.run(async () => {
              const data = fields(f);
              const file =
                f.querySelector<HTMLInputElement>("input[type=file]")
                  ?.files?.[0];
              const photo = await preparePhoto(file);
              await send("/posts", {
                ...data,
                teamId: data.identity.startsWith("team:")
                  ? data.identity.slice(5)
                  : undefined,
                clubId: data.identity.startsWith("club:")
                  ? data.identity.slice(5)
                  : undefined,
                galleryTeamId: data.galleryTeamId || undefined,
                audience,
                photo,
              });
              resetPhoto((n) => n + 1);
              f.reset();
              if (typeof window !== "undefined")
                localStorage.removeItem(draftKey);
              bump((n) => n + 1);
              setComposerOpen(false);
              return "Published to " + label(audience);
            });
          }}
        >
          <label>
            Share with your {label(audience).toLowerCase()} feed
            <textarea
              required
              name="body"
              defaultValue={
                typeof window !== "undefined"
                  ? localStorage.getItem(draftKey) || ""
                  : ""
              }
              onChange={(e) => {
                if (typeof window !== "undefined")
                  localStorage.setItem(draftKey, e.target.value);
              }}
              placeholder="Share a highlight, match call, or find a teammate…"
              maxLength={2000}
            />
          </label>
          <div className="pgComposeRow">
            <label>
              Post type
              <select name="postType" defaultValue={defaultPostType}>
                {[
                  "UPDATE",
                  "HIGHLIGHT",
                  "RESULT",
                  "RECRUITMENT",
                  "INVITATION",
                  "TRAINING",
                  "VENUE",
                  "ANNOUNCEMENT",
                  "ACHIEVEMENT",
                  "OPINION",
                ].map((x) => (
                  <option key={x} value={x}>
                    {label(x)}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Sport
              <select name="sportCode">
                {codes.map((x) => (
                  <option key={x} value={x}>
                    {label(x)}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Publish as
              <select name="identity">
                <option value="">Myself</option>
                {teams.data
                  ?.filter((t) => t.canManage)
                  .map((t) => (
                    <option key={t.id} value={"team:" + t.id}>
                      {t.name}
                    </option>
                  ))}
                {clubs.data?.map((t) => (
                  <option key={t.id} value={"club:" + t.id}>
                    {t.name}
                  </option>
                ))}
              </select>
            </label>
          </div>
          <PhotoInput key={photoVersion} />
          <Feedback state={a} />
          <div className="row" style={{ justifyContent: "flex-end" }}>
            <button
              type="button"
              className="btn secondary"
              onClick={() => setComposerOpen(false)}
            >
              Cancel
            </button>
            <button className="btn lime" disabled={a.busy}>
              Publish to {label(audience)}
            </button>
          </div>
        </form>
      )}

      {section === "clips" ? (
        <ClipsView
          sport={sport}
          q={q}
          includeBots={includeBots}
          initialId={linked}
          onTagClick={handleTagClick}
          onViewAuthor={(id) => {
            view(id);
            selectSection("feed");
          }}
        />
      ) : (
        <div className="pgCommLayout">
          <Timeline
            key={path + version + section}
            path={path}
            view={view}
            allowedTypes={allowedTypes}
            onTagClick={handleTagClick}
            onOpenClips={(postId) => {
              link(postId);
              selectSection("clips");
            }}
          />
          <aside className="pgCommRail">
            <div className="card compact pgClipsPromo">
              <div className="row" style={{ gap: 8 }}>
                <span className="pgPromoIcon">
                  <Icon name="clips" size={18} />
                </span>
                <div>
                  <strong>Watch Clips</strong>
                  <small className="muted">Full-screen vertical highlights</small>
                </div>
              </div>
              <p className="muted" style={{ fontSize: "0.84rem", margin: 0 }}>
                Swipe through community matchday visuals, highlights, and training snapshots in a focused 9:16 stream.
              </p>
              <button
                type="button"
                className="btn lime"
                onClick={() => selectSection("clips")}
              >
                <Icon name="play" size={15} filled />
                Open Clips
              </button>
            </div>
            <div className="card compact flow">
              <strong style={{ fontSize: "0.9rem" }}>Explore sections</strong>
              <button
                type="button"
                className="pgRailLink"
                onClick={() => selectSection("recruitment")}
              >
                <Icon name="recruitment" size={16} />
                <span>Recruitment &amp; invites</span>
                <Icon name="arrow" size={14} />
              </button>
              <button
                type="button"
                className="pgRailLink"
                onClick={() => selectSection("matchday")}
              >
                <Icon name="cup" size={16} />
                <span>Results &amp; matchday</span>
                <Icon name="arrow" size={14} />
              </button>
              <Link href="/find?open=true" className="pgRailLink">
                <Icon name="findOpponent" size={16} />
                <span>Find recruiting teams</span>
                <Icon name="arrow" size={14} />
              </Link>
              <Link href="/standings" className="pgRailLink">
                <Icon name="ranking" size={16} />
                <span>District standings</span>
                <Icon name="arrow" size={14} />
              </Link>
            </div>
            {tab === "FOR_YOU" && section === "feed" && (
              <div className="card compact">
                <small className="muted">
                  <strong>For you</strong> ranks posts by your sports, follows, likes, location, and recency. Switch to <strong>Latest</strong> for chronological order.
                </small>
              </div>
            )}
          </aside>
        </div>
      )}
    </>
  );
}

function Timeline({
  path,
  view,
  allowedTypes,
  onTagClick,
  onOpenClips,
}: {
  path: string;
  view: (id: string) => void;
  allowedTypes: string[] | null;
  onTagClick: (tag: string) => void;
  onOpenClips: (postId: string) => void;
}) {
  const [posts, replace] = useState<ClipPost[]>([]);
  const [cursor, next] = useState("");
  const [busy, wait] = useState(true);
  const [done, end] = useState(false);
  const [failure, error] = useState("");
  const [retry, reload] = useState(0);
  const sentinel = useRef<HTMLDivElement>(null);

  const patchStory = useCallback((post: ClipPost, data: Partial<ClipPost>) => {
    replace((old) =>
      old.map((o) => {
        if (o.id === post.id) return { ...o, ...data };
        if (
          data.following !== undefined &&
          o.authorKind === post.authorKind &&
          o.authorUserId === post.authorUserId
        ) {
          return {
            ...o,
            following: data.following,
            followsYou: data.followsYou ?? o.followsYou,
            mutual:
              data.mutual ??
              (data.following && !!(data.followsYou ?? o.followsYou)),
          };
        }
        return o;
      }),
    );
  }, []);

  useEffect(() => {
    const onFollow = (e: Event) => {
      const d = (e as CustomEvent<FollowEventDetail>).detail;
      if (!d) return;
      replace((old) =>
        old.map((o) =>
          o.authorKind === d.kind && o.authorUserId === d.targetId
            ? {
                ...o,
                following: d.isFollowing,
                followsYou: d.followsYou ?? o.followsYou,
                mutual:
                  d.mutual ??
                  (d.isFollowing && !!(d.followsYou ?? o.followsYou)),
              }
            : o,
        ),
      );
    };
    window.addEventListener("pg-follow", onFollow);
    return () => window.removeEventListener("pg-follow", onFollow);
  }, []);

  const removeStory = useCallback(
    (id: string) => replace((old) => old.filter((o) => o.id !== id)),
    [],
  );

  useEffect(() => {
    const c = new AbortController();
    wait(true);
    error("");
    apiFetch<ClipPost[]>(path + (cursor ? "&before=" + cursor : ""), {
      signal: c.signal,
    })
      .then((batch) => {
        if (c.signal.aborted) return;
        replace((old) => [
          ...old,
          ...batch.filter((p) => !old.some((o) => o.id === p.id)),
        ]);
        end(batch.length < 20);
        wait(false);
      })
      .catch((e) => {
        if (!c.signal.aborted) {
          error(message(e));
          wait(false);
        }
      });
    return () => c.abort();
  }, [path, cursor, retry]);

  useEffect(() => {
    if (done || busy || failure || !sentinel.current || !posts.length) return;
    const observer = new IntersectionObserver(
      ([e]) => {
        if (e.isIntersecting) next(posts[posts.length - 1].cursor);
      },
      { rootMargin: "480px" },
    );
    observer.observe(sentinel.current);
    return () => observer.disconnect();
  }, [posts, busy, done, failure]);

  const visible = useMemo(
    () =>
      allowedTypes ? posts.filter((p) => allowedTypes.includes(p.postType)) : posts,
    [posts, allowedTypes],
  );

  // Auto-load next page if filtered section starts empty/sparse while more exist
  useEffect(() => {
    if (
      allowedTypes &&
      !busy &&
      !done &&
      !failure &&
      visible.length < 4 &&
      posts.length > 0 &&
      posts.length < 60
    ) {
      next(posts[posts.length - 1].cursor);
    }
  }, [allowedTypes, busy, done, failure, visible.length, posts]);

  return (
    <div className="flow">
      {visible.map((p) => (
        <Story
          key={p.id}
          p={p}
          view={view}
          patchStory={patchStory}
          removeStory={removeStory}
          onTagClick={onTagClick}
          onOpenClips={onOpenClips}
        />
      ))}
      {done && !visible.length && (
        <div className="empty">
          No posts in this section yet. Try another sport or switch to Feed.
        </div>
      )}
      {busy && (
        <div role="status" className="flow">
          <span className="sr-only">Loading posts…</span>
          <SkeletonCard variant="feed" />
          <SkeletonCard variant="feed" />
        </div>
      )}
      {failure && (
        <div className="error">
          {failure}
          <button className="inline" onClick={() => reload((n) => n + 1)}>
            Retry
          </button>
        </div>
      )}
      <div ref={sentinel} />
    </div>
  );
}

const Story = memo(function Story({
  p,
  patchStory,
  removeStory,
  view,
  onTagClick,
  onOpenClips,
}: {
  p: ClipPost;
  patchStory: (post: ClipPost, data: Partial<ClipPost>) => void;
  removeStory: (id: string) => void;
  view: (id: string) => void;
  onTagClick: (tag: string) => void;
  onOpenClips: (postId: string) => void;
}) {
  const { user } = useAuth();
  const a = useAction();
  const [busyOps, setBusyOps] = useState<Record<string, boolean>>({});
  const [opError, setOpError] = useState("");
  const base = "/posts/" + p.id;
  const [open, expand] = useState(false);
  const [parent, reply] = useState<Reply>();
  const [pending, add] = useState("");
  const [expandedCopy, setExpandedCopy] = useState(false);

  const patch = (data: Partial<ClipPost>) => patchStory(p, data);
  const remove = () => removeStory(p.id);
  const comments = useData<Reply[]>(open && user ? base + "/comments" : null, true);
  const meta = postTypeMeta(p.postType);
  const copy = useMemo(() => parsePostCopy(p.body), [p.body]);
  const showBackdrop =
    !p.photoDescription && ["HIGHLIGHT", "RESULT"].includes(p.postType);

  async function toggle(action: "like" | "bookmark" | "follow") {
    if (busyOps[action]) return;
    const key =
        action === "like"
          ? "liked"
          : action === "follow"
            ? "following"
            : "saved",
      enabled = !p[key],
      prevLikes = p.likes;
    setOpError("");
    setBusyOps((b) => ({ ...b, [action]: true }));
    patch({
      [key]: enabled,
      likes: prevLikes + (action === "like" ? (enabled ? 1 : -1) : 0),
    });
    try {
      const r = await send<{
        likes: number;
        enabled: boolean;
        isFollowing?: boolean;
        followsYou?: boolean;
        mutual?: boolean;
        followers?: number;
      }>(base + "/" + action + "?enabled=" + enabled, undefined, "PUT");
      if (action === "follow") {
        const isFollowing = r.isFollowing ?? r.enabled;
        patch({
          following: isFollowing,
          followsYou: r.followsYou ?? p.followsYou,
          mutual: r.mutual ?? (isFollowing && !!(r.followsYou ?? p.followsYou)),
          likes: r.likes,
        });
        emitFollowChange({
          kind: (p.authorKind === "TEAM" || p.authorKind === "CLUB"
            ? p.authorKind
            : "PLAYER") as "PLAYER" | "TEAM" | "CLUB",
          targetId: p.authorUserId,
          isFollowing,
          followsYou: r.followsYou,
          mutual: r.mutual,
          followers: r.followers,
        });
      } else {
        patch({ [key]: r.enabled, likes: r.likes });
      }
    } catch (e) {
      patch({ [key]: !enabled, likes: prevLikes });
      setOpError(message(e));
    } finally {
      setBusyOps((b) => ({ ...b, [action]: false }));
    }
  }

  const displayBody =
    expandedCopy || copy.text.length <= 220
      ? copy.text
      : copy.text.slice(0, 218).trimEnd() + "…";

  return (
    <article className={`card story pgStoryV2 is-${meta.tone}`} id={p.id}>
      <header className="between">
        <div className="row" style={{ gap: 11, flexWrap: "nowrap" }}>
          <button
            type="button"
            className="pgAvatarBtn"
            aria-label={`Filter by ${p.authorName}`}
            onClick={() => view(p.authorUserId)}
          >
            <Crest name={p.authorName} size={40} />
          </button>
          <div style={{ minWidth: 0 }}>
            <div className="row" style={{ gap: 6 }}>
              <button
                type="button"
                className="pgAuthorLink"
                onClick={() => view(p.authorUserId)}
              >
                <strong>{p.authorName}</strong>
              </button>
              {p.isBetaBot && <span className="rolePill">Beta Bot User</span>}
            </div>
            <small className="pgPostMeta">
              {p.authorKind !== "PLAYER" && label(p.authorKind) + " · "}
              {relativeTime(p.createdAt)} · {label(p.audience)}
            </small>
          </div>
        </div>
        {user && !p.mine && (
          <button
            type="button"
            className={
              p.following
                ? "pgFollowBtn is-following"
                : p.followsYou
                  ? "pgFollowBtn is-back"
                  : "pgFollowBtn"
            }
            disabled={!!busyOps.follow}
            onClick={() => toggle("follow")}
          >
            {followActionText(p.following, p.followsYou)}
          </button>
        )}
      </header>

      {/* Structured category + sport strip */}
      <div className="pgBadgeRow">
        <span className={`pgTypePill is-${meta.tone}`}>
          <Icon name={meta.icon} size={12} />
          {meta.label}
        </span>
        <span className="pgSportChip">
          <Icon name={sportIcon(p.sportCode)} size={12} />
          {label(p.sportCode)}
        </span>
      </div>

      {opError && (
        <small className="error" role="alert">
          {opError}
        </small>
      )}

      <div className="pgStoryBody">
        <p>{displayBody}</p>
        {copy.text.length > 220 && (
          <button
            type="button"
            className="inline"
            onClick={() => setExpandedCopy((v) => !v)}
          >
            {expandedCopy ? "Show less" : "Read more"}
          </button>
        )}
        {copy.tags.length > 0 && (
          <div className="pgTagRow">
            {copy.tags.map((tag) => (
              <button
                key={tag}
                type="button"
                className="pgHashChip"
                onClick={() => onTagClick(tag)}
              >
                #{tag}
              </button>
            ))}
          </div>
        )}
      </div>

      {p.photoDescription ? (
        <SportPhoto id={p.id} description={p.photoDescription} />
      ) : showBackdrop ? (
        <button
          type="button"
          className="pgStoryVisual"
          onClick={() => onOpenClips(p.id)}
          aria-label={`Open ${label(p.sportCode)} highlight in Clips`}
        >
          <img
            src={sportBackdrop(p.sportCode)}
            alt=""
            loading="lazy"
            decoding="async"
          />
          <div className="pgStoryVisualScrim" />
          <div className="pgStoryVisualOverlay">
            <span className="pgClipBadge">
              <Icon name="clips" size={13} />
              Watch in Clips · Demo visual
            </span>
            <span className="pgPlayCircle">
              <Icon name="play" size={16} filled />
            </span>
          </div>
        </button>
      ) : null}

      <div className="between pgActionRow">
        <div className="row" style={{ gap: 6 }}>
          <button
            type="button"
            className={"react likeBtn" + (p.liked ? " is-liked" : "")}
            aria-label={"Like " + p.likes}
            aria-pressed={p.liked}
            disabled={!user || !!busyOps.like}
            onClick={() => toggle("like")}
          >
            <Icon name="heart" size={17} filled={p.liked} />
            <span>{p.likes}</span>
          </button>
          <button
            type="button"
            className={"react" + (open ? " is-open" : "")}
            aria-label={p.comments + (p.comments === 1 ? " reply" : " replies")}
            aria-expanded={open}
            onClick={() => expand(!open)}
          >
            <Icon name="comment" size={17} />
            <span>{p.comments}</span>
          </button>
          <button
            type="button"
            className={"react saveBtn" + (p.saved ? " is-saved" : "")}
            aria-label="Bookmark"
            aria-pressed={p.saved}
            disabled={!user || !!busyOps.bookmark}
            onClick={() => toggle("bookmark")}
          >
            <Icon name="bookmark" size={17} filled={p.saved} />
          </button>
          <button
            type="button"
            className="react"
            aria-label="Open as clip"
            title="Watch in Clips"
            onClick={() => onOpenClips(p.id)}
          >
            <Icon name="clips" size={17} />
          </button>
          <button
            type="button"
            className="react"
            aria-label="Copy link"
            onClick={() =>
              a.run(async () => {
                await navigator.clipboard.writeText(
                  location.origin + "/community?id=" + p.id,
                );
                return "Link copied.";
              })
            }
          >
            <Icon name="share" size={16} />
          </button>
        </div>
        {user &&
          (p.mine ? (
            <div className="row" style={{ gap: 10 }}>
              <button
                type="button"
                className="inline"
                onClick={() =>
                  a.run(async () => {
                    const body = prompt("Edit post", p.body);
                    if (body) {
                      await send(base, { body }, "PUT");
                      patch({ body });
                    }
                  })
                }
              >
                Edit
              </button>
              <button
                type="button"
                className="inline"
                onClick={() =>
                  a.run(async () => {
                    if (confirm("Delete this post?")) {
                      await send(base, undefined, "DELETE");
                      remove();
                    }
                  })
                }
              >
                Delete
              </button>
            </div>
          ) : (
            <button
              type="button"
              className="pgSubtleAction"
              onClick={() =>
                a.run(async () => {
                  const details = prompt("What should a moderator review?");
                  if (details) {
                    await send("/reports", {
                      targetType: "POST",
                      targetId: p.id,
                      reasonCode: "COMMUNITY",
                      details,
                    });
                    remove();
                  }
                })
              }
            >
              Report
            </button>
          ))}
      </div>

      <Feedback state={a} />

      {open && (
        <section className="pgDiscussion">
          {user ? (
            <form
              className="flow"
              style={{ gap: 8 }}
              onSubmit={(e) => {
                e.preventDefault();
                const form = e.currentTarget;
                const body = (fields(form).body || "").trim();
                if (!body) return;
                a.run(async () => {
                  add(body);
                  patch({ comments: p.comments + 1 });
                  try {
                    await send(base + "/comments", {
                      body,
                      parentId: parent?.id,
                    });
                    form.reset();
                    reply(undefined);
                    comments.reload();
                  } catch (e) {
                    patch({ comments: p.comments });
                    throw e;
                  } finally {
                    add("");
                  }
                });
              }}
            >
              {parent && (
                <button
                  type="button"
                  className="pgReplyTarget"
                  onClick={() => reply(undefined)}
                >
                  Replying to {parent.authorName} ×
                </button>
              )}
              <div className="pgReplyBar">
                <input
                  name="body"
                  aria-label="Comment"
                  placeholder="Write a reply…"
                  required
                  maxLength={2000}
                />
                <button className="btn pgReplyBtn" disabled={a.busy}>
                  {a.busy ? "…" : "Reply"}
                </button>
              </div>
            </form>
          ) : (
            <p className="muted" style={{ fontSize: "0.86rem", margin: 0 }}>
              <Link href="/login" className="inline">
                Sign in
              </Link>{" "}
              to reply to this discussion.
            </p>
          )}
          {pending && (
            <p className="muted" style={{ fontSize: "0.84rem", margin: 0 }}>
              {pending} · Sending…
            </p>
          )}
          {user && (
            <Result load={comments} empty="Start this conversation.">
            {(rows) => (
              <div className="pgCommentList">
                {rows.map((c) => (
                  <div key={c.id} className="pgCommentItem">
                    <Crest name={c.authorName} size={28} />
                    <div className="pgCommentBody">
                      {c.parentId && (
                        <small className="pgCommentQuote">
                          ↳{" "}
                          {rows.find((r) => r.id === c.parentId)?.body ||
                            "Earlier comment"}
                        </small>
                      )}
                      <div className="row" style={{ gap: 6 }}>
                        <strong>{c.authorName}</strong>
                        {c.isBetaBot && (
                          <span className="rolePill">Beta Bot User</span>
                        )}
                        <small className="muted">
                          {relativeTime(c.createdAt)}
                        </small>
                      </div>
                      <p>{c.body}</p>
                      {user && (
                        <button
                          type="button"
                          className="pgReplyLink"
                          onClick={() => reply(c)}
                        >
                          Reply
                        </button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Result>
          )}
        </section>
      )}
    </article>
  );
});
