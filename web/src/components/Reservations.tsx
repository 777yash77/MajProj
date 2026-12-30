import Link from "next/link";
import { useState } from "react";
import { useAuth } from "@/lib/auth";
import { formatInr, formatIst } from "@/lib/api";
import {
  Booking,
  fields,
  paise,
  send,
  Team,
  useAction,
  useData,
} from "@/lib/data";
import { Feedback, Options, Result, Status } from "./ui";
type Summary = {
  venueAcknowledgedReceiptPaise: number;
  teamShareSettledPaise: number;
  pendingReview: {
    id: string;
    purpose: string;
    amountPaise: number;
    reference: string;
  }[];
  obligations: {
    id: string;
    payerUserId: string;
    purpose: string;
    amountPaise: number;
    claimedPaise: number;
    acknowledgedPaise: number;
    status: string;
    countsAsVenueReceipt: boolean;
  }[];
};
export function Payments({ id, reload }: { id: string; reload: () => void }) {
  const { user } = useAuth(),
    [show, open] = useState(false),
    data = useData<Summary>(show ? "/payments/bookings/" + id : null),
    a = useAction();
  function write(path: string, body: unknown) {
    a.run(async () => {
      await send("/payments/" + path, body);
      data.reload();
      reload();
    });
  }
  return (
    <details onToggle={(e) => open(e.currentTarget.open)}>
      <summary>Payments & ledger</summary>
      <Feedback state={a} />
      {show && (
        <Result load={data}>
          {(s) => (
            <div className="flow">
              <div className="metrics">
                <div>
                  <small>Venue acknowledged</small>
                  <strong>{formatInr(s.venueAcknowledgedReceiptPaise)}</strong>
                </div>
                <div>
                  <small>Team share settled separately</small>
                  <strong>{formatInr(s.teamShareSettledPaise)}</strong>
                </div>
              </div>
              {s.obligations.map((o) => (
                <div key={o.id} className="compact">
                  <div className="between">
                    <strong>
                      {o.purpose} · {formatInr(o.amountPaise)}
                    </strong>
                    <Status value={o.status} />
                  </div>
                  <small>
                    {o.countsAsVenueReceipt ? "Venue receipt" : "Team share"} ·
                    Claimed {formatInr(o.claimedPaise)} · Acknowledged{" "}
                    {formatInr(o.acknowledgedPaise)}
                  </small>
                  {o.payerUserId === user?.userId &&
                    ["OPEN", "PARTIALLY_ACKNOWLEDGED", "DISPUTED"].includes(
                      o.status,
                    ) &&
                    o.amountPaise - o.acknowledgedPaise > 0 && (
                      <form
                        className="flow"
                        onSubmit={(e) => {
                          e.preventDefault();
                          const remaining = o.amountPaise - o.acknowledgedPaise;
                          write("obligations/" + o.id + "/evidence", {
                            claimedAmountPaise: remaining,
                            method: "UPI_EXTERNAL",
                            externalReference: fields(e.currentTarget).ref,
                            idempotencyKey: crypto.randomUUID(),
                          });
                        }}
                      >
                        <label>
                          {o.status === "DISPUTED"
                            ? "Resubmit corrected UPI reference"
                            : "Direct UPI reference (test mode)"}
                          <input name="ref" required />
                        </label>
                        <small>
                          Remaining balance:{" "}
                          {formatInr(o.amountPaise - o.acknowledgedPaise)}.
                          Unverified until the recipient checks their own
                          records.
                        </small>
                        <button disabled={a.busy} className="btn">
                          {o.status === "DISPUTED"
                            ? "Resubmit claim"
                            : "Submit claim"}
                        </button>
                      </form>
                    )}
                </div>
              ))}
              {s.pendingReview.map((c) => (
                <div className="warn compact" key={c.id}>
                  Unverified · {c.purpose} · {formatInr(c.amountPaise)} ·{" "}
                  {c.reference}
                  <div className="row">
                    {[true, false].map((accept) => (
                      <button
                        disabled={a.busy}
                        key={String(accept)}
                        className="btn"
                        onClick={() => {
                          if (
                            confirm(
                              accept
                                ? "Have you independently verified this payment?"
                                : "Reject this reference?",
                            )
                          )
                            write("evidence/" + c.id + "/acknowledge", {
                              accept,
                            });
                        }}
                      >
                        {accept ? "Acknowledge receipt" : "Reject"}
                      </button>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          )}
        </Result>
      )}
    </details>
  );
}
export function Reservation({
  b,
  reload,
  owner = false,
  teams = [],
}: {
  b: Booking;
  reload: () => void;
  owner?: boolean;
  teams?: Team[];
}) {
  const a = useAction();
  function act(path: string, body?: unknown) {
    a.run(async () => {
      await send(path, body);
      reload();
    });
  }
  return (
    <section className="card compact">
      <div className="between">
        <strong>
          {b.bookingRef} · {formatInr(b.quotedTotalPaise)}
        </strong>
        <Status value={b.bookingStatus} />
      </div>
      <p>
        {formatIst(b.startAt)} – {formatIst(b.endAt)}
      </p>
      <div className="row">
        Payment <Status value={b.paymentSummaryStatus} />
        <Status value={b.bookingFlow} />
      </div>
      {b.bookingStatus === "HOLD" && (
        <small>Hold expires {formatIst(b.holdExpiresAt)}</small>
      )}
      {b.cancellationReason && <small>{b.cancellationReason}</small>}
      <Feedback state={a} />
      <Payments id={b.id} reload={reload} />
      {owner && ["HOLD", "AWAITING_CONFIRMATION"].includes(b.bookingStatus) && (
        <button
          disabled={a.busy}
          className="btn"
          onClick={() => act("/bookings/" + b.id + "/confirm")}
        >
          Confirm reservation
        </button>
      )}
      {!owner && b.bookingStatus === "CONFIRMED" && (
        <>
          <Link className="inline" href={"/courts?booking=" + b.id}>
            Invite a court player →
          </Link>
          {teams.length > 0 && (
            <details>
              <summary>Post an open team challenge</summary>
              <form
                className="flow"
                onSubmit={(e) => {
                  e.preventDefault();
                  const v = fields(e.currentTarget);
                  a.run(async () => {
                    await send("/challenges", {
                      bookingId: b.id,
                      hostTeamId: v.team,
                      startAt: b.startAt,
                      endAt: b.endAt,
                      matchMode: "FRIENDLY",
                      totalCostPaise: b.quotedTotalPaise,
                      playersPerSide: Number(v.players),
                      opponentSharePaise: paise(v.cost),
                    });
                    return "Challenge posted. Manage applications under Challenges.";
                  });
                }}
              >
                <label>
                  Host team
                  <select name="team">
                    <Options items={teams} />
                  </select>
                </label>
                <label>
                  Players per side
                  <input type="number" name="players" min={2} max={30} required />
                </label>
                <label>
                  Opposing team’s agreed share (₹)
                  <input
                    name="cost"
                    required
                    min={0}
                    type="number"
                    step=".01"
                  />
                </label>
                <button className="btn" disabled={a.busy}>
                  Publish challenge
                </button>
              </form>
            </details>
          )}
        </>
      )}
      {["HOLD", "AWAITING_CONFIRMATION", "CONFIRMED"].includes(
        b.bookingStatus,
      ) && (
        <details>
          <summary>Cancel reservation</summary>
          <form
            className="flow"
            onSubmit={(e) => {
              e.preventDefault();
              act("/bookings/" + b.id + "/cancel", fields(e.currentTarget));
            }}
          >
            <small>
              Cancellation releases your reservation. Coordinate any refund with
              the venue directly.
            </small>
            <label>
              Reason
              <input name="reason" required />
            </label>
            <button disabled={a.busy} className="btn danger">
              Cancel booking
            </button>
          </form>
        </details>
      )}
    </section>
  );
}
