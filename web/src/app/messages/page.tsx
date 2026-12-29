"use client";
import {
  Suspense,
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { useSearchParams, useRouter } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { useLive } from "@/lib/live";
import { apiFetch, apiResponse, formatIst } from "@/lib/api";
import {
  Booking,
  Team,
  Page,
  label,
  send,
  useAction,
  useData,
  fields,
} from "@/lib/data";
import { Heading, Feedback, Options, Icon } from "@/components/ui";
import { preparePhoto } from "@/components/SportPhoto";

type Thread = {
  id: string;
  title: string;
  kind: string;
  preview: string;
  unread: number;
  teamId: string;
  publicTeamId: string;
  muted: boolean;
};
type Message = {
  id: string;
  body: string;
  createdAt: string;
  seen?: boolean;
  teamName?: string;
  logo?: string;
  publicTeamId?: string;
  actingUserName?: string;
  actingUserId?: string;
  photo: boolean;
};
const channels = {
  PLAYER_DM: "Personal",
  TEAM_GROUP: "Squad",
  TEAM_OFFICIAL_DM: "Official",
  VENUE: "Venue",
};
const category = (s: string) =>
  channels[s as keyof typeof channels] || label(s);
export default function Messages() {
  return (
    <Suspense>
      <Inbox />
    </Suspense>
  );
}
function Inbox() {
  const chats = useData<Thread[]>("/conversations", true),
    [q, search] = useState(""),
    [kind, filter] = useState(""),
    router = useRouter(),
    id = useSearchParams().get("id");
  const [tick, update] = useState(0),
    reload = chats.reload;
  const refresh = useCallback(() => {
    reload();
    update((n) => n + 1);
  }, [reload]);
  const status = useLive(refresh);
  // An incoming message may reorder the inbox while the user is composing.
  // Only open and mark a thread read after an explicit selection.
  const active = chats.data?.find((t) => t.id === id);
  const open = (id: string) =>
    router.push("/messages?id=" + id, { scroll: false });
  const modal = useRef<HTMLDialogElement>(null);
  return (
    <>
      <Heading title="Messages" kicker={status}>
        <button className="btn lime" onClick={() => modal.current?.showModal()}>
          + New conversation
        </button>
      </Heading>
      <dialog ref={modal} aria-label="New conversation">
        <NewChat
          close={() => modal.current?.close()}
          start={(id) => {
            modal.current?.close();
            refresh();
            open(id);
          }}
        />
      </dialog>
      <div className={"chatLayout " + (id ? "showThread" : "")}>
        <aside className="inbox">
          <input
            type="search"
            placeholder="Search conversations"
            aria-label="Search conversations"
            value={q}
            onChange={(e) => search(e.target.value)}
          />
          <select
            aria-label="Filter conversations"
            value={kind}
            onChange={(e) => filter(e.target.value)}
          >
            <option value="">All messages</option>
            {Object.entries(channels).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </select>
          <Feedback state={chats} />
          {chats.data
            ?.filter(
              (t) =>
                (!kind || kind === t.kind) &&
                (t.title + " " + t.preview)
                  .toLowerCase()
                  .includes(q.toLowerCase()),
            )
            .map((t) => (
              <button
                className="threadRow"
                key={t.id}
                aria-pressed={t.id === active?.id}
                onClick={() => open(t.id)}
              >
                <small>
                  {category(t.kind)} {t.muted ? " · Muted" : ""}
                </small>
                <strong>{t.title}</strong>
                <span>{t.preview || "Start a conversation"}</span>
                {t.unread > 0 && <b>{t.unread}</b>}
              </button>
            ))}
          {!chats.data?.length && (
            <p>
              Use New conversation to contact a player, squad, team or venue.
            </p>
          )}
        </aside>
        {active ? (
          <ThreadView
            key={active.id}
            thread={active}
            refresh={refresh}
            tick={tick}
          />
        ) : (
          <section className="empty">
            <Icon name="chat" size={36} />
            <h2>Choose a conversation</h2>
            <button
              className="inline"
              onClick={() => router.replace("/messages")}
            >
              Inbox
            </button>
          </section>
        )}
      </div>
    </>
  );
}
function NewChat({
  close,
  start,
}: {
  close: () => void;
  start: (id: string) => void;
}) {
  const [kind, set] = useState("PLAYER_DM"),
    a = useAction(),
    mine = useData<Team[]>("/teams/mine"),
    teams = useData<Page<Team>>(
      kind === "TEAM_OFFICIAL_DM" ? "/teams?size=50" : null,
    ),
    players = useData<
      Page<{ userId: string; displayName: string; publicPlayerId: string }>
    >(kind === "PLAYER_DM" ? "/players?size=50" : null),
    bookings = useData<Booking[]>(kind === "VENUE" ? "/bookings/mine" : null);
  return (
    <form
      className="pad flow"
      onSubmit={(e) => {
        e.preventDefault();
        const v = fields(e.currentTarget);
        a.run(async () => {
          const chat = await send<{ id: string }>(
            kind === "VENUE"
              ? "/conversations/venue/" + v.booking
              : "/conversations",
            { ...v, kind },
          );
          start(chat.id);
        });
      }}
    >
      <div className="between">
        <h2>New conversation</h2>
        <button
          type="button"
          className="icon"
          onClick={close}
          aria-label="Close"
        >
          <Icon name="close" />
        </button>
      </div>
      <label>
        Channel
        <select value={kind} onChange={(e) => set(e.target.value)}>
          {Object.entries(channels).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
      </label>
      {kind.startsWith("TEAM") && (
        <label>
          Your team
          <select name="teamAId" required>
            <Options
              items={mine.data?.filter(
                (t) => kind === "TEAM_GROUP" || t.canManage,
              )}
            />
          </select>
        </label>
      )}
      {kind === "TEAM_OFFICIAL_DM" && (
        <label>
          Contact team
          <select name="teamBId" required>
            {teams.data?.items.map((t) => (
              <option key={t.id} value={t.id}>
                {t.name} · {t.publicTeamId}
              </option>
            ))}
          </select>
        </label>
      )}
      {kind === "PLAYER_DM" && (
        <label>
          Player
          <select name="targetUserId" required>
            {players.data?.items.map((t) => (
              <option key={t.userId} value={t.userId}>
                {t.displayName} · {t.publicPlayerId}
              </option>
            ))}
          </select>
        </label>
      )}
      {kind === "VENUE" && (
        <label>
          Booking
          <select name="booking" required>
            {bookings.data?.map((b) => (
              <option key={b.id} value={b.id}>
                {b.bookingRef} · {formatIst(b.startAt)}
              </option>
            ))}
          </select>
        </label>
      )}
      <Feedback state={a} />
      <button disabled={a.busy} className="btn">
        Open conversation
      </button>
    </form>
  );
}
function ThreadView({
  thread: t,
  tick,
  refresh,
}: {
  thread: Thread;
  tick: number;
  refresh: () => void;
}) {
  const { user } = useAuth(),
    router = useRouter(),
    a = useAction(),
    path = "/conversations/" + t.id,
    official = t.kind === "TEAM_OFFICIAL_DM";
  const [messages, set] = useState<Message[]>([]),
    [body, write] = useState(""),
    [done, end] = useState(false),
    [failed, fail] = useState(""),
    [error, problem] = useState("");
  const list = useRef<HTMLDivElement>(null),
    file = useRef<HTMLInputElement>(null),
    sticky = useRef(true),
    height = useRef(0);
  const prefs = (data: object) => send(path + "/preferences", data);
  useEffect(() => {
    const controller = new AbortController();
    apiFetch<Message[]>(path + "/messages", { signal: controller.signal })
      .then((batch) => {
        if (controller.signal.aborted) return;
        problem("");
        set((old) =>
          Array.from(
            new Map([...old, ...batch].map((m) => [m.id, m])).values(),
          ),
        );
        if (batch.length < 40) end(true);
        if (
          batch.length &&
          sticky.current &&
          list.current?.offsetWidth &&
          !document.hidden
        )
          void send(path + "/preferences", {
            readThrough: batch.at(-1)?.id,
          }).catch(() => {});
      })
      .catch((e) => {
        if (!controller.signal.aborted) {
          problem(e.message);
          if (e.status === 403) set([]);
        }
      });
    return () => controller.abort();
  }, [tick, path]);
  useLayoutEffect(() => {
    const el = list.current;
    if (!el) return;
    if (height.current) {
      el.scrollTop += el.scrollHeight - height.current;
      height.current = 0;
    } else if (sticky.current) el.scrollTop = el.scrollHeight;
  }, [messages]);
  const peer = messages.find(
    (m) => m.actingUserId && m.actingUserId !== user?.userId,
  );
  const tools = (
    <>
      <button
        className="inline"
        onClick={() =>
          a.run(async () => {
            await prefs({ muted: !t.muted });
            refresh();
          })
        }
      >
        {t.muted ? "Unmute" : "Mute alerts"}
      </button>
      {peer && t.kind === "PLAYER_DM" && (
        <button
          className="inline"
          onClick={() =>
            a.run(async () => {
              if (confirm("Block this player?")) {
                await send("/me/blocks", { blockedUserId: peer.actingUserId });
                refresh();
                router.replace("/messages");
              }
            })
          }
        >
          Block player
        </button>
      )}
    </>
  );
  return (
    <>
      <section className="conversation">
        <header className="between">
          <button
            className="backChat inline"
            onClick={() => router.replace("/messages")}
          >
            ← Inbox
          </button>
          <div>
            <small>{category(t.kind)}</small>
            <strong>{t.title}</strong>
          </div>
          <div className="row smallTools">{tools}</div>
        </header>
        <div
          className="history"
          ref={list}
          onScroll={(e) => {
            const el = e.currentTarget;
            sticky.current =
              el.scrollHeight - el.clientHeight - el.scrollTop < 70;
            if (sticky.current && t.unread && messages.length)
              void prefs({ readThrough: messages.at(-1)?.id }).catch(() => {});
          }}
        >
          {!done && messages.length > 0 && (
            <button
              className="inline"
              onClick={() =>
                a.run(async () => {
                  const older = await apiFetch<Message[]>(
                    path + "/messages?before=" + messages[0].id,
                  );
                  height.current = list.current?.scrollHeight || 0;
                  set((old) =>
                    Array.from(
                      new Map([...older, ...old].map((m) => [m.id, m])).values(),
                    ),
                  );
                  end(older.length < 40);
                })
              }
            >
              Load earlier messages
            </button>
          )}
          {messages.map((m) => {
            const own = official
              ? m.publicTeamId === t.publicTeamId
              : m.actingUserId === user?.userId;
            return (
              <article className={"bubble " + (own ? "own" : "")} key={m.id}>
                <strong>
                  {official && m.logo && /^\/(?!\/)[a-zA-Z0-9_./-]+$/.test(m.logo) && (
                    <img className="teamMark" alt="" width={24} height={24} src={m.logo} loading="lazy" />
                  )}
                  {official
                    ? m.teamName + " · " + (m.publicTeamId || "")
                    : m.actingUserName}
                </strong>
                {m.photo && (
                  <Attachment path={path + "/messages/" + m.id + "/photo"} />
                )}
                <p>{m.body}</p>
                <small>
                  {formatIst(m.createdAt)}{" "}
                  {own ? (
                    m.seen ? (
                      " · Read"
                    ) : (
                      " · Sent"
                    )
                  ) : (
                    <button
                      onClick={() =>
                        a.run(async () => {
                          const reason = prompt(
                            "What should a moderator review?",
                          );
                          if (reason) {
                            await send("/reports", {
                              targetType: "MESSAGE",
                              targetId: m.id,
                              reasonCode: "CHAT",
                              details: reason,
                            });
                            return "Reported.";
                          }
                        })
                      }
                    >
                      Report
                    </button>
                  )}
                </small>
              </article>
            );
          })}
          {error && <p role="alert">{error}</p>}
        </div>
        <form
          className="composer compact"
          onSubmit={(e) => {
            e.preventDefault();
            a.run(async () => {
              const clientId = failed || crypto.randomUUID();
              fail(clientId);
              await send(path + "/messages", {
                body,
                clientId,
                photo: await preparePhoto(file.current?.files?.[0]),
                representingTeamId: official ? t.teamId : undefined,
              });
              fail("");
              write("");
              if (file.current) file.current.value = "";
              sticky.current = true;
              refresh();
            });
          }}
        >
          <Feedback state={a} />
          <small>
            {official ? "Sending as " + t.publicTeamId : "Personal identity"}
          </small>
          <div className="sendRow">
            <input
              required
              aria-label="Message"
              placeholder="Write a message…"
              maxLength={3000}
              value={body}
              disabled={a.busy}
              onChange={(e) => {
                write(e.target.value);
                fail("");
              }}
            />
            <button className="btn lime" disabled={a.busy}>
              {a.busy ? "Sending…" : failed ? "Retry" : "Send"}
            </button>
          </div>
          <input
            aria-label="Attach image"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            ref={file}
            onChange={() => fail("")}
          />
        </form>
      </section>
      <aside className="chatInfo flow">
        <Icon name={official ? "verify" : "chat"} size={32} />
        <h3>{category(t.kind)}</h3>
        <strong>{t.title}</strong>
        <p>
          {official
            ? "Only your team name and official ID appear on your messages."
            : "Messages are visible to authorised participants."}
        </p>
        {tools}
      </aside>
    </>
  );
}
function Attachment({ path }: { path: string }) {
  const [src, show] = useState("");
  useEffect(() => {
    let url = "";
    const c = new AbortController();
    apiResponse(path, { signal: c.signal })
      .then((r) => r.blob())
      .then((b) => {
        if (!c.signal.aborted) {
          url = URL.createObjectURL(b);
          show(url);
        }
      })
      .catch(() => {});
    return () => {
      c.abort();
      if (url) URL.revokeObjectURL(url);
    };
  }, [path]);
  return src ? <img loading="lazy" src={src} alt="Shared attachment" /> : null;
}
