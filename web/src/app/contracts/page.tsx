"use client";
import { Suspense, useRef, useState } from "react";
import { useSearchParams, useRouter } from "next/navigation";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import { formatInr, formatIst } from "@/lib/api";
import {
  Booking,
  Format,
  Named,
  Team,
  fields,
  label,
  send,
  useAction,
  useData,
} from "@/lib/data";
import { Heading, Feedback, Options, Result, Status, Icon } from "@/components/ui";

type Contract = {
  id: string;
  contractRef: string;
  organizerUserId: string;
  organizerName: string;
  organizerTeamId: string;
  organizerTeamName: string;
  opponentUserId: string;
  opponentName: string;
  opponentTeamId: string;
  opponentTeamName: string;
  sportCode: string;
  sportFormatId: string;
  contractType: string;
  intent: string;
  title: string;
  summary: string;
  matchCount: number;
  playersPerSide: number;
  substitutesPerSide: number;
  durationMin: number;
  scoringFormat: string;
  rulesText: string;
  equipmentNotes: string;
  districtName: string;
  areaLabel: string;
  venueName: string;
  venueConfirmed: boolean;
  scheduleMode: string;
  startDate: string;
  endDate: string;
  preferredTimeLabel: string;
  recurrenceRule: string;
  estimatedTotalPaise: number;
  splitMode: string;
  organizerSharePaise: number;
  opponentSharePaise: number;
  paymentDeadlineNote: string;
  cancellationPolicy: string;
  reschedulingPolicy: string;
  replacementPolicy: string;
  noShowPolicyEnabled: boolean;
  noShowStrikeThreshold: number;
  noShowPenaltyNote: string;
  skillPreference: string;
  status: string;
  actionLabel: string;
  currentVersion: number;
  applicationCount: number;
  expiresAt: string;
};

type ContractDetail = {
  contract: Contract;
  versions: { id: string; versionNumber: number; changeNote: string; proposedBy: string; createdAt: string }[];
  acceptances: { versionNumber: number; side: string; actorName: string; acceptedAt: string }[];
  applications: {
    id: string;
    applicantName: string;
    teamName: string;
    publicTeamId: string;
    eloRating: number;
    reliabilityScore: number;
    counterSharePaise: number;
    counterScheduleNote: string;
    message: string;
    status: string;
    createdAt: string;
  }[];
  fixtures: {
    id: string;
    fixtureId?: string;
    sequenceNo: number;
    scheduledStartAt: string;
    scheduledEndAt: string;
    venueName: string;
    costPaise: number;
    status: string;
    notes: string;
  }[];
  noShowRecords: {
    id: string;
    offendingTeamName: string;
    reporterName: string;
    evidenceNote: string;
    status: string;
    resolutionNote: string;
  }[];
  mySide: string;
  organizerAccepted: boolean;
  opponentAccepted: boolean;
  canEdit: boolean;
  disclaimer: string;
};

const TYPES = [
  ["SINGLE_MATCH", "Single match"],
  ["MULTI_MATCH", "Multi-match series"],
  ["RECURRING_FRIENDLY", "Recurring friendly"],
  ["COMPETITIVE_SERIES", "Competitive series"],
  ["INDIVIDUAL_SPORT", "Individual / doubles"],
  ["VENUE_FIRST", "Venue already booked"],
  ["OPPONENT_FIRST", "Opponent first"],
];

export default function ContractsPage() {
  return (
    <Suspense>
      <ContractsHub />
    </Suspense>
  );
}

function ContractsHub() {
  const params = useSearchParams();
  const router = useRouter();
  const { user } = useAuth();
  const id = params.get("id");
  const [mineOnly, setMineOnly] = useState(false);
  const [sport, setSport] = useState("");
  const [ctype, setCtype] = useState("");
  const [intent, setIntent] = useState("");
  const [venueOnly, setVenueOnly] = useState("");
  const createRef = useRef<HTMLDialogElement>(null);

  const query = new URLSearchParams();
  if (mineOnly && user) query.set("mineOnly", "true");
  if (sport) query.set("sportCode", sport);
  if (ctype) query.set("contractType", ctype);
  if (intent) query.set("intent", intent);
  if (venueOnly) query.set("venueConfirmed", venueOnly);

  const list = useData<Contract[]>("/contracts?" + query.toString());

  return (
    <>
      <Heading title="Open Contracts" kicker="Play · Match agreements">
        <div className="row">
          <Link href="/play" className="btn secondary">
            Find a game
          </Link>
          {user && (
            <button
              className="btn lime"
              onClick={() => createRef.current?.showModal()}
            >
              <Icon name="plus" size={16} /> Publish contract
            </button>
          )}
        </div>
      </Heading>
      <nav className="row workspaceNav" aria-label="Play workspace">
        <Link href="/play">Find a game</Link>
        <Link href="/contracts" aria-current="page">Open Contracts</Link>
        <Link href="/challenges">Challenges</Link>
        <Link href="/matches">Matches &amp; Check-In</Link>
        <Link href="/bookings">Bookings</Link>
      </nav>
      <dialog ref={createRef} aria-label="Publish open contract" style={{ maxWidth: 680, width: "95%" }}>
        <CreateContractForm
          close={() => createRef.current?.close()}
          created={(nextId) => {
            createRef.current?.close();
            list.reload();
            router.push("/contracts?id=" + nextId);
          }}
        />
      </dialog>
      {id && (
        <ContractDetailView
          key={id}
          id={id}
          onBack={() => router.push("/contracts")}
          onChanged={list.reload}
        />
      )}
      <section className="card flow">
        <div className="between">
          <div className="segments">
            <button
              type="button"
              aria-pressed={!mineOnly}
              onClick={() => setMineOnly(false)}
            >
              Marketplace
            </button>
            {user && (
              <button
                type="button"
                aria-pressed={mineOnly}
                onClick={() => setMineOnly(true)}
              >
                My contracts
              </button>
            )}
          </div>
          <small>
            Digital agreements are product records — direct UPI payment outside PlayGrid.
          </small>
        </div>
        <div className="tiles" style={{ gridTemplateColumns: "repeat(auto-fit, minmax(min(210px, 100%), 1fr))" }}>
          <select aria-label="Filter by sport" value={sport} onChange={(e) => setSport(e.target.value)}>
            <option value="">All sports</option>
            {["CRICKET", "FOOTBALL", "VOLLEYBALL", "BASKETBALL", "HOCKEY", "TENNIS", "BADMINTON", "TABLE_TENNIS"].map((s) => (
              <option key={s} value={s}>{label(s)}</option>
            ))}
          </select>
          <select aria-label="Filter by type" value={ctype} onChange={(e) => setCtype(e.target.value)}>
            <option value="">All contract types</option>
            {TYPES.map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
          <select aria-label="Filter by intent" value={intent} onChange={(e) => setIntent(e.target.value)}>
            <option value="">Any style</option>
            <option value="FRIENDLY">Friendly</option>
            <option value="COMPETITIVE">Competitive</option>
            <option value="PRACTICE">Practice</option>
          </select>
          <select aria-label="Filter by venue status" value={venueOnly} onChange={(e) => setVenueOnly(e.target.value)}>
            <option value="">Any venue status</option>
            <option value="true">Venue confirmed</option>
            <option value="false">Venue flexible</option>
          </select>
        </div>
      </section>
      <Result
        load={list}
        empty="No matching contracts yet. Publish an open contract to find a reliable opponent."
      >
        {(items) => (
          <div className="tiles">
            {items.map((c) => (
              <Link
                key={c.id}
                href={"/contracts?id=" + c.id}
                className="card flow"
              >
                <div className="between">
                  <span className="rolePill">{label(c.sportCode)} · {c.matchCount} {c.matchCount === 1 ? "match" : "matches"}</span>
                  <Status value={c.status} />
                </div>
                <div>
                  <h3>{c.title}</h3>
                  <small>
                    {c.contractRef} · {label(c.contractType)} · {c.playersPerSide}v{c.playersPerSide}
                  </small>
                </div>
                <p>
                  {c.organizerTeamName || c.organizerName}
                  {c.opponentTeamName || c.opponentName
                    ? ` vs ${c.opponentTeamName || c.opponentName}`
                    : " · Seeking opponent"}
                </p>
                <div className="between">
                  <strong>{formatInr(c.opponentSharePaise)} opp share</strong>
                  <small>{c.actionLabel}</small>
                </div>
                <small>
                  {c.venueConfirmed
                    ? `Venue booked · ${c.venueName}`
                    : c.areaLabel || c.districtName || "Location flexible"}
                  {c.preferredTimeLabel ? ` · ${c.preferredTimeLabel}` : ""}
                  {c.applicationCount > 0 ? ` · ${c.applicationCount} interested` : ""}
                </small>
              </Link>
            ))}
          </div>
        )}
      </Result>
    </>
  );
}

function CreateContractForm({
  close,
  created,
}: {
  close: () => void;
  created: (id: string) => void;
}) {
  const { user } = useAuth();
  const a = useAction();
  const formats = useData<Format[]>("/sports/formats");
  const districts = useData<Named[]>("/districts");
  const mine = useData<Team[]>(user ? "/teams/mine" : null);
  const bookings = useData<Booking[]>(user ? "/bookings/mine" : null);
  const [formatId, setFormatId] = useState("");
  const [type, setType] = useState("SINGLE_MATCH");

  const activeFmt = formats.data?.find((f) => f.id === formatId) || formats.data?.[0];
  const isIndividual = type === "INDIVIDUAL_SPORT" || (activeFmt && !activeFmt.teamBased);

  return (
    <form
      className="pad flow"
      onSubmit={(e) => {
        e.preventDefault();
        const v = fields(e.currentTarget);
        a.run(async () => {
          const totalPaise = Math.round((Number(v.totalInr) || 0) * 100);
          const oppPaise = v.oppShareInr ? Math.round(Number(v.oppShareInr) * 100) : undefined;
          const res = await send<ContractDetail>("/contracts", {
            sportFormatId: activeFmt?.id,
            organizerTeamId: isIndividual ? undefined : v.teamId || undefined,
            contractType: type,
            intent: v.intent,
            title: v.title,
            summary: v.summary,
            matchCount: Number(v.matchCount) || 1,
            playersPerSide: Number(v.playersPerSide) || (isIndividual ? 1 : 5),
            substitutesPerSide: Number(v.subs) || 0,
            durationMin: Number(v.duration) || 60,
            scoringFormat: v.scoringFormat,
            rulesText: v.rulesText,
            equipmentNotes: v.equipmentNotes,
            districtId: v.districtId || undefined,
            areaLabel: v.areaLabel,
            bookingId: v.bookingId || undefined,
            scheduleMode: v.scheduleMode,
            preferredTimeLabel: v.preferredTimeLabel,
            estimatedTotalPaise: totalPaise,
            splitMode: v.splitMode,
            opponentSharePaise: oppPaise,
            noShowPolicyEnabled: !!v.noShowPolicy,
            noShowStrikeThreshold: Number(v.strikeThreshold) || 2,
            skillPreference: v.skillPreference,
          });
          created(res.contract.id);
        });
      }}
    >
      <div className="between">
        <h2>Publish open contract</h2>
        <button type="button" className="icon" onClick={close} aria-label="Close">
          <Icon name="close" />
        </button>
      </div>
      <div className="two">
        <label>
          Sport
          <select value={activeFmt?.id || ""} onChange={(e) => setFormatId(e.target.value)} required>
            {formats.data?.map((f) => (
              <option key={f.id} value={f.id}>{f.name}</option>
            ))}
          </select>
        </label>
        <label>
          Contract type
          <select value={type} onChange={(e) => setType(e.target.value)}>
            {TYPES.map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </label>
      </div>
      <label>
        Title
        <input name="title" required maxLength={160} placeholder="e.g. 5-Match Saturday Evening Cricket Series" />
      </label>
      {!isIndividual && (
        <label>
          Your team (Admin, Co-admin, or Captain)
          <select name="teamId" required>
            <Options
              items={mine.data?.filter(
                (t) =>
                  t.canManage &&
                  (!activeFmt ||
                    (activeFmt.sportId && t.sportId
                      ? t.sportId === activeFmt.sportId
                      : t.sportFormatId === activeFmt.id)),
              )}
            />
          </select>
        </label>
      )}
      <div className="two">
        <label>
          Number of matches (1–12)
          <input name="matchCount" type="number" min={1} max={12} defaultValue={type === "MULTI_MATCH" || type === "COMPETITIVE_SERIES" ? 5 : 1} />
        </label>
        <label>
          Players per side
          <input name="playersPerSide" type="number" min={isIndividual ? 1 : 2} max={30} defaultValue={isIndividual ? 1 : 5} />
        </label>
        <label>
          Style
          <select name="intent">
            <option value="FRIENDLY">Friendly</option>
            <option value="COMPETITIVE">Competitive</option>
            <option value="PRACTICE">Practice</option>
          </select>
        </label>
        <label>
          Skill preference
          <select name="skillPreference">
            <option value="ANY">Any level</option>
            <option value="BEGINNER">Beginner</option>
            <option value="INTERMEDIATE">Intermediate</option>
            <option value="COMPETITIVE">Competitive</option>
          </select>
        </label>
      </div>
      <div className="two">
        <label>
          District
          <select name="districtId">
            <option value="">Flexible</option>
            <Options items={districts.data} />
          </select>
        </label>
        <label>
          Preferred time
          <input name="preferredTimeLabel" placeholder="e.g. Saturdays, 6–8 PM IST" />
        </label>
      </div>
      <div className="two">
        <label>
          Estimated total cost (₹)
          <input name="totalInr" type="number" min={0} step="1" defaultValue={1600} />
        </label>
        <label>
          Cost split
          <select name="splitMode">
            <option value="EQUAL">50 / 50 Equal split</option>
            <option value="ORGANIZER_PAYS">Organizer pays all</option>
            <option value="OPPONENT_PAYS">Opponent pays all</option>
            <option value="CUSTOM">Custom share</option>
          </select>
        </label>
      </div>
      <details className="inset">
        <summary>Advanced options (venue booking, rules &amp; no-show policy)</summary>
        <div className="flow">
          <label>
            Link confirmed venue booking (optional)
            <select name="bookingId" defaultValue="">
              <option value="">No booking yet (opponent-first)</option>
              {bookings.data?.filter((b) => b.bookingStatus === "CONFIRMED").map((b) => (
                <option key={b.id} value={b.id}>{b.bookingRef} · {formatIst(b.startAt)}</option>
              ))}
            </select>
          </label>
          <div className="two">
            <label>
              Substitutes per side
              <input name="subs" type="number" min={0} max={20} defaultValue={2} />
            </label>
            <label>
              Duration (minutes)
              <input name="duration" type="number" min={15} max={360} defaultValue={60} />
            </label>
            <label>
              Schedule mode
              <select name="scheduleMode">
                <option value="FLEXIBLE">Flexible</option>
                <option value="EXACT">Exact</option>
              </select>
            </label>
            <label>
              Custom opponent share (₹)
              <input name="oppShareInr" type="number" min={0} placeholder="Optional" />
            </label>
          </div>
          <label>
            Scoring format
            <input name="scoringFormat" placeholder="e.g. 10 overs per side or 2 x 25 min halves" />
          </label>
          <label>
            Rules &amp; notes
            <textarea name="rulesText" rows={2} placeholder="Fair play, substitute rules, equipment…" />
          </label>
          <label className="row">
            <input type="checkbox" name="noShowPolicy" />
            Enable mutually agreed no-show strike policy (requires evidence &amp; dispute option)
          </label>
        </div>
      </details>
      <Feedback state={a} />
      <button className="btn lime" disabled={a.busy}>
        Publish contract
      </button>
    </form>
  );
}

function ContractDetailView({
  id,
  onBack,
  onChanged,
}: {
  id: string;
  onBack: () => void;
  onChanged: () => void;
}) {
  const { user } = useAuth();
  const detail = useData<ContractDetail>("/contracts/" + encodeURIComponent(id));
  const mine = useData<Team[]>(user ? "/teams/mine" : null);
  const bookings = useData<Booking[]>(user ? "/bookings/mine" : null);
  const a = useAction();

  return (
    <Result load={detail}>
      {(d) => {
        const c = d.contract;
        const alreadyAccepted =
          (d.mySide === "ORGANIZER" && d.organizerAccepted) ||
          (d.mySide === "OPPONENT" && d.opponentAccepted);
        const canApply =
          user &&
          d.mySide === "VIEWER" &&
          (c.status === "OPEN" || c.status === "NEGOTIATING");

        return (
          <section className="card stack">
            <div className="between">
              <div>
                <button className="inline" onClick={onBack}>← All contracts</button>
                <h2>{c.title}</h2>
                <small>
                  {c.contractRef} · v{c.currentVersion} · {label(c.contractType)} · {label(c.sportCode)} · {c.playersPerSide}v{c.playersPerSide}
                </small>
              </div>
              <div className="row">
                <span className="rolePill">{c.actionLabel}</span>
                <Status value={c.status} />
              </div>
            </div>
            <div className="contractAction">
              <strong>{c.status==="AWAITING_ACCEPTANCE" ? alreadyAccepted ? "Waiting for the other side" : d.mySide==="VIEWER" ? "Opponent selected" : "Review and accept the current terms" :
                c.status==="AWAITING_VENUE_CONFIRMATION" ? "Attach a booking for both sides to review" :
                c.status==="CONFIRMED" ? "Select your lineup in Match Centre" : c.actionLabel}</strong>
              {c.expiresAt && ["DRAFT","OPEN","NEGOTIATING","AWAITING_ACCEPTANCE","AWAITING_VENUE_CONFIRMATION"].includes(c.status) &&
                <small>Offer closes {formatIst(c.expiresAt)}</small>}
              <small>{d.disclaimer}</small>
            </div>
            <div className="metrics">
              <div>
                <small>Matches</small>
                <strong>{c.matchCount}</strong>
              </div>
              <div>
                <small>Total estimate</small>
                <strong>{formatInr(c.estimatedTotalPaise)}</strong>
              </div>
              <div>
                <small>Organizer share</small>
                <strong>{formatInr(c.organizerSharePaise)}</strong>
              </div>
              <div>
                <small>Opponent share</small>
                <strong>{formatInr(c.opponentSharePaise)}</strong>
              </div>
              <div>
                <small>Dual acceptance</small>
                <strong>
                  {d.organizerAccepted ? "Org ✓" : "Org …"} / {d.opponentAccepted ? "Opp ✓" : "Opp …"}
                </strong>
              </div>
            </div>
            <div className="split">
              <div className="flow">
                <h3>Terms &amp; Policies</h3>
                <strong>{c.organizerTeamName || c.organizerName} · {c.opponentTeamName || c.opponentName || "Seeking opponent"}</strong>
                <small>{c.durationMin} min · {c.substitutesPerSide} substitutes per side · {label(c.intent)}</small>
                {c.summary && <p>{c.summary}</p>}
                {c.rulesText && <p>{c.rulesText}</p>}
                {c.scoringFormat && <small>Scoring · {c.scoringFormat}</small>}
                {c.equipmentNotes && <small>Equipment · {c.equipmentNotes}</small>}
                {c.paymentDeadlineNote && <small>Payment due · {c.paymentDeadlineNote}</small>}
                {c.noShowPolicyEnabled && c.noShowPenaltyNote && <small>No-show terms · {c.noShowPenaltyNote}</small>}
                {!c.venueConfirmed && <small>{[c.startDate,c.endDate,c.preferredTimeLabel,c.recurrenceRule,c.areaLabel,c.districtName].filter(Boolean).join(" · ")}</small>}
                <small><strong>Cancellation:</strong> {c.cancellationPolicy}</small>
                <small><strong>Rescheduling:</strong> {c.reschedulingPolicy}</small>
                <small><strong>Replacements:</strong> {c.replacementPolicy}</small>
                <small>
                  <strong>No-show policy:</strong>{" "}
                  {c.noShowPolicyEnabled
                    ? `Enabled (${c.noShowStrikeThreshold} verified absences → contractual review; never silently alters played stats).`
                    : "Not enabled for this contract."}
                </small>
                <h3>Independent Fixtures ({d.fixtures.length})</h3>
                {d.fixtures.map((fx) => (
                  <div className="between item" key={fx.id}>
                    <div>
                      <strong>Match #{fx.sequenceNo}</strong> · {formatInr(fx.costPaise)}
                      <small>{fx.venueName || "Venue TBD"} · {fx.notes}</small>
                    </div>
                    <div className="row">
                      <Status value={fx.status} />
                      {fx.scheduledStartAt && <small>{formatIst(fx.scheduledStartAt)}{fx.scheduledEndAt && ' – ' + formatIst(fx.scheduledEndAt)}</small>}
                      {d.canEdit && fx.fixtureId && <Link className="btn lime" href={"/matches?id="+fx.fixtureId}>Match Centre →</Link>}
                      {d.canEdit && !fx.fixtureId && fx.status !== "CANCELLED" && fx.status !== "COMPLETED" && (
                        <button
                          className="inline"
                          disabled={a.busy}
                          onClick={() =>
                            a.run(async () => {
                              await send(`/contracts/${id}/fixtures/${fx.id}/status`, {
                                status: "CANCELLED",
                                notes: "Cancelled individually — remaining fixtures stay intact.",
                              });
                              detail.reload();
                              onChanged();
                            })
                          }
                        >
                          Cancel fixture
                        </button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
              <div className="flow">
                <Feedback state={a} />
                {d.mySide !== "VIEWER" && c.status==="AWAITING_ACCEPTANCE" && !alreadyAccepted && (
                  <button
                    className="btn lime"
                    disabled={a.busy}
                    onClick={() =>
                      a.run(async () => {
                        await send(`/contracts/${id}/accept`, { expectedVersion: c.currentVersion });
                        detail.reload();
                        onChanged();
                        return `Accepted version v${c.currentVersion}.`;
                      })
                    }
                  >
                    Accept v{c.currentVersion} terms
                  </button>
                )}
                {d.canEdit && ["OPEN","NEGOTIATING","AWAITING_ACCEPTANCE","AWAITING_VENUE_CONFIRMATION"].includes(c.status) && (
                  <details className="inset">
                    <summary>Propose revision (invalidates prior acceptance)</summary>
                    <form
                      className="flow"
                      onSubmit={(e) => {
                        e.preventDefault();
                        const v = fields(e.currentTarget);
                        a.run(async () => {
                          await send(`/contracts/${id}/revise`, {
                            changeNote: v.changeNote,
                            estimatedTotalPaise: v.totalInr ? Math.round(Number(v.totalInr) * 100) : undefined,
                            preferredTimeLabel: v.preferredTimeLabel || undefined,
                          });
                          detail.reload();
                          onChanged();
                          return "Revised version created — fresh acceptance required.";
                        });
                      }}
                    >
                      <label>
                        Change summary
                        <input name="changeNote" required placeholder="e.g. Updated time to Sunday evening" />
                      </label>
                      <label>
                        New total estimate (₹)
                        <input name="totalInr" type="number" min={0} defaultValue={c.estimatedTotalPaise / 100} />
                      </label>
                      <label>
                        Preferred schedule
                        <input name="preferredTimeLabel" defaultValue={c.preferredTimeLabel} />
                      </label>
                      <button className="btn secondary" disabled={a.busy}>Create new version</button>
                    </form>
                  </details>
                )}
                {d.canEdit && ["OPEN","NEGOTIATING","AWAITING_ACCEPTANCE","AWAITING_VENUE_CONFIRMATION"].includes(c.status) && (
                  <form
                    className="inset flow"
                    onSubmit={(e) => {
                      e.preventDefault();
                      const v = fields(e.currentTarget);
                      if (!v.bookingId) return;
                      a.run(async () => {
                        await send(`/contracts/${id}/confirm-venue`, { bookingId: v.bookingId });
                        detail.reload();
                        onChanged();
                        return "Booking linked. Both teams must accept the new version.";
                      });
                    }}
                  >
                    <strong>{c.venueConfirmed ? "Change booking" : "Attach confirmed booking"}</strong><small>Both teams will need to accept the new slot.</small>
                    <select name="bookingId" defaultValue="">
                      <option value="">Choose confirmed booking…</option>
                      {bookings.data?.filter((b) => b.bookingStatus === "CONFIRMED").map((b) => (
                        <option key={b.id} value={b.id}>{b.bookingRef} · {formatIst(b.startAt)}</option>
                      ))}
                    </select>
                    <button className="btn secondary" disabled={a.busy}>Confirm venue</button>
                  </form>
                )}
                {canApply && (
                  <form
                    className="inset flow"
                    onSubmit={(e) => {
                      e.preventDefault();
                      const v = fields(e.currentTarget);
                      a.run(async () => {
                        await send(`/contracts/${id}/applications`, {
                          applicantTeamId: v.teamId || undefined,
                          counterSharePaise: v.counterInr ? Math.round(Number(v.counterInr) * 100) : undefined,
                          counterScheduleNote: v.counterScheduleNote || undefined,
                          message: v.message,
                        });
                        detail.reload();
                        onChanged();
                        return "Application submitted.";
                      });
                    }}
                  >
                    <h3>Apply or counteroffer</h3>
                    {c.contractType !== "INDIVIDUAL_SPORT" && (
                      <label>
                        Your team
                        <select name="teamId" required>
                          <Options
                            items={mine.data?.filter(
                              (t) =>
                                t.canManage &&
                                (t.sportFormatId === c.sportFormatId ||
                                  (c.sportCode && t.sportCode
                                    ? t.sportCode === c.sportCode
                                    : false)),
                            )}
                          />
                        </select>
                      </label>
                    )}
                    <label>
                      Counter share (₹, optional)
                      <input name="counterInr" type="number" min={0} placeholder={String(c.opponentSharePaise / 100)} />
                    </label>
                    <label>
                      Schedule note (optional)
                      <input name="counterScheduleNote" placeholder="e.g. Sundays work best" />
                    </label>
                    <label>
                      Message
                      <textarea name="message" rows={2} placeholder="Introduce your team or availability" />
                    </label>
                    <button className="btn lime" disabled={a.busy}>Submit proposal</button>
                  </form>
                )}
                {d.applications.length > 0 && (
                  <div className="flow">
                    <h3>Applications ({d.applications.length})</h3>
                    {d.applications.map((app) => (
                      <div className="item compact" key={app.id}>
                        <div className="between">
                          <strong>{app.teamName || app.applicantName}</strong>
                          <Status value={app.status} />
                        </div>
                        <small>
                          {app.eloRating ? `${app.eloRating} Elo · ` : ""}
                          Reliability {app.reliabilityScore}%
                          {app.counterSharePaise >= 0 ? ` · Counter: ${formatInr(app.counterSharePaise)}` : ""}
                        </small>
                        {app.counterScheduleNote && <p>Proposed schedule · {app.counterScheduleNote}</p>}
                        <p>{app.message}</p>
                        {d.mySide === "ORGANIZER" && ["PENDING", "NEGOTIATING"].includes(app.status) && (
                          <div className="row">
                            <button
                              className="btn lime"
                              disabled={a.busy}
                              onClick={() =>
                                a.run(async () => {
                                  await send(`/contracts/${id}/applications/${app.id}/select`, {});
                                  detail.reload();
                                  onChanged();
                                })
                              }
                            >
                              Select opponent
                            </button>
                            <button
                              className="btn secondary"
                              disabled={a.busy}
                              onClick={() =>
                                a.run(async () => {
                                  await send(`/contracts/${id}/applications/${app.id}/reject`, {});
                                  detail.reload();
                                  onChanged();
                                })
                              }
                            >
                              Reject
                            </button>
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                )}
                <details className="inset">
                  <summary>Version history ({d.versions.length})</summary>
                  {d.versions.map((ver) => (
                    <div key={ver.id} className="item compact">
                      <strong>v{ver.versionNumber} · {ver.proposedBy}</strong>
                      <small>{ver.changeNote} · {formatIst(ver.createdAt)}</small>
                    </div>
                  ))}
                </details>
              </div>
            </div>
          </section>
        );
      }}
    </Result>
  );
}
