"use client";
import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Challenge, Format, Team, useAction, useData, send, fields } from "@/lib/data";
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
  const [query, setQuery] = useState("");
  const list = useData<Challenge[]>("/challenges?"+query);
  const formats = useData<Format[]>("/sports/formats");
  const districts = useData<{id:string; name:string}[]>("/districts");
  return (
    <>
      <Heading title="Challenges" kicker="Find opponents">
        <Link href="/bookings" className="btn">
          Host from a booking
        </Link>
      </Heading>
      <form className="card challengeFilters" onReset={() => setQuery("")} onSubmit={e=>{
        e.preventDefault();
        const values = fields(e.currentTarget);
        const q = new URLSearchParams();
        for(const [name,value] of Object.entries(values)) if(value) q.set(name,value);
        if(values.day){
          const start=Date.parse(values.day+"T00:00:00+05:30");
          q.delete("day");
          q.set("after", new Date(start).toISOString());
          q.set("before", new Date(start+86400000).toISOString());
        }
        setQuery(q.toString());
      }}>
        <label>Sport<select name="sportFormatId"><option value="">All team sports</option>
          <Options items={formats.data?.filter(f=>f.teamBased)} /></select></label>
        <label>Host district<select name="districtId"><option value="">All districts</option><Options items={districts.data}/></select></label>
        <label>Match day · IST<input type="date" name="day" /></label>
        <label>Players per side<input type="number" name="players" min={2} max={30} placeholder="Any" /></label>
        <label>Availability<select name="status"><option value="">All listings</option><option value="OPEN">Open</option><option value="MATCHED">Matched</option></select></label>
        <div className="row"><button className="btn lime">Filter</button><button type="reset" className="inline">Reset</button></div>
      </form>
      <div className="split">
        <Result
          load={list}
          empty="No open challenges yet. Host a game from a confirmed reservation."
        >
          {(items) => (
            <div className="flow">
              {items.map((c) => (
                <ChallengeRow key={c.id} c={c} sport={formats.data?.find(f => f.id === c.sportFormatId)?.name} reload={list.reload} />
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
function ChallengeRow({ c, sport, reload }: { c: Challenge; sport?: string; reload: () => void }) {
  const router = useRouter();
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
    host = mine.data?.some((t) => t.id === c.hostTeamId && t.canManage),
    hostTeam = mine.data?.find((t) => t.id === c.hostTeamId),
    eligible = mine.data?.filter(
      (t) =>
        t.canManage &&
        t.id !== c.hostTeamId &&
        (t.sportFormatId === c.sportFormatId ||
          (hostTeam?.sportId && t.sportId === hostTeam.sportId)),
    );
  function act(path: string, data?: unknown) {
    a.run(async () => {
      const result=await send<{fixtureId?:string}>(base + path, data);
      if(result?.fixtureId) {router.push("/matches?id="+result.fixtureId);return;}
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
      <p><strong>{sport || "Team sport"}{c.playersPerSide > 0 && " · " + c.playersPerSide + " per side"}</strong></p>
      <p>{c.venueName || "Venue to be agreed"} · {formatIst(c.startAt)}</p>
      {c.notes && <p className="muted">{c.notes}</p>}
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
                  {mine.error && <p role="alert">{mine.error}</p>}
                  {mine.data && !host && !eligible?.length && !d.applications.length && c.status === "OPEN" &&
                    <p className="muted">A representative of a team in this sport can apply.</p>}
                  {host && !d.applications.length && <small>No applications yet.</small>}
                  {c.status === "OPEN" && !host && !!eligible?.length && !d.applications.some(a=>a.status==="PENDING") && (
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
                          <Options items={eligible} />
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
                      <div>{x.applicantTeamName} · {x.status}{x.message && <p>{x.message}</p>}</div>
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
                  {(host || d.applications.some(x=>x.status==="SELECTED")) && c.status === "MATCHED" && d.challenge.bookingId && (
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
