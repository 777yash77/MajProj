"use client";
import { Suspense, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { VenueCard } from "@/components/Sports";
import { Feedback, Heading, Options, Result } from "@/components/ui";
import { Calendar } from "@/components/Calendar";
import { useAuth } from "@/lib/auth";
import {
  Booking,
  Format,
  Resource,
  Venue,
  instant,
  istDay,
  localVenues,
  send,
  useAction,
  useData,
} from "@/lib/data";
import { formatInr, formatIst } from "@/lib/api";
export default function Discover() {
  return (
    <Suspense>
      <Search />
    </Suspense>
  );
}
function Search() {
  const [sport, set] = useState(""),
    [filter, search] = useState(""),
    params = useSearchParams(),
    selected = params.get("venue"),
    code = params.get("sport");
  const formats = useData<Format[]>("/sports/formats"),
    filterId =
      sport ||
      params.get("format") ||
      formats.data?.find((f) => code && f.code.startsWith(code))?.id ||
      "",
    venues = useData<Venue[]>(
      localVenues + (filterId ? "&sportFormatId=" + filterId : ""),
    );
  return (
    <>
      <Heading title="Explore" kicker="Venues, players, teams & clubs">
        <div className="row">
          <Link className="btn secondary" href="/bookings">
            My bookings
          </Link>
          <Link className="btn lime" href="/contracts">
            Open Contracts
          </Link>
        </div>
      </Heading>
      <nav className="row workspaceNav" aria-label="Explore workspace">
        <Link href="/discover" aria-current="page">Venues</Link>
        <Link href="/find">Players &amp; Teams</Link>
        <Link href="/teams">Teams</Link>
        <Link href="/clubs">Clubs</Link>
        <Link href="/challenges">Challenges</Link>
        <Link href="/standings">Rankings</Link>
      </nav>
      <div className="card two">
        <label>
          Venue or neighbourhood
          <input
            type="search"
            placeholder="Search by name or area"
            value={filter}
            onChange={(e) => search(e.target.value)}
          />
        </label>
        <label>
          Sport
          <select
            value={filterId}
            onChange={(e) => {
              if (code || params.has("format"))
                window.history.replaceState(null, "", "/discover");
              set(e.target.value);
            }}
          >
            <option value="">All sports</option>
            <Options items={formats.data} />
          </select>
        </label>
      </div>
      <Feedback state={formats} />
      <Result load={venues} empty="No approved venues for this sport.">
        {(list) => {
          const shown = list.filter(
            (v) =>
              (v.name + " " + v.areaLabel)
                .toLowerCase()
                .includes(filter.trim().toLowerCase()) &&
              (!selected || selected === v.id),
          );
          return (
            <>
              {selected && (
                <Link className="inline" href="/discover">
                  ← All venues
                </Link>
              )}
              {!shown.length && (
                <p>No matching venues. Try another area or sport.</p>
              )}
              <div className={selected ? "" : "two"}>
                {shown.map((v) => (
                  <VenueCard key={v.id + sport} venue={v}>
                    <p>{v.description}</p>
                    <small>{v.addressPublic}</small>
                    <small>{v.monitoringNotice}</small>
                    {v.resources
                      .filter(
                        (r) => !filterId || r.sportFormatIds.includes(filterId),
                      )
                      .map((r) => (
                        <div key={r.id} className="between item">
                          <div>
                            <strong>{r.name}</strong>
                            <small>
                              {r.surfaceType} · {r.capacityPlayers} players ·{" "}
                              {formatInr(r.basePricePerHourPaise)}/hr
                            </small>
                          </div>
                        </div>
                      ))}
                    {selected ? (
                      <Reserve
                        resources={v.resources.filter(
                          (r) =>
                            !filterId || r.sportFormatIds.includes(filterId),
                        )}
                        venue={v.id}
                        sport={filterId}
                      />
                    ) : (
                      <Link
                        href={
                          "/discover?venue=" +
                          v.id +
                          (filterId ? "&format=" + filterId : "")
                        }
                        className="btn"
                      >
                        Check availability
                      </Link>
                    )}
                  </VenueCard>
                ))}
              </div>
            </>
          );
        }}
      </Result>
      <small>
        Demo venue images are illustrations. The server checks availability when
        you request a hold.
      </small>
    </>
  );
}
function Reserve({
  resources,
  venue,
  sport,
}: {
  resources: Resource[];
  venue: string;
  sport: string;
}) {
  const [date, day] = useState(istDay(1)),
    [id, set] = useState(resources[0]?.id),
    resource = resources.find((r) => r.id === id);
  if (!resource) return <p>No resources available.</p>;
  return (
    <div className="flow">
      <label>
        Choose a resource
        <select value={id} onChange={(e) => set(e.target.value)}>
          <Options items={resources} />
        </select>
      </label>
      <div className="two">
        <Calendar id={venue} resource={id} date={date} change={day} />
        <Quote key={date + id} r={resource} date={date} sport={sport} />
      </div>
    </div>
  );
}
function Quote({
  r,
  date,
  sport,
}: {
  r: Resource;
  date: string;
  sport: string;
}) {
  const { user } = useAuth(),
    [time, set] = useState("19:00"),
    [minutes, duration] = useState(r.slotDurationMin),
    [quote, review] = useState<{
      id: string;
      startAt: string;
      endAt: string;
      totalPaise: number;
      validUntil: string;
    }>(),
    [hold, done] = useState<Booking>(),
    a = useAction();
  if (hold)
    return (
      <div role="status" className="notice flow">
        <h3>Slot held · {hold.bookingRef}</h3>Expires{" "}
        {formatIst(hold.holdExpiresAt)}. Payment and confirmation are pending.
        <Link href="/bookings" className="btn">
          Open bookings
        </Link>
      </div>
    );
  return (
    <form
      className="flow"
      onSubmit={(e) => {
        e.preventDefault();
        a.run(async () => {
          if (quote) {
            done(
              await send<Booking>("/bookings/holds", {
                quoteId: quote.id,
                bookingFlow: "DIRECT_PAYER",
                idempotencyKey: "hold-" + quote.id,
              }),
            );
            return;
          }
          const startAt = instant(date, time);
          if (Date.parse(startAt) < Date.now())
            throw Error("Choose a future start time.");
          review(
            await send("/bookings/quotes", {
              resourceId: r.id,
              sportFormatId: sport || undefined,
              startAt,
              endAt: new Date(
                Date.parse(startAt) + minutes * 60000,
              ).toISOString(),
            }),
          );
        });
      }}
    >
      <h3>Private booking</h3>
      <label>
        Duration (minutes)
        <input
          type="number"
          min={30}
          max={360}
          value={minutes}
          onChange={(e) => {
            duration(Number(e.target.value));
            review(undefined);
          }}
          required
        />
      </label>
      <label>
        Start time (IST)
        <input
          type="time"
          required
          value={time}
          disabled={a.busy}
          onChange={(e) => {
            set(e.target.value);
            review(undefined);
          }}
        />
      </label>
      <small>{r.cancellationPolicyText}</small>
      {quote && (
        <div className="inset compact">
          <h2>{formatInr(quote.totalPaise)}</h2>
          {formatIst(quote.startAt)} – {formatIst(quote.endAt)}
          <small>Quote valid until {formatIst(quote.validUntil)}</small>
          <button
            type="button"
            className="inline"
            onClick={() => review(undefined)}
          >
            Change quote
          </button>
        </div>
      )}
      <Feedback state={a} />
      {user ? (
        <button disabled={!date || a.busy} className="btn lime">
          {quote ? "Hold this slot" : "Get quote"}
        </button>
      ) : (
        <Link href="/login" className="btn">
          Sign in for a quote
        </Link>
      )}
      <small>
        Coordinate direct payment separately. You can invite an opponent from
        your bookings.
      </small>
    </form>
  );
}
