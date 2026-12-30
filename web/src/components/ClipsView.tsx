"use client";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useAuth } from "@/lib/auth";
import { API_BASE, apiFetch, formatIst } from "@/lib/api";
import {
  FollowEventDetail,
  Post,
  emitFollowChange,
  fields,
  followActionText,
  label,
  message,
  send,
  useData,
} from "@/lib/data";
import { Crest, Icon, IconName, Result } from "./ui";

export type ClipPost = Post & {
  cursor: string;
  authorKind: string;
  isBetaBot?: boolean;
  liked: boolean;
  saved: boolean;
  following: boolean;
  followsYou?: boolean;
  mutual?: boolean;
  mine: boolean;
};

type ClipReply = {
  id: string;
  authorName: string;
  isBetaBot?: boolean;
  parentId: string;
  body: string;
  createdAt: string;
};

export function sportBackdrop(code: string): string {
  const up = (code || "").toUpperCase();
  if (up.startsWith("FOOTBALL")) return "/FOOTBALL.webp";
  if (up.startsWith("CRICKET")) return "/CRICKET.webp";
  if (up.startsWith("VOLLEYBALL")) return "/VOLLEYBALL.webp";
  if (up.startsWith("BASKETBALL")) return "/BASKETBALL.webp";
  if (up.startsWith("BADMINTON")) return "/BADMINTON.webp";
  if (up.startsWith("TENNIS")) return "/TENNIS.webp";
  if (up.startsWith("TABLE_TENNIS")) return "/pitch1.webp";
  return "/pitch0.webp";
}

export function sportIcon(code: string): IconName {
  const up = (code || "").toUpperCase();
  if (up.startsWith("FOOTBALL")) return "FOOTBALL";
  if (up.startsWith("CRICKET")) return "CRICKET";
  if (up.startsWith("VOLLEYBALL")) return "VOLLEYBALL";
  if (up.startsWith("BASKETBALL")) return "BASKETBALL";
  if (up.startsWith("HOCKEY")) return "HOCKEY";
  if (up.startsWith("BADMINTON")) return "BADMINTON";
  if (up.startsWith("TABLE_TENNIS")) return "TABLE_TENNIS";
  if (up.startsWith("TENNIS")) return "TENNIS";
  return "bolt";
}

export function postTypeMeta(type: string): {
  icon: IconName;
  tone: string;
  label: string;
} {
  switch ((type || "").toUpperCase()) {
    case "RECRUITMENT":
      return { icon: "recruitment", tone: "recruit", label: "Recruitment" };
    case "INVITATION":
      return { icon: "challenge", tone: "invite", label: "Match Invite" };
    case "HIGHLIGHT":
      return { icon: "clips", tone: "highlight", label: "Highlight" };
    case "RESULT":
      return { icon: "cup", tone: "result", label: "Match Result" };
    case "TRAINING":
      return { icon: "bolt", tone: "training", label: "Training" };
    case "VENUE":
      return { icon: "pin", tone: "venue", label: "Venue Tip" };
    case "ANNOUNCEMENT":
      return { icon: "bell", tone: "announce", label: "Announcement" };
    case "ACHIEVEMENT":
      return { icon: "medal", tone: "result", label: "Achievement" };
    case "OPINION":
      return { icon: "comment", tone: "opinion", label: "Discussion" };
    default:
      return { icon: "createPost", tone: "update", label: label(type || "UPDATE") };
  }
}

/** Splits raw synthetic suffixes and hashtags out of post text so cards read cleanly. */
export function parsePostCopy(raw: string): { text: string; tags: string[] } {
  const safe = raw || "";
  const cleaned = safe
    .replace(/\s*\[[0-9a-zA-Z_-]{1,8}\]\s*$/g, "")
    .replace(/\s*\(synthetic demo post\)\.?/gi, "")
    .trim();
  const tags: string[] = [];
  const seen = new Set<string>();
  const withoutTags = cleaned
    .replace(/#([A-Za-z0-9_]+)/g, (_m, tag: string) => {
      const key = tag.toLowerCase();
      if (!seen.has(key) && tags.length < 5) {
        seen.add(key);
        tags.push(tag);
      }
      return "";
    })
    .replace(/\s{2,}/g, " ")
    .replace(/\s+([.,!?])/g, "$1")
    .trim();
  return { text: withoutTags || cleaned, tags };
}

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

export function ClipsView({
  sport,
  q,
  includeBots,
  initialId,
  onTagClick,
  onViewAuthor,
}: {
  sport: string;
  q: string;
  includeBots: boolean;
  initialId?: string;
  onTagClick: (tag: string) => void;
  onViewAuthor: (authorId: string) => void;
}) {
  const { user } = useAuth();
  const [clips, setClips] = useState<ClipPost[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);
  const [activeIndex, setActiveIndex] = useState(0);
  const [paused, setPaused] = useState(false);
  const [burstId, setBurstId] = useState<string | null>(null);
  const [flash, setFlash] = useState<"play" | "pause" | null>(null);
  const [toast, setToast] = useState("");
  const [busyOps, setBusyOps] = useState<Record<string, boolean>>({});
  const [drawerPostId, setDrawerPostId] = useState<string | null>(null);
  const [expandedIds, setExpandedIds] = useState<Record<string, boolean>>({});
  const stageRef = useRef<HTMLDivElement>(null);
  const slideRefs = useRef<(HTMLElement | null)[]>([]);
  const tapTimer = useRef<number | null>(null);

  useEffect(() => {
    const c = new AbortController();
    setLoading(true);
    setError("");
    const base =
      "/posts?audience=LATEST&sport=" +
      encodeURIComponent(sport) +
      "&q=" +
      encodeURIComponent(q) +
      "&includeBots=" +
      includeBots;
    (async () => {
      try {
        const p1 = await apiFetch<ClipPost[]>(base, { signal: c.signal });
        let all = p1;
        if (p1.length === 20) {
          try {
            const p2 = await apiFetch<ClipPost[]>(
              base + "&before=" + p1[p1.length - 1].cursor,
              { signal: c.signal },
            );
            const seen = new Set(p1.map((x) => x.id));
            all = [...p1, ...p2.filter((x) => !seen.has(x.id))];
          } catch {
            // Keep first page if secondary fetch fails
          }
        }
        if (c.signal.aborted) return;
        const priority = (x: ClipPost) => {
          if (initialId && x.id === initialId) return -1;
          if (x.photoDescription) return 0;
          if (x.postType === "HIGHLIGHT") return 1;
          if (x.postType === "RESULT") return 2;
          if (x.postType === "TRAINING") return 3;
          return 4;
        };
        const ordered = [...all].sort((a, b) => priority(a) - priority(b));
        setClips(ordered);
        setActiveIndex(0);
        setLoading(false);
      } catch (e) {
        if (!c.signal.aborted) {
          setError(message(e));
          setLoading(false);
        }
      }
    })();
    return () => c.abort();
  }, [sport, q, includeBots, initialId, reloadKey]);

  // Listen to global follow events so Follow/Follow back stays synced across Feed & Clips.
  useEffect(() => {
    const onFollow = (e: Event) => {
      const d = (e as CustomEvent<FollowEventDetail>).detail;
      if (!d) return;
      setClips((old) =>
        old.map((o) =>
          o.authorKind === d.kind && o.authorUserId === d.targetId
            ? {
                ...o,
                following: d.isFollowing,
                followsYou: d.followsYou ?? o.followsYou,
                mutual:
                  d.mutual ?? (d.isFollowing && !!(d.followsYou ?? o.followsYou)),
              }
            : o,
        ),
      );
    };
    window.addEventListener("pg-follow", onFollow);
    return () => window.removeEventListener("pg-follow", onFollow);
  }, []);

  useEffect(() => {
    const root = stageRef.current;
    if (!root || !clips.length) return;
    const obs = new IntersectionObserver(
      (entries) => {
        for (const en of entries) {
          if (en.isIntersecting && en.intersectionRatio >= 0.6) {
            const idx = Number((en.target as HTMLElement).dataset.index);
            if (Number.isFinite(idx)) setActiveIndex(idx);
          }
        }
      },
      { root, threshold: [0.6] },
    );
    slideRefs.current.forEach((el) => el && obs.observe(el));
    return () => obs.disconnect();
  }, [clips]);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => setToast((cur) => (cur === msg ? "" : cur)), 2000);
  }, []);

  const jump = useCallback(
    (delta: number) => {
      const next = Math.max(0, Math.min(clips.length - 1, activeIndex + delta));
      const el = slideRefs.current[next];
      if (el) el.scrollIntoView({ behavior: "smooth", block: "start" });
      setActiveIndex(next);
    },
    [activeIndex, clips.length],
  );

  // Keyboard navigation when focused inside Clips
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      if (tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT") return;
      if (drawerPostId && e.key === "Escape") {
        setDrawerPostId(null);
        return;
      }
      if (e.key === "ArrowDown" || e.key === "j") {
        e.preventDefault();
        jump(1);
      } else if (e.key === "ArrowUp" || e.key === "k") {
        e.preventDefault();
        jump(-1);
      } else if (e.key === " ") {
        e.preventDefault();
        setPaused((p) => {
          setFlash(p ? "play" : "pause");
          window.setTimeout(() => setFlash(null), 500);
          return !p;
        });
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [drawerPostId, jump]);

  const patchClip = useCallback((id: string, patch: Partial<ClipPost>) => {
    setClips((old) =>
      old.map((o) => (o.id === id ? { ...o, ...patch } : o)),
    );
  }, []);

  const toggle = useCallback(
    async (clip: ClipPost, action: "like" | "bookmark" | "follow", forceOn?: boolean) => {
      if (!user) {
        showToast("Sign in to interact with clips");
        return;
      }
      const opKey = clip.id + ":" + action;
      if (busyOps[opKey]) return;
      const prop =
        action === "like"
          ? "liked"
          : action === "follow"
            ? "following"
            : "saved";
      const enabled = forceOn !== undefined ? forceOn : !clip[prop];
      if (forceOn && clip[prop]) return;
      const prevLikes = clip.likes;
      setBusyOps((b) => ({ ...b, [opKey]: true }));
      patchClip(clip.id, {
        [prop]: enabled,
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
        }>(
          `/posts/${clip.id}/${action}?enabled=${enabled}`,
          undefined,
          "PUT",
        );
        if (action === "follow") {
          const isFollowing = r.isFollowing ?? r.enabled;
          setClips((old) =>
            old.map((o) =>
              o.authorKind === clip.authorKind &&
              o.authorUserId === clip.authorUserId
                ? {
                    ...o,
                    following: isFollowing,
                    followsYou: r.followsYou ?? o.followsYou,
                    mutual:
                      r.mutual ?? (isFollowing && !!(r.followsYou ?? o.followsYou)),
                  }
                : o,
            ),
          );
          emitFollowChange({
            kind: (clip.authorKind === "TEAM" || clip.authorKind === "CLUB"
              ? clip.authorKind
              : "PLAYER") as "PLAYER" | "TEAM" | "CLUB",
            targetId: clip.authorUserId,
            isFollowing,
            followsYou: r.followsYou,
            mutual: r.mutual,
            followers: r.followers,
          });
        } else {
          patchClip(clip.id, { [prop]: r.enabled, likes: r.likes });
        }
      } catch (e) {
        patchClip(clip.id, { [prop]: !enabled, likes: prevLikes });
        showToast(message(e));
      } finally {
        setBusyOps((b) => ({ ...b, [opKey]: false }));
      }
    },
    [busyOps, patchClip, showToast, user],
  );

  const handleStageClick = (clip: ClipPost) => {
    if (tapTimer.current) {
      window.clearTimeout(tapTimer.current);
      tapTimer.current = null;
      // Double tap -> like burst
      setBurstId(clip.id);
      window.setTimeout(
        () => setBurstId((cur) => (cur === clip.id ? null : cur)),
        760,
      );
      if (user && !clip.liked) {
        void toggle(clip, "like", true);
      } else if (!user) {
        showToast("Sign in to like clips");
      }
      return;
    }
    tapTimer.current = window.setTimeout(() => {
      tapTimer.current = null;
      setPaused((p) => {
        setFlash(p ? "play" : "pause");
        window.setTimeout(() => setFlash(null), 500);
        return !p;
      });
    }, 220);
  };

  const drawerClip = useMemo(
    () => clips.find((c) => c.id === drawerPostId) || null,
    [clips, drawerPostId],
  );

  if (loading) {
    return (
      <div className="pgClipsShell" role="status">
        <div className="pgClipFrame pgClipSkeleton">
          <span className="sr-only">Loading clips…</span>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="error between">
        <span>{error}</span>
        <button className="btn secondary" onClick={() => setReloadKey((k) => k + 1)}>
          Retry
        </button>
      </div>
    );
  }

  if (!clips.length) {
    return (
      <div className="empty">
        No clips match these filters yet. Try another sport or search term.
      </div>
    );
  }

  return (
    <div className="pgClipsShell">
      <div className="pgClipsViewport">
        <div
          ref={stageRef}
          className="pgClipsStage"
          aria-label="Community highlight clips"
        >
          {clips.map((clip, idx) => {
            const copy = parsePostCopy(clip.body);
            const meta = postTypeMeta(clip.postType);
            const isActive = idx === activeIndex;
            const expanded = !!expandedIds[clip.id];
            const mediaSrc = clip.photoDescription
              ? `${API_BASE}/posts/${clip.id}/photo`
              : sportBackdrop(clip.sportCode);
            return (
              <article
                key={clip.id}
                data-index={idx}
                ref={(el) => {
                  slideRefs.current[idx] = el;
                }}
                className={
                  "pgClipSlide" +
                  (isActive && !paused ? " is-playing" : "") +
                  (isActive ? " is-active" : "")
                }
              >
                <div
                  className="pgClipMediaWrap"
                  onClick={() => handleStageClick(clip)}
                  role="button"
                  tabIndex={0}
                  aria-label={paused ? "Play clip motion" : "Pause clip motion"}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") handleStageClick(clip);
                  }}
                >
                  <img
                    src={mediaSrc}
                    alt={clip.photoDescription || `${label(clip.sportCode)} visual highlight`}
                    className="pgClipImg"
                    loading={idx < 2 ? "eager" : "lazy"}
                    decoding="async"
                  />
                  <div className="pgClipScrimTop" />
                  <div className="pgClipScrimBottom" />

                  {isActive && !paused && (
                    <div className="pgClipProgress" aria-hidden>
                      <span key={clip.id} />
                    </div>
                  )}

                  {burstId === clip.id && (
                    <div className="pgReelHeart" aria-hidden>
                      <Icon name="heart" size={84} filled />
                    </div>
                  )}

                  {isActive && flash && (
                    <div className="pgClipFlash" aria-hidden>
                      <Icon name={flash === "play" ? "play" : "pause"} size={34} filled />
                    </div>
                  )}
                </div>

                {/* Top chrome */}
                <div className="pgClipTopBar">
                  <span className="pgClipBadge">
                    <Icon name={clip.photoDescription ? "image" : "clips"} size={13} />
                    {clip.photoDescription
                      ? "Community photo"
                      : "Highlight clip · Demo visual"}
                  </span>
                  <div className="pgClipTopRight">
                    <span className="pgClipCounter">
                      {idx + 1} / {clips.length}
                    </span>
                    <button
                      type="button"
                      className="pgClipMiniBtn"
                      aria-label={paused ? "Resume animation" : "Pause animation"}
                      onClick={(e) => {
                        e.stopPropagation();
                        setPaused((p) => !p);
                      }}
                    >
                      <Icon name={paused ? "play" : "pause"} size={15} filled />
                    </button>
                  </div>
                </div>

                {/* Right glassmorphic action rail */}
                <div className="pgClipRail" aria-label="Clip actions">
                  <button
                    type="button"
                    className={"pgRailBtn" + (clip.liked ? " is-liked" : "")}
                    aria-pressed={clip.liked}
                    aria-label={`Like (${clip.likes})`}
                    disabled={!!busyOps[clip.id + ":like"]}
                    onClick={() => void toggle(clip, "like")}
                  >
                    <span className="pgRailIcon">
                      <Icon name="heart" size={22} filled={clip.liked} />
                    </span>
                    <span>{clip.likes}</span>
                  </button>
                  <button
                    type="button"
                    className="pgRailBtn"
                    aria-label={`Comments (${clip.comments})`}
                    onClick={() => setDrawerPostId(clip.id)}
                  >
                    <span className="pgRailIcon">
                      <Icon name="comment" size={22} />
                    </span>
                    <span>{clip.comments}</span>
                  </button>
                  <button
                    type="button"
                    className={"pgRailBtn" + (clip.saved ? " is-saved" : "")}
                    aria-pressed={clip.saved}
                    aria-label="Bookmark clip"
                    disabled={!!busyOps[clip.id + ":bookmark"]}
                    onClick={() => void toggle(clip, "bookmark")}
                  >
                    <span className="pgRailIcon">
                      <Icon name="bookmark" size={21} filled={clip.saved} />
                    </span>
                    <span>{clip.saved ? "Saved" : "Save"}</span>
                  </button>
                  <button
                    type="button"
                    className="pgRailBtn"
                    aria-label="Share clip"
                    onClick={async () => {
                      const url = `${location.origin}/community?section=clips&id=${clip.id}`;
                      try {
                        await navigator.clipboard.writeText(url);
                        showToast("Clip link copied");
                      } catch {
                        showToast("Copy failed");
                      }
                    }}
                  >
                    <span className="pgRailIcon">
                      <Icon name="share" size={21} />
                    </span>
                    <span>Share</span>
                  </button>
                </div>

                {/* Bottom overlay caption & author */}
                <div className="pgClipCaption">
                  <div className="pgClipAuthorRow">
                    <button
                      type="button"
                      className="pgClipAuthorBtn"
                      onClick={() => onViewAuthor(clip.authorUserId)}
                    >
                      <Crest name={clip.authorName} size={34} />
                      <div className="pgClipAuthorText">
                        <span className="pgClipAuthorName">
                          {clip.authorName}
                          {clip.isBetaBot && (
                            <span className="pgClipBotPill">Beta Bot User</span>
                          )}
                        </span>
                        <span className="pgClipMetaLine">
                          {relativeTime(clip.createdAt)} · {label(clip.audience)}
                        </span>
                      </div>
                    </button>
                    {user && !clip.mine && (
                      <button
                        type="button"
                        className={
                          "pgClipFollowBtn" +
                          (clip.following ? " is-following" : "")
                        }
                        disabled={!!busyOps[clip.id + ":follow"]}
                        onClick={() => void toggle(clip, "follow")}
                      >
                        {followActionText(clip.following, clip.followsYou)}
                      </button>
                    )}
                  </div>

                  <div className="pgClipChips">
                    <span className={`pgTypePill is-${meta.tone}`}>
                      <Icon name={meta.icon} size={12} />
                      {meta.label}
                    </span>
                    <span className="pgSportChipOnDark">
                      <Icon name={sportIcon(clip.sportCode)} size={12} />
                      {label(clip.sportCode)}
                    </span>
                  </div>

                  <p className={"pgClipText" + (expanded ? " is-expanded" : "")}>
                    {copy.text}
                  </p>
                  {copy.text.length > 110 && (
                    <button
                      type="button"
                      className="pgClipMore"
                      onClick={() =>
                        setExpandedIds((m) => ({ ...m, [clip.id]: !m[clip.id] }))
                      }
                    >
                      {expanded ? "less" : "more"}
                    </button>
                  )}

                  {copy.tags.length > 0 && (
                    <div className="pgTagRow">
                      {copy.tags.map((tag) => (
                        <button
                          key={tag}
                          type="button"
                          className="pgHashChip is-dark"
                          onClick={() => onTagClick(tag)}
                        >
                          #{tag}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              </article>
            );
          })}
        </div>

        {/* Desktop step buttons */}
        <div className="pgClipNav">
          <button
            type="button"
            className="pgClipNavBtn"
            aria-label="Previous clip"
            disabled={activeIndex <= 0}
            onClick={() => jump(-1)}
          >
            <Icon name="chevronUp" size={20} />
          </button>
          <button
            type="button"
            className="pgClipNavBtn"
            aria-label="Next clip"
            disabled={activeIndex >= clips.length - 1}
            onClick={() => jump(1)}
          >
            <Icon name="down" size={20} />
          </button>
        </div>
      </div>

      <p className="pgClipHint">
        Scroll, swipe, or press <strong>↑ / ↓</strong> · Double-tap a clip to like ·{" "}
        <strong>Space</strong> pauses gentle motion. Local sport artwork stands in where no video or photo was uploaded.
      </p>

      {toast && (
        <div className="pgClipToast" role="status">
          {toast}
        </div>
      )}

      {drawerClip && (
        <ClipCommentsDrawer
          clip={drawerClip}
          onClose={() => setDrawerPostId(null)}
          onCountChange={(count) => patchClip(drawerClip.id, { comments: count })}
        />
      )}
    </div>
  );
}

function ClipCommentsDrawer({
  clip,
  onClose,
  onCountChange,
}: {
  clip: ClipPost;
  onClose: () => void;
  onCountChange: (count: number) => void;
}) {
  const { user } = useAuth();
  const base = `/posts/${clip.id}/comments`;
  const comments = useData<ClipReply[]>(user ? base : null, true);
  const [parent, setParent] = useState<ClipReply>();
  const [sending, setSending] = useState(false);
  const [err, setErr] = useState("");

  return (
    <div
      className="pgDrawerBackdrop"
      role="dialog"
      aria-modal="true"
      aria-label="Clip comments"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="pgDrawerPanel">
        <div className="between pgDrawerHead">
          <strong>
            Comments <span className="muted">({clip.comments})</span>
          </strong>
          <button
            type="button"
            className="icon"
            aria-label="Close comments"
            onClick={onClose}
          >
            <Icon name="close" size={18} />
          </button>
        </div>

        <div className="pgDrawerList">
          {!user ? (
            <p className="muted" style={{ margin: 0, fontSize: "0.88rem" }}>
              Sign in to view and join this discussion.
            </p>
          ) : (
          <Result load={comments} empty="Start the conversation on this clip.">
            {(rows) =>
              rows.map((c) => (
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
                      <small className="muted">{relativeTime(c.createdAt)}</small>
                    </div>
                    <p>{c.body}</p>
                    {user && (
                      <button
                        type="button"
                        className="pgReplyLink"
                        onClick={() => setParent(c)}
                      >
                        Reply
                      </button>
                    )}
                  </div>
                </div>
              ))
            }
          </Result>
          )}
        </div>

        {user ? (
          <form
            className="pgDrawerFoot"
            onSubmit={async (e) => {
              e.preventDefault();
              const form = e.currentTarget;
              const body = (fields(form).body || "").trim();
              if (!body || sending) return;
              setErr("");
              setSending(true);
              try {
                await send(base, { body, parentId: parent?.id });
                form.reset();
                setParent(undefined);
                onCountChange(clip.comments + 1);
                comments.reload();
              } catch (ex) {
                setErr(message(ex));
              } finally {
                setSending(false);
              }
            }}
          >
            {parent && (
              <button
                type="button"
                className="pgReplyTarget"
                onClick={() => setParent(undefined)}
              >
                Replying to {parent.authorName} ×
              </button>
            )}
            {err && <small className="error">{err}</small>}
            <div className="pgReplyBar">
              <input
                name="body"
                aria-label="Comment"
                placeholder="Add a comment…"
                required
                maxLength={2000}
              />
              <button className="btn pgReplyBtn" disabled={sending}>
                {sending ? "…" : "Post"}
              </button>
            </div>
          </form>
        ) : (
          <p className="muted" style={{ padding: 14 }}>
            Sign in to join this discussion.
          </p>
        )}
      </div>
    </div>
  );
}
