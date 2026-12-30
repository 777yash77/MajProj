"use client";
import { PhotoInput, preparePhoto, SportPhoto } from "@/components/SportPhoto";
import { memo, useCallback, useEffect, useRef, useState } from "react";
import { useAuth } from "@/lib/auth";
import { Heading, Feedback, Icon, Result } from "@/components/ui";
import { SkeletonCard } from "@/components/motion";
import { apiFetch, formatIst } from "@/lib/api";
import {
  fields,
  Post,
  Team,
  send,
  useAction,
  useData,
  label,
  message,
} from "@/lib/data";
import { codes } from "@/lib/sports";
import Link from "next/link";
type StoryData = Post & {
  cursor: string;
  authorKind: string;
  isBetaBot?: boolean;
  liked: boolean;
  saved: boolean;
  following: boolean;
  mine: boolean;
};
type Reply = {
  id: string;
  authorName: string;
  isBetaBot?: boolean;
  parentId: string;
  body: string;
  createdAt: string;
};
export default function Community() {
  const { user } = useAuth(),
    [tab, set] = useState("DISTRICT"),
    [sport, filter] = useState(""),
    [text, search] = useState(""),
    [q, query] = useState(""),
    [author, view] = useState(""),
    [includeBots, setIncludeBots] = useState(true);
  const [version, bump] = useState(0),
    a = useAction(),
    [photoVersion, resetPhoto] = useState(0);
  const teams = useData<Team[]>(user ? "/teams/mine" : null),
    clubs = useData<{ id: string; name: string }[]>(user ? "/clubs" : null);
  const audience = ["NATIONAL", "STATE"].includes(tab) ? tab : "DISTRICT";
  useEffect(() => {
    const timer = setTimeout(() => query(text), 300);
    return () => clearTimeout(timer);
  }, [text]);
  const [linked, link] = useState("");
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
  }, []);
  function selectTab(next: string) {
    set(next);
    view("");
    link("");
    const url = new URL(location.href);
    url.searchParams.set("tab", next);
    url.searchParams.delete("id");
    history.replaceState(null, "", url.toString());
  }
  const path =
    "/posts?audience=" +
    tab +
    "&sport=" +
    sport +
    "&q=" +
    encodeURIComponent(q) +
    "&includeBots=" +
    includeBots +
    (author ? "&author=" + author : "") +
    (linked ? "&postId=" + linked : "");
  return (
    <>
      <Heading title="Community" kicker="From the sidelines" />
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
      <div className="feedGrid">
        <aside className="flow">
          <div className="card compact">
            <input
              type="search"
              aria-label="Search posts"
              placeholder="Search posts or #tags"
              value={text}
              onChange={(e) => search(e.target.value)}
            />
            <select
              value={sport}
              onChange={(e) => filter(e.target.value)}
              aria-label="Filter sport"
            >
              <option value="">Every sport</option>
              {codes.map((c) => (
                <option key={c} value={c}>
                  {label(c)}
                </option>
              ))}
            </select>
            <label className="row" style={{ fontSize: "0.84rem" }}>
              <input
                type="checkbox"
                checked={includeBots}
                onChange={(e) => setIncludeBots(e.target.checked)}
              />
              Show Beta Bot Users
            </label>
            {tab === "FOR_YOU" && (
              <small>
                Based on your sports, follows, likes, location preferences and
                recent activity. Choose Latest for chronological order.
              </small>
            )}
            {linked && (
              <button className="inline" onClick={() => link("")}>
                Show full feed
              </button>
            )}
            {author && (
              <button className="inline" onClick={() => view("")}>
                Clear author filter
              </button>
            )}
          </div>
          {user ? (
            <form
              key={audience}
              className="card flow composePost"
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
                  if (typeof window !== "undefined") localStorage.removeItem("pg-post-draft");
                  bump((n) => n + 1);
                  return "Published to " + label(audience);
                });
              }}
            >
              <label>
                Share with your {label(audience).toLowerCase()} feed
                <textarea
                  required
                  name="body"
                  defaultValue={typeof window !== "undefined" ? localStorage.getItem("pg-post-draft") || "" : ""}
                  onChange={(e) => {
                    if (typeof window !== "undefined") localStorage.setItem("pg-post-draft", e.target.value);
                  }}
                  placeholder="Share a highlight, match call, or find a teammate…"
                  maxLength={2000}
                />
              </label>
              <div className="two postExtras">
                <label>
                  Post type
                  <select name="postType">
                    {[
                      "UPDATE",
                      "OPINION",
                      "INVITATION",
                      "TRAINING",
                      "RESULT",
                      "VENUE",
                      "HIGHLIGHT",
                      "ANNOUNCEMENT",
                      "RECRUITMENT",
                      "ACHIEVEMENT",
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
              </div>
              <label className="postExtras">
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
              <PhotoInput key={photoVersion} />
              <Feedback state={a} />
              <button className="btn" disabled={a.busy}>
                Publish to {label(audience)}
              </button>
            </form>
          ) : (
            <Link className="btn" href="/login">
              Sign in to publish
            </Link>
          )}
        </aside>
        <Timeline key={path + version} path={path} view={view} />
      </div>
    </>
  );
}
function Timeline({
  path,
  view,
}: {
  path: string;
  view: (id: string) => void;
}) {
  const [posts, replace] = useState<StoryData[]>([]),
    [cursor, next] = useState(""),
    [busy, wait] = useState(true),
    [done, end] = useState(false),
    [failure, error] = useState(""),
    [retry, reload] = useState(0);
  const sentinel = useRef<HTMLDivElement>(null);
  const patchStory = useCallback((post: StoryData, data:Partial<StoryData>) => {
    replace(old => old.map(o => {
      if (o.id === post.id) return { ...o, ...data };
      return data.following !== undefined && o.authorKind===post.authorKind && o.authorUserId===post.authorUserId
        ? { ...o, following:data.following } : o;
    }));
  },[]);
  const removeStory = useCallback((id:string) => replace(old=>old.filter(o=>o.id!==id)),[]);
  useEffect(() => {
    const c = new AbortController();
    wait(true);
    error("");
    apiFetch<StoryData[]>(path + (cursor ? "&before=" + cursor : ""), {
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
  return (
    <div className="flow">
      {posts.map((p) => (
        <Story
          key={p.id}
          p={p}
          view={view}
          patchStory={patchStory}
          removeStory={removeStory}
        />
      ))}
      {done && !posts.length && (
        <div className="empty">
          No posts here yet. Try another sport or feed.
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
}: {
  p: StoryData;
  patchStory: (post:StoryData, data: Partial<StoryData>) => void;
  removeStory: (id:string) => void;
  view: (id: string) => void;
}) {
  const { user } = useAuth(),
    a = useAction(),
    base = "/posts/" + p.id,
    [open, expand] = useState(false),
    [parent, reply] = useState<Reply>(),
    [pending, add] = useState("");
  const patch=(data:Partial<StoryData>)=>patchStory(p,data);
  const remove=()=>removeStory(p.id);
  const comments = useData<Reply[]>(open ? base + "/comments" : null, true);
  function toggle(action: "like" | "bookmark" | "follow") {
    const key =
        action === "like"
          ? "liked"
          : action === "follow"
            ? "following"
            : "saved",
      enabled = !p[key];
    a.run(async () => {
      patch({
        [key]: enabled,
        likes: p.likes + (action === "like" ? (enabled ? 1 : -1) : 0),
      });
      try {
        const r = await send<{ likes: number; enabled: boolean }>(
          base + "/" + action + "?enabled=" + enabled,
          undefined,
          "PUT",
        );
        patch({ [key]: r.enabled, likes: r.likes });
      } catch (e) {
        patch({ [key]: !enabled, likes: p.likes });
        throw e;
      }
    });
  }
  return (
    <article className="card story flow" id={p.id}>
      <header className="between">
        <div className="row">
          <span className="avatar">{p.authorName.slice(0, 2)}</span>
          <div>
            <div className="row" style={{ gap: 6 }}>
              <button onClick={() => view(p.authorUserId)}>
                <strong>{p.authorName}</strong>
              </button>
              {p.isBetaBot && <span className="rolePill">Beta Bot User</span>}
            </div>
            <small>
              {p.authorKind !== "PLAYER" && label(p.authorKind) + " · "}
              {label(p.sportCode)} · {formatIst(p.createdAt)}
            </small>
          </div>
        </div>
        {user && !p.mine && (
          <button
            className="inline"
            disabled={a.busy}
            onClick={() => toggle("follow")}
          >
            {p.following ? "Following" : "Follow"}
          </button>
        )}
      </header>
      <div className="compact">
        <small>
          {label(p.postType)} · {label(p.audience)}
        </small>
        <p>{p.body}</p>
      </div>
      {p.photoDescription && (
        <SportPhoto id={p.id} description={p.photoDescription} />
      )}
      <div className="between">
        <div className="row">
          <button
            className={"react likeBtn" + (p.liked ? " is-liked" : "")}
            aria-label={"Like " + p.likes}
            aria-pressed={p.liked}
            disabled={!user || a.busy}
            onClick={() => toggle("like")}
          >
            <Icon name="heart" filled={p.liked} />
            {p.likes}
          </button>
          <button
            className="react"
            disabled={!user}
            aria-expanded={open}
            onClick={() => expand(!open)}
          >
            <Icon name="comment" />
            {p.comments} {p.comments === 1 ? "reply" : "replies"}
          </button>
          <button
            className={"react saveBtn" + (p.saved ? " is-saved" : "")}
            aria-label="Bookmark"
            aria-pressed={p.saved}
            disabled={!user || a.busy}
            onClick={() => toggle("bookmark")}
          >
            <Icon name="bookmark" filled={p.saved} />
          </button>
          <button
            className="inline"
            onClick={() =>
              a.run(async () => {
                await navigator.clipboard.writeText(
                  location.origin + "/community?id=" + p.id,
                );
                return "Link copied.";
              })
            }
          >
            Share
          </button>
        </div>
        {user &&
          (p.mine ? (
            <div className="row">
              <button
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
                Delete post
              </button>
            </div>
          ) : (
            <button
              className="inline"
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
        <section className="compact">
          <form
            className="compact"
            onSubmit={(e) => {
              e.preventDefault();
              const form = e.currentTarget,
                body = fields(form).body;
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
                className="inline"
                onClick={() => reply(undefined)}
              >
                Replying to {parent.authorName} ×
              </button>
            )}
            <div className="sendRow">
              <input
                name="body"
                aria-label="Comment"
                placeholder="Join the discussion"
                required
                maxLength={2000}
              />
              <button className="btn" disabled={a.busy}>
                Reply
              </button>
            </div>
          </form>
          {pending && <p>{pending} · Sending…</p>}
          <Result load={comments} empty="Start this conversation.">
            {(rows) =>
              rows.map((c) => (
                <div key={c.id} className="inset">
                  {c.parentId && (
                    <small>
                      ↳{" "}
                      {rows.find((r) => r.id === c.parentId)?.body ||
                        "Earlier comment"}
                    </small>
                  )}
                  <strong>{c.authorName}</strong>{" "}
                  {c.isBetaBot && <span className="rolePill">Beta Bot User</span>}{" "}
                  {c.body}{" "}
                  <button className="inline" onClick={() => reply(c)}>
                    Reply
                  </button>
                </div>
              ))
            }
          </Result>
        </section>
      )}
    </article>
  );
});
