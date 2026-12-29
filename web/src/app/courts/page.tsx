"use client";
import Link from "next/link";
import { Suspense, useState } from "react";
import { useSearchParams } from "next/navigation";
import { Feedback, Heading, Options, Result, Status } from "@/components/ui";
import {
  Booking,
  Format,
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
type Game = {
  id: string;
  host: string;
  format: string;
  sport: string;
  place: string;
  startAt: string;
  endAt: string;
  totalPaise: number;
  sharePaise: number;
  seats: number;
  joined: number;
  status: string;
  booked: boolean;
  mine: boolean;
  hosting: boolean;
  attended: boolean;
  submitted: boolean;
  score: string;
  side: string;
  direct: boolean;
};
export default function Courts() {
  return (
    <Suspense>
      <CourtGames />
    </Suspense>
  );
}
function CourtGames() {
  const params = useSearchParams(),
    [sport, set] = useState(
      params.get("sport") === "TENNIS" ? "TENNIS" : "BADMINTON",
    ),
    [target, invite] = useState(""),
    [booking, choose] = useState(params.get("booking") || "");
  const formats = useData<Format[]>("/sports/formats"),
    bookings = useData<Booking[]>("/bookings/mine"),
    games = useData<Game[]>("/courts"),
    record =
      useData<
        { name: string; wins: number; appearances: number; win_rate: number }[]
      >("/courts/record");
  const players = useData<
      {
        userId: string;
        name: string;
        distanceKm: number;
        experience: string;
        start: string;
        end: string;
        mode: string;
      }[]
    >("/courts/players?sport=" + sport),
    a = useAction();
  function create(v: Record<string, string>) {
    a.run(async () => {
      await send("/courts", {
        formatId: v.format,
        bookingId: booking || undefined,
        invitedId: target || undefined,
        partner: !!v.partner,
        place: v.place,
        ...(!booking && {
          startAt: instant(v.date, v.start),
          endAt: instant(v.date, v.end),
          totalPaise: paise(v.total),
        }),
      });
      games.reload();
      invite("");
      return "Invitation saved. The original booking stays separate.";
    });
  }
  return (
    <>
      <Heading title="Court games" kicker="Individual sports">
        <Link className="btn" href={"/discover?sport=" + sport}>
          Browse courts
        </Link>
      </Heading>
      <div className="segments">
        {["BADMINTON", "TENNIS"].map((s) => (
          <button
            key={s}
            aria-pressed={sport === s}
            onClick={() => {
              set(s);
              invite("");
              choose("");
            }}
          >
            {label(s)}
          </button>
        ))}
      </div>
      <div className="split">
        <div className="stack">
          <section className="card flow">
            <div className="between">
              <h2>Compatible players</h2>
              <Link href="/onboarding" className="inline">
                Edit preferences
              </Link>
            </div>
            <Result
              load={players}
              empty="No matching opt-in players. Adjust your preferences or publish an invitation."
            >
              {(list) =>
                list.map((p) => (
                  <div key={p.userId} className="between item">
                    <div>
                      <strong>{p.name}</strong>
                      <small>
                        {p.distanceKm} km · {p.experience || "Open level"} ·{" "}
                        {p.mode || "Any format"}{" "}
                        {p.start && p.start + " – " + p.end}
                      </small>
                    </div>
                    <button
                      className="btn secondary"
                      onClick={() => {
                        invite(p.userId);
                        document.getElementById("invite")?.scrollIntoView();
                      }}
                    >
                      Invite
                    </button>
                  </div>
                ))
              }
            </Result>
          </section>
          <section className="flow">
            <div className="between">
              <h2>Invitations & history</h2>
              <button className="inline" onClick={games.reload}>
                Refresh
              </button>
            </div>
            <Result
              load={{
                ...games,
                data: games.data?.filter((g) => g.sport === sport),
              }}
              empty="No court games yet."
            >
              {(list) =>
                list.map((g) => (
                  <GameRow
                    key={g.id}
                    game={g}
                    reload={() => {
                      games.reload();
                      record.reload();
                    }}
                  />
                ))
              }
            </Result>
          </section>
        </div>
        <aside className="flow">
          <form
            id="invite"
            className="card flow"
            onSubmit={(e) => {
              e.preventDefault();
              create(fields(e.currentTarget));
            }}
          >
            <h2>Plan a game</h2>
            <label>
              Invite
              <select value={target} onChange={(e) => invite(e.target.value)}>
                <option value="">Open to players</option>
                {players.data?.map((p) => (
                  <option key={p.userId} value={p.userId}>
                    {p.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Format
              <select name="format" required>
                <Options
                  items={formats.data?.filter((f) => f.code.startsWith(sport))}
                />
              </select>
            </label>
            <label className="row">
              <input name="partner" type="checkbox" />
              Doubles · First joiner is my partner
            </label>
            <label>
              Reservation
              <select value={booking} onChange={(e) => choose(e.target.value)}>
                <option value="">Propose before booking</option>
                {bookings.data
                  ?.filter((b) => b.bookingStatus === "CONFIRMED")
                  .map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.bookingRef} · {formatIst(b.startAt)}
                    </option>
                  ))}
              </select>
            </label>
            {!booking && (
              <>
                <label>
                  Public court name
                  <input required maxLength={140} name="place" />
                </label>
                <label>
                  Date
                  <input
                    type="date"
                    name="date"
                    defaultValue={istDay(1)}
                    required
                  />
                </label>
                <div className="two">
                  <label>
                    Start (IST)
                    <input
                      name="start"
                      required
                      type="time"
                      defaultValue="18:00"
                    />
                  </label>
                  <label>
                    End (IST)
                    <input
                      name="end"
                      required
                      type="time"
                      defaultValue="19:00"
                    />
                  </label>
                </div>
                <label>
                  Proposed total (₹)
                  <input
                    type="number"
                    min={0}
                    step=".01"
                    name="total"
                    required
                  />
                </label>
              </>
            )}
            <small>
              Joining accepts the court, time and equal cost split. A doubles
              invite opens remaining seats after the first acceptance.
              Coordinate payment directly.
            </small>
            <Feedback state={a} />
            <button disabled={a.busy} className="btn lime">
              {target ? "Send invitation" : "Publish invitation"}
            </button>
          </form>
          <section className="card flow">
            <h2>Verified record</h2>
            <Result load={record} empty="No verified results yet.">
              {(rows) =>
                rows.map((r) => (
                  <p key={r.name}>
                    {r.name} · {r.wins}/{r.appearances} wins · {r.win_rate}%
                  </p>
                ))
              }
            </Result>
          </section>
        </aside>
      </div>
    </>
  );
}
function GameRow({ game: g, reload }: { game: Game; reload: () => void }) {
  const a = useAction();
  function act(action: string, body?: unknown) {
    a.run(async () => {
      await send("/courts/" + g.id + "/" + action, body);
      reload();
      return "Response saved.";
    });
  }
  return (
    <article className="card flow">
      <div className="between">
        <strong>
          {g.host} · {g.format}
        </strong>
        <Status value={g.status} />
      </div>
      <h3>
        {g.place} {g.score}
      </h3>
      <small>
        {g.booked ? "Linked booking" : "Proposed court"} ·{" "}
        {formatIst(g.startAt)} – {formatIst(g.endAt)}
      </small>
      <p>
        {g.joined}/{g.seats} joined · {g.side} · {formatInr(g.totalPaise)} total
        · {formatInr(g.sharePaise)} your direct share
      </p>
      <Feedback state={a} />
      <fieldset disabled={a.busy} className="row">
        {g.status === "OPEN" &&
          (g.hosting ? (
            <button className="btn secondary" onClick={() => act("cancel")}>
              Close invitation
            </button>
          ) : (
            !g.mine && (
              <>
                <button
                  className="btn"
                  onClick={() => act("join?expectedJoined=" + g.joined)}
                >
                  Agree & join
                </button>
                {g.direct && (
                  <button className="inline" onClick={() => act("decline")}>
                    Decline direct invite
                  </button>
                )}
              </>
            )
          ))}
        {g.mine && g.status === "AGREED" && !g.attended && (
          <button className="btn" onClick={() => act("attend")}>
            Confirm attendance
          </button>
        )}
        {g.mine && g.attended && g.status !== "VERIFIED" && (
          <form
            className="flow"
            onSubmit={(e) => {
              e.preventDefault();
              const d = fields(e.currentTarget);
              act("scores", { home: Number(d.home), away: Number(d.away) });
            }}
          >
            <div className="two">
              {["home", "away"].map((k) => (
                <label key={k}>
                  {label(k)} score
                  <input type="number" min={0} max={99} name={k} required />
                </label>
              ))}
            </div>
            <small>
              All players must submit matching scores for verification.
            </small>
            <button className="btn">
              {g.submitted ? "Resubmit" : "Submit result"}
            </button>
          </form>
        )}
      </fieldset>
    </article>
  );
}
