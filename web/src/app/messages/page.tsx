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
import Link from "next/link";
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
  resolveMedia,
} from "@/lib/data";
import { Heading, Feedback, Options, Icon, Crest } from "@/components/ui";
import { preparePhoto } from "@/components/SportPhoto";

type Thread = {
  id: string;
  title: string;
  description?: string;
  wallpaper?: string;
  avatarUrl?: string;
  kind: string;
  preview: string;
  unread: number;
  memberCount?: number;
  teamId: string;
  publicTeamId: string;
  muted: boolean;
};

type Participant = {
  userId: string;
  displayName: string;
  publicPlayerId: string;
  avatarUrl?: string;
  role: string;
};

type Details = {
  id: string;
  kind: string;
  title: string;
  description: string;
  wallpaper: string;
  avatarUrl: string;
  canEdit: boolean;
  canManageMembers: boolean;
  participants: Participant[];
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
  GROUP: "Group",
  TEAM_OFFICIAL_DM: "Official",
  VENUE: "Venue",
};
const directChannels = {
  PLAYER_DM: "Direct message (Player)",
  TEAM_OFFICIAL_DM: "Official team message",
  VENUE: "Venue booking chat",
};

const WALLPAPERS: { key: string; name: string; color: string }[] = [
  { key: "TURF_DOODLE", name: "Turf", color: "#d7ecda" },
  { key: "NIGHT_PITCH", name: "Night Pitch", color: "#102a22" },
  { key: "WARM_SAND", name: "Sand", color: "#efeae2" },
  { key: "OCEAN_MIST", name: "Ocean", color: "#d6eaf5" },
  { key: "LIME_PULSE", name: "Lime", color: "#ebf6c9" },
  { key: "SLATE_GRID", name: "Slate", color: "#dfe5ed" },
  { key: "MINIMAL_DOTS", name: "Dots", color: "#f3f5f8" },
  { key: "DEFAULT", name: "Clean", color: "#f7f4ef" },
];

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
  const chats = useData<Thread[]>("/conversations", true);
  const [q, search] = useState("");
  const [kind, filter] = useState("");
  const router = useRouter();
  const id = useSearchParams().get("id");
  const [tick, update] = useState(0);
  const reload = chats.reload;
  const refresh = useCallback(() => {
    reload();
    update((n) => n + 1);
  }, [reload]);
  const status = useLive(refresh);
  const active = chats.data?.find((t) => t.id === id);
  const open = (nextId: string) =>
    router.push("/messages?id=" + nextId, { scroll: false });
  const dmModal = useRef<HTMLDialogElement>(null);
  const grpModal = useRef<HTMLDialogElement>(null);

  return (
    <>
      <Heading title="Messages" kicker={status}>
        <div className="row">
          <button
            className="btn secondary"
            onClick={() => dmModal.current?.showModal()}
          >
            + New conversation
          </button>
          <button
            className="btn lime"
            onClick={() => grpModal.current?.showModal()}
          >
            <Icon name="users" size={17} /> + New group
          </button>
        </div>
      </Heading>
      <dialog ref={dmModal} aria-label="New conversation">
        <NewChat
          close={() => dmModal.current?.close()}
          start={(nextId) => {
            dmModal.current?.close();
            refresh();
            open(nextId);
          }}
        />
      </dialog>
      <dialog ref={grpModal} aria-label="New group chat">
        <NewGroup
          close={() => grpModal.current?.close()}
          start={(nextId) => {
            grpModal.current?.close();
            refresh();
            open(nextId);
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
                <div className="row" style={{ flexWrap: "nowrap", gap: 10 }}>
                  <Crest name={t.title} src={t.avatarUrl} size={40} />
                  <div style={{ display: "grid", gap: 2, minWidth: 0, flex: 1 }}>
                    <small>
                      {category(t.kind)}
                      {t.muted ? " · Muted" : ""}
                      {t.memberCount && (t.kind === "TEAM_GROUP" || t.kind === "GROUP")
                        ? ` · ${t.memberCount}`
                        : ""}
                    </small>
                    <strong>{t.title}</strong>
                    <span>{t.preview || "Start a conversation"}</span>
                  </div>
                </div>
                {t.unread > 0 && <b>{t.unread}</b>}
              </button>
            ))}
          {!chats.data?.length && (
            <p className="muted">
              Squad chats appear automatically when you create or join a team.
              Use “+ New group” for custom groups or “+ New conversation” for direct chats.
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
            <Icon name="chat" size={38} />
            <h2>Choose a conversation</h2>
            <p className="muted">
              Pick a squad, group, direct chat, or official team message on the left.
            </p>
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
  const [kind, set] = useState("PLAYER_DM");
  const a = useAction();
  const mine = useData<Team[]>("/teams/mine");
  const teams = useData<Page<Team>>(
    kind === "TEAM_OFFICIAL_DM" ? "/teams?size=50" : null,
  );
  const players = useData<
    Page<{ userId: string; displayName: string; publicPlayerId: string }>
  >(kind === "PLAYER_DM" ? "/players?size=50" : null);
  const bookings = useData<Booking[]>(kind === "VENUE" ? "/bookings/mine" : null);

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
          {Object.entries(directChannels).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
      </label>
      {kind === "TEAM_OFFICIAL_DM" && (
        <>
          <label>
            Your team
            <select name="teamAId" required>
              <Options items={mine.data?.filter((t) => t.canManage)} />
            </select>
          </label>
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
        </>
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
      <small>
        Looking for a group? Team squad chats are created automatically with every team,
        or click <strong>+ New group</strong> to create a custom group chat.
      </small>
      <Feedback state={a} />
      <button disabled={a.busy} className="btn lime">
        Open conversation
      </button>
    </form>
  );
}

function NewGroup({
  close,
  start,
}: {
  close: () => void;
  start: (id: string) => void;
}) {
  const { user } = useAuth();
  const a = useAction();
  const [wallpaper, setWallpaper] = useState("TURF_DOODLE");
  const [selected, setSelected] = useState<string[]>([]);
  const photoRef = useRef<HTMLInputElement>(null);
  const players = useData<
    Page<{ userId: string; displayName: string; publicPlayerId: string }>
  >("/players?size=50");

  function toggle(uid: string) {
    setSelected((old) =>
      old.includes(uid) ? old.filter((x) => x !== uid) : [...old, uid],
    );
  }

  return (
    <form
      className="pad flow"
      onSubmit={(e) => {
        e.preventDefault();
        const v = fields(e.currentTarget);
        a.run(async () => {
          const photo = await preparePhoto(photoRef.current?.files?.[0]);
          const chat = await send<{ id: string }>("/conversations", {
            kind: "GROUP",
            title: v.title,
            description: v.description,
            wallpaper,
            memberIds: selected,
            photo: photo || undefined,
          });
          start(chat.id);
        });
      }}
    >
      <div className="between">
        <h2>Create group chat</h2>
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
        Group name
        <input
          name="title"
          required
          maxLength={140}
          placeholder="e.g. Sunday Turf Crew"
        />
      </label>
      <label>
        Description
        <textarea
          name="description"
          rows={2}
          maxLength={500}
          placeholder="What's this group about?"
        />
      </label>
      <div className="compact">
        <small>Chat wallpaper theme</small>
        <div className="wallpaperGrid">
          {WALLPAPERS.map((w) => (
            <button
              key={w.key}
              type="button"
              className="swatch"
              aria-pressed={wallpaper === w.key}
              onClick={() => setWallpaper(w.key)}
            >
              <span className="swatchDot" style={{ background: w.color }} />
              {w.name}
            </button>
          ))}
        </div>
      </div>
      <div className="compact">
        <small>Add members ({selected.length} selected)</small>
        <div className="memberPick">
          {players.data?.items
            .filter((pl) => pl.userId !== user?.userId)
            .map((pl) => (
              <label key={pl.userId}>
                <input
                  type="checkbox"
                  checked={selected.includes(pl.userId)}
                  onChange={() => toggle(pl.userId)}
                />
                <span>
                  {pl.displayName} · {pl.publicPlayerId}
                </span>
              </label>
            ))}
        </div>
      </div>
      <div className="row">
        <input
          ref={photoRef}
          id="new-group-photo"
          type="file"
          accept="image/jpeg,image/png,image/webp"
          className="srFile"
        />
        <label htmlFor="new-group-photo" className="attachBtn">
          <Icon name="image" size={16} /> Group icon (optional)
        </label>
      </div>
      <Feedback state={a} />
      <button disabled={a.busy} className="btn lime">
        Create group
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
  const { user } = useAuth();
  const router = useRouter();
  const a = useAction();
  const path = "/conversations/" + t.id;
  const official = t.kind === "TEAM_OFFICIAL_DM";
  const isGroup = t.kind === "GROUP" || t.kind === "TEAM_GROUP";
  const [messages, set] = useState<Message[]>([]);
  const [body, write] = useState("");
  const [fileName, setFileName] = useState("");
  const [done, end] = useState(false);
  const [failed, fail] = useState("");
  const [error, problem] = useState("");
  const info = useData<Details>(path + "/details");
  const infoModal = useRef<HTMLDialogElement>(null);
  const list = useRef<HTMLDivElement>(null);
  const file = useRef<HTMLInputElement>(null);
  const sticky = useRef(true);
  const height = useRef(0);

  const prefs = (data: object) => send(path + "/preferences", data);
  const currentWallpaper = info.data?.wallpaper || t.wallpaper || "TURF_DOODLE";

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

  useEffect(() => {
    info.reload();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tick]);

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

  const infoContent = (
    <GroupInfoPanel
      thread={t}
      details={info.data}
      path={path}
      official={official}
      isGroup={isGroup}
      wallpaper={currentWallpaper}
      tools={tools}
      onChanged={() => {
        info.reload();
        refresh();
      }}
      onLeft={() => {
        infoModal.current?.close();
        refresh();
        router.replace("/messages");
      }}
    />
  );

  return (
    <>
      <section className="conversation">
        <header className="between">
          <div className="row" style={{ flexWrap: "nowrap", gap: 10 }}>
            <button
              className="backChat inline"
              onClick={() => router.replace("/messages")}
            >
              ← Inbox
            </button>
            <Crest
              name={info.data?.title || t.title}
              src={info.data?.avatarUrl || t.avatarUrl}
              size={38}
            />
            <div>
              <small>{category(t.kind)}</small>
              <strong>{info.data?.title || t.title}</strong>
            </div>
          </div>
          <div className="row smallTools">
            <button
              type="button"
              className="inline"
              onClick={() => infoModal.current?.showModal()}
              aria-label="Chat info and wallpaper"
            >
              <Icon name="settings" size={18} /> Info
            </button>
          </div>
        </header>
        <div
          className="history"
          data-wallpaper={currentWallpaper}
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
                  {official && resolveMedia(m.logo) && (
                    <img
                      className="teamMark"
                      alt=""
                      width={24}
                      height={24}
                      src={resolveMedia(m.logo)}
                      loading="lazy"
                    />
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
              setFileName("");
              if (file.current) file.current.value = "";
              sticky.current = true;
              refresh();
            });
          }}
        >
          <Feedback state={a} />
          <div className="between">
            <small>
              {official ? "Sending as " + t.publicTeamId : "Personal identity"}
            </small>
            {fileName && (
              <span className="attachChip">
                {fileName}
                <button
                  type="button"
                  aria-label="Remove attached image"
                  onClick={() => {
                    if (file.current) file.current.value = "";
                    setFileName("");
                  }}
                >
                  ×
                </button>
              </span>
            )}
          </div>
          <div className="sendRow">
            <input
              id={"chat-file-" + t.id}
              aria-label="Attach image"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              className="srFile"
              ref={file}
              onChange={(e) => {
                fail("");
                setFileName(e.target.files?.[0]?.name || "");
              }}
            />
            <label
              htmlFor={"chat-file-" + t.id}
              className="attachBtn"
              title="Attach image"
            >
              <Icon name="image" size={18} />
            </label>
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
        </form>
      </section>
      <aside className="chatInfo flow">{infoContent}</aside>
      <dialog ref={infoModal} aria-label="Chat info">
        <div className="pad flow">
          <div className="between">
            <h2>Chat settings</h2>
            <button
              type="button"
              className="icon"
              onClick={() => infoModal.current?.close()}
              aria-label="Close"
            >
              <Icon name="close" />
            </button>
          </div>
          {infoContent}
        </div>
      </dialog>
    </>
  );
}

function GroupInfoPanel({
  thread: t,
  details: d,
  path,
  official,
  isGroup,
  wallpaper,
  tools,
  onChanged,
  onLeft,
}: {
  thread: Thread;
  details?: Details;
  path: string;
  official: boolean;
  isGroup: boolean;
  wallpaper: string;
  tools: React.ReactNode;
  onChanged: () => void;
  onLeft: () => void;
}) {
  const { user } = useAuth();
  const a = useAction();
  const [editing, setEditing] = useState(false);
  const iconRef = useRef<HTMLInputElement>(null);
  const allPlayers = useData<
    Page<{ userId: string; displayName: string; publicPlayerId: string }>
  >(d?.canManageMembers ? "/players?size=50" : null);

  return (
    <div className="flow">
      <div className="row" style={{ flexWrap: "nowrap", gap: 12 }}>
        <Crest name={d?.title || t.title} src={d?.avatarUrl || t.avatarUrl} size={48} />
        <div>
          <small>{category(t.kind)}</small>
          <h3>{d?.title || t.title}</h3>
        </div>
      </div>
      {(d?.description || t.description) && <p>{d?.description || t.description}</p>}
      {official && (
        <small>Only your team name and official ID appear on your messages.</small>
      )}
      <Feedback state={a} />
      <div className="compact">
        <small>Chat wallpaper theme</small>
        <div className="wallpaperGrid">
          {WALLPAPERS.map((w) => (
            <button
              key={w.key}
              type="button"
              className="swatch"
              aria-pressed={wallpaper === w.key}
              disabled={a.busy}
              onClick={() =>
                a.run(async () => {
                  await send(path + "/settings", { wallpaper: w.key }, "PUT");
                  onChanged();
                })
              }
            >
              <span className="swatchDot" style={{ background: w.color }} />
              {w.name}
            </button>
          ))}
        </div>
      </div>
      {isGroup && d?.canEdit && (
        <div className="compact">
          <button
            type="button"
            className="btn secondary"
            onClick={() => setEditing((x) => !x)}
          >
            <Icon name="edit" size={16} /> {editing ? "Cancel edit" : "Edit group options"}
          </button>
          {editing && (
            <form
              className="flow inset"
              onSubmit={(e) => {
                e.preventDefault();
                const v = fields(e.currentTarget);
                a.run(async () => {
                  const photo = await preparePhoto(iconRef.current?.files?.[0]);
                  await send(
                    path + "/settings",
                    {
                      title: v.title,
                      description: v.description,
                      photo: photo || undefined,
                    },
                    "PUT",
                  );
                  if (iconRef.current) iconRef.current.value = "";
                  setEditing(false);
                  onChanged();
                  return "Group updated.";
                });
              }}
            >
              <label>
                Group name
                <input name="title" required maxLength={140} defaultValue={d.title} />
              </label>
              <label>
                Description
                <textarea
                  name="description"
                  rows={2}
                  maxLength={500}
                  defaultValue={d.description}
                />
              </label>
              <input
                ref={iconRef}
                id={"grp-icon-" + t.id}
                type="file"
                accept="image/jpeg,image/png,image/webp"
                className="srFile"
              />
              <label htmlFor={"grp-icon-" + t.id} className="attachBtn">
                <Icon name="image" size={16} /> Change group icon
              </label>
              <button className="btn lime" disabled={a.busy}>
                Save group
              </button>
            </form>
          )}
        </div>
      )}
      {isGroup && d?.participants && (
        <div className="compact">
          <small>Participants ({d.participants.length})</small>
          {d.participants.map((p) => (
            <div className="between" key={p.userId} style={{ paddingBlock: 4 }}>
              <Link className="row" href={"/profile?id=" + p.userId} style={{ gap: 8 }}>
                <Crest name={p.displayName} src={p.avatarUrl} size={28} />
                <span style={{ fontSize: "0.86rem", fontWeight: 700 }}>
                  {p.displayName}
                </span>
              </Link>
              <div className="row" style={{ gap: 4 }}>
                {p.role !== "MEMBER" && <span className="rolePill">{label(p.role)}</span>}
                {d.canManageMembers && p.userId !== user?.userId && (
                  <button
                    type="button"
                    className="inline"
                    style={{ minHeight: 28, fontSize: "0.75rem" }}
                    onClick={() =>
                      a.run(async () => {
                        await apiFetch(path + "/members/" + p.userId, {
                          method: "DELETE",
                        });
                        onChanged();
                      })
                    }
                  >
                    Remove
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
      {d?.canManageMembers && (
        <form
          className="compact"
          onSubmit={(e) => {
            e.preventDefault();
            const v = fields(e.currentTarget);
            if (!v.userId) return;
            a.run(async () => {
              await send(path + "/members", { userId: v.userId });
              onChanged();
              return "Member added.";
            });
          }}
        >
          <select name="userId" aria-label="Add player to group" defaultValue="">
            <option value="">Add a player…</option>
            {allPlayers.data?.items
              .filter(
                (pl) => !d.participants.some((x) => x.userId === pl.userId),
              )
              .map((pl) => (
                <option key={pl.userId} value={pl.userId}>
                  {pl.displayName} · {pl.publicPlayerId}
                </option>
              ))}
          </select>
          <button className="btn secondary" disabled={a.busy}>
            Add member
          </button>
        </form>
      )}
      <div className="row">{tools}</div>
      {t.kind === "GROUP" && (
        <button
          type="button"
          className="inline"
          disabled={a.busy}
          onClick={() =>
            a.run(async () => {
              if (confirm("Leave this group chat?")) {
                await apiFetch(path + "/members/" + user?.userId, {
                  method: "DELETE",
                });
                onLeft();
              }
            })
          }
        >
          Leave group
        </button>
      )}
    </div>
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
