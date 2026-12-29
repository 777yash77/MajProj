"use client";
import { useState } from "react";
import Link from "next/link";
import {
  Booking,
  Venue,
  fields,
  instant,
  istDay,
  paise,
  send,
  useAction,
  useData,
} from "@/lib/data";
import { apiFetch, formatInr } from "@/lib/api";
import { Feedback, Result, Heading, Options, Empty } from "@/components/ui";
import { Reservation } from "@/components/Reservations";
import { Calendar } from "@/components/Calendar";
import { useAuth } from "@/lib/auth";
type Dashboard = {
  upcomingBookings: number;
  cancelledBookings: number;
  confirmedVenueIncomePaise: number;
  claimedPendingPaise: number;
  outstandingVenuePaise: number;
  securityCountersVisible: boolean;
  openSecurityIncidents: number;
  camerasOnlineOrDemo: number;
};
export default function Owner() {
  const venues = useData<Venue[]>("/owner/venues"),
    [id, set] = useState("");
  return (
    <>
      <Heading title="Venue operations" kicker="Owner dashboard" />
      <Result load={venues} empty="No venues assigned to this account.">
        {(items) => (
          <>
            <label>
              Managed venue
              <select
                value={id || items[0].id}
                onChange={(e) => set(e.target.value)}
              >
                <Options items={items} />
              </select>
            </label>
            <Operations
              key={id}
              venue={items.find((v) => v.id === id) || items[0]}
            />
          </>
        )}
      </Result>
    </>
  );
}
function Operations({ venue: v }: { venue: Venue }) {
  const { hasRole } = useAuth(),
    base = "/owner/venues/" + v.id,
    dash = useData<Dashboard>(base + "/dashboard"),
    bookings = useData<Booking[]>(base + "/bookings"),
    a = useAction(),
    [date, day] = useState(istDay()),
    [filter, set] = useState("Upcoming"),
    [version, bump] = useState(0);
  const reload = () => {
    dash.reload();
    bookings.reload();
    bump((n) => n + 1);
  };
  async function download() {
    const csv = await apiFetch<string>(base + "/bookings/export.csv");
    const url = URL.createObjectURL(new Blob([csv], { type: "text/csv" }));
    const link = document.createElement("a");
    link.href = url;
    link.download = "reservations.csv";
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  function onDay(b: Booking) {
    return new Date(Date.parse(b.startAt) + 19800000)
      .toISOString()
      .startsWith(date);
  }
  return (
    <>
      <nav className="row workspaceNav" aria-label="Venue workspace">
        <a href="#overview">Overview</a>
        <a href="#reservations">Reservations</a>
        <a href="#calendar">Calendar</a>
        <a href="#resources">Resources</a>
        <Link href="/messages">Messages</Link>
        <Link href="/notifications">Alerts</Link>
        {hasRole("VENUE_OWNER") && <a href="#staff">Staff</a>}
      </nav>
      <Result load={dash}>
        {(d) => (
          <>
            <div className="metrics statsBand" id="overview">
              {Object.entries({
                "Upcoming reservations": d.upcomingBookings,
                "Venue receipts": formatInr(d.confirmedVenueIncomePaise),
                "Awaiting review": formatInr(d.claimedPendingPaise),
                Outstanding: formatInr(d.outstandingVenuePaise),
                "Cancelled bookings": d.cancelledBookings,
              }).map(([k, val]) => (
                <div className="card compact" key={k}>
                  <small>{k}</small>
                  <h2>{val}</h2>
                </div>
              ))}
            </div>
            <div className="between">
              <small>
                Only acknowledged venue receipts count as income. Team shares
                stay separate.
              </small>
              {d.securityCountersVisible && (
                <Link href="/owner/monitoring" className="btn">
                  Open VenueGuard · {d.openSecurityIncidents} open ·{" "}
                  {d.camerasOnlineOrDemo} online/demo
                </Link>
              )}
            </div>
          </>
        )}
      </Result>
      <div className="split">
        <div className="flow">
          <div className="between">
            <h2 id="reservations">Reservations</h2>
            <button className="btn secondary" onClick={() => a.run(download)}>
              Export CSV
            </button>
          </div>
          <Feedback state={a} />
          <div className="segments">
            {["Today", "Upcoming", "Selected date", "Pending", "All"].map(
              (k) => (
                <button
                  key={k}
                  aria-pressed={filter === k}
                  onClick={() => {
                    if (k === "Today") day(istDay());
                    set(k);
                  }}
                >
                  {k}
                </button>
              ),
            )}
          </div>
          <Result load={bookings} empty="No reservations yet.">
            {(list) => {
              const shown = list
                .filter(
                  (b) =>
                    filter === "All" ||
                    (filter === "Pending"
                      ? b.bookingStatus === "AWAITING_CONFIRMATION"
                      : filter === "Upcoming"
                        ? Date.parse(b.endAt) > Date.now() &&
                          !["EXPIRED", "CANCELLED"].includes(b.bookingStatus)
                        : onDay(b)),
                )
                .reverse();
              return shown.length ? (
                shown.map((b) => (
                  <Reservation owner key={b.id} b={b} reload={reload} />
                ))
              ) : (
                <Empty>No matching reservations.</Empty>
              );
            }}
          </Result>
        </div>
        <aside className="flow" id="calendar">
          <div className="card">
            <Calendar
              key={version}
              date={date}
              change={(d) => {
                day(d);
                set("Selected date");
              }}
              id={v.id}
            />
          </div>
          <section className="card compact" id="resources">
            <h3>Resources</h3>
            {v.resources.map((r) => (
              <div className="item" key={r.id}>
                <strong>{r.name}</strong>
                <small>
                  {r.surfaceType} · {r.capacityPlayers} players ·{" "}
                  {formatInr(r.basePricePerHourPaise)}/hr
                </small>
              </div>
            ))}
          </section>
          <details className="card">
            <summary>Add walk-in</summary>
            <form
              className="flow"
              onSubmit={(e) => {
                e.preventDefault();
                const f = fields(e.currentTarget);
                a.run(async () => {
                  const result = await send<Booking>(
                    base + "/bookings/walk-in",
                    {
                      resourceId: f.resource,
                      startAt: instant(date, f.start),
                      endAt: instant(date, f.end),
                      agreedTotalPaise: paise(f.total),
                      customerNote: f.note,
                      markPaid: !!f.paid,
                    },
                  );
                  reload();
                  return "Walk-in saved · " + result.bookingStatus;
                });
              }}
            >
              <label>
                Resource · {date}
                <select required name="resource">
                  <Options items={v.resources} />
                </select>
              </label>
              <label>
                Start (IST)
                <input required name="start" type="time" />
              </label>
              <label>
                End (IST)
                <input required name="end" type="time" />
              </label>
              <label>
                Agreed price (₹)
                <input name="total" min={0} step=".01" required type="number" />
              </label>
              <label>
                Customer note
                <input name="note" />
              </label>
              <label className="row">
                <input name="paid" type="checkbox" />I verified receipt offline
              </label>
              <button className="btn" disabled={a.busy}>
                Save walk-in
              </button>
            </form>
          </details>
          {hasRole("VENUE_OWNER") && (
            <form
              className="card flow"
              onSubmit={(e) => {
                e.preventDefault();
                const metres = fields(e.currentTarget).radius;
                a.run(async () => {
                  await send(
                    "/preparation/venues/" + v.id + "/radius?metres=" + metres,
                    undefined,
                    "PUT",
                  );
                  return "Updated check-in radius.";
                });
              }}
            >
              <label>
                PlayGrid Check-In radius (metres)
                <input
                  required
                  type="number"
                  name="radius"
                  min="25"
                  max="500"
                  placeholder="Default 100"
                />
              </label>
              <button className="btn">Update radius</button>
              <Link className="inline" href="/matches">
                Assist players at check-in →
              </Link>
            </form>
          )}
          {hasRole("VENUE_OWNER") && <Staff base={base + "/staff"} />}
        </aside>
      </div>
    </>
  );
}
const flags = {
  canManageBookings: "Bookings",
  canManageSchedule: "Schedule",
  canViewSecurity: "View incidents",
  canManageSecurity: "Manage security",
  canViewEvidence: "Private evidence",
};
type StaffRow = {
  userId: string;
  displayName: string;
  staffLabel: string;
  status: string;
} & Record<keyof typeof flags, boolean>;
function Staff({ base }: { base: string }) {
  const staff = useData<StaffRow[]>(base),
    a = useAction();
  function editor(s?: StaffRow) {
    return (
      <form
        key={s?.userId || "add"}
        className="item flow"
        onSubmit={(e) => {
          e.preventDefault();
          const f = fields(e.currentTarget);
          if (!confirm("Save these venue permissions?")) return;
          a.run(async () => {
            await send(
              base + (s ? "/" + s.userId : ""),
              {
                userId: s?.userId || f.userId,
                staffLabel: s?.staffLabel || f.staffLabel,
                ...Object.fromEntries(
                  Object.keys(flags).map((k) => [k, !!f[k]]),
                ),
              },
              s ? "PUT" : "POST",
            );
            staff.reload();
          });
        }}
      >
        {s ? (
          <strong>
            {s.displayName} · {s.staffLabel} · {s.status}
          </strong>
        ) : (
          <>
            <label>
              Staff account UUID
              <input name="userId" required />
            </label>
            <label>
              Role label
              <input name="staffLabel" required />
            </label>
          </>
        )}
        {Object.entries(flags).map(([k, l]) => (
          <label key={k} className="row">
            <input
              type="checkbox"
              name={k}
              defaultChecked={s?.[k as keyof typeof flags]}
            />
            {l}
          </label>
        ))}
        <button className="btn" disabled={a.busy}>
          {s ? "Update access" : "Add staff"}
        </button>
        {s && (
          <button
            className="btn danger"
            type="button"
            onClick={() => {
              if (confirm("Revoke this staff assignment?"))
                a.run(async () => {
                  await send(base + "/" + s.userId, undefined, "DELETE");
                  staff.reload();
                });
            }}
          >
            Revoke
          </button>
        )}
      </form>
    );
  }
  return (
    <details className="card">
      <summary id="staff">Staff permissions</summary>
      <Feedback state={a} />
      <Result load={staff}>
        {(items) => items.filter((s) => s.status === "ACTIVE").map(editor)}
      </Result>
      {editor()}
    </details>
  );
}
