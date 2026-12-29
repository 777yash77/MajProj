"use client";
import { useState } from "react";
import Link from "next/link";
import { Challenge, Team, useAction, useData, send, fields } from "@/lib/data";
import { formatInr, formatIst } from "@/lib/api";
import {
  Heading,
  Result,
  Feedback,
  Options,
  Status,
  Crest,
} from "@/components/ui";
import { Payments } from "@/components/Reservations";
export default function Challenges() {
  const list = useData<Challenge[]>("/challenges");
  return (
    <>
      <Heading title="Challenges" kicker="Find opponents">
        <Link href="/bookings" className="btn">
          Host from a booking
        </Link>
      </Heading>
      <div className="split">
        <Result
          load={list}
          empty="No open challenges yet. Host a game from a confirmed reservation."
        >
          {(items) => (
            <div className="flow">
              {items.map((c) => (
                <ChallengeRow key={c.id} c={c} reload={list.reload} />
              ))}
            </div>
          )}
        </Result>
        <Series />
      </div>
    </>
  );
}
import { useAuth } from "@/lib/auth";
function Series() {
  const { user } = useAuth(),
    list = useData<
      {
        id: string;
        title: string;
        fixtureCount: number;
        currentVersion: number;
        homeTeamName: string;
        awayTeamName: string;
        status: string;
      }[]
    >(user ? "/series" : null);
  return (
    <aside className="card flow">
      <h2>Series agreements</h2>
      {user ? (
        <Result load={list} empty="No series agreements yet.">
          {(items) =>
            items.map((s) => (
              <div key={s.id} className="item">
                <strong>{s.title}</strong> · v{s.currentVersion}
                <p>
                  {s.homeTeamName} vs {s.awayTeamName}
                </p>
                {s.fixtureCount} fixtures · <Status value={s.status} />
              </div>
            ))
          }
        </Result>
      ) : (
        <Link href="/login">Sign in to review series</Link>
      )}
    </aside>
  );
}
function ChallengeRow({ c, reload }: { c: Challenge; reload: () => void }) {
  const { user } = useAuth(),
    [open, set] = useState(false),
    a = useAction(),
    base = "/challenges/" + c.id,
    details = useData<{
      challenge: { bookingId: string };
      applications: {
        id: string;
        applicantTeamName: string;
        applicantTeamId: string;
        status: string;
        message: string;
      }[];
    }>(open ? base : null),
    mine = useData<Team[]>(open ? "/teams/mine" : null),
    host = mine.data?.some((t) => t.id === c.hostTeamId);
  function act(path: string, data?: unknown) {
    a.run(async () => {
      await send(base + path, data);
      reload();
    });
  }
  return (
    <section className="card flow">
      <div className="between">
        <div className="row">
          <Crest name={c.hostTeamName} />
          <h3>{c.hostTeamName}</h3>
        </div>
        <Status value={c.status} />
      </div>
      <p>
        {c.venueName} · {formatIst(c.startAt)}
      </p>
      <small>
        {c.challengeRef} · {c.matchMode} · {formatInr(c.opponentSharePaise)}{" "}
        opposing team share
      </small>
      <Feedback state={a} />
      {user ? (
        <details onToggle={(e) => set(e.currentTarget.open)}>
          <summary>Teams & responses</summary>
          {open && (
            <Result load={details}>
              {(d) => (
                <div className="flow">
                  {c.status === "OPEN" && !host && (
                    <form
                      className="flow"
                      onSubmit={(e) => {
                        e.preventDefault();
                        act("/applications", fields(e.currentTarget));
                      }}
                    >
                      <label>
                        Representing
                        <select name="applicantTeamId" required>
                          <Options items={mine.data} />
                        </select>
                      </label>
                      <label>
                        Message
                        <input name="message" />
                      </label>
                      <button
                        className="btn"
                        disabled={!mine.data?.length || a.busy}
                      >
                        Apply to play
                      </button>
                    </form>
                  )}
                  {d.applications.map((x) => (
                    <div key={x.id} className="between">
                      {x.applicantTeamName} · {x.status}
                      {host && x.status === "PENDING" && (
                        <button
                          className="btn"
                          disabled={a.busy}
                          onClick={() =>
                            act("/applications/" + x.id + "/accept")
                          }
                        >
                          Accept opponent
                        </button>
                      )}
                    </div>
                  ))}
                  {host && c.status === "OPEN" && (
                    <button
                      className="btn secondary"
                      onClick={() => act("/private-fallback")}
                    >
                      Keep booking private
                    </button>
                  )}
                  {c.status === "MATCHED" && d.challenge.bookingId && (
                    <Payments id={d.challenge.bookingId} reload={reload} />
                  )}
                </div>
              )}
            </Result>
          )}
        </details>
      ) : (
        <Link className="inline" href="/login">
          Sign in to respond
        </Link>
      )}
    </section>
  );
}
