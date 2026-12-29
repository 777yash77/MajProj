"use client";
import { Icon } from "./icons";

const STAGES = [
  { key: "AGREED", label: "Agreed" },
  { key: "VENUE", label: "Venue" },
  { key: "LINEUP", label: "Lineup" },
  { key: "CHECKIN", label: "Check-in" },
  { key: "LIVE", label: "Live" },
  { key: "VERIFIED", label: "Verified" },
] as const;

function stageIndex(status: string): number {
  switch (status.toUpperCase()) {
    case "DRAFT":
      return 0;
    case "OPPONENT_CONFIRMED":
      return 1;
    case "LINEUPS_CONFIRMED":
    case "SCHEDULED":
      return 2;
    case "AWAITING_CHECK_IN":
    case "CHECK_IN_OPEN":
    case "READY_TO_START":
      return 3;
    case "IN_PROGRESS":
    case "RESULT_PENDING":
      return 4;
    case "COMPLETED":
    case "VERIFIED":
      return 5;
    default:
      return -1;
  }
}

/** Visual progress timeline for Match Centre (never fakes status; derived strictly from backend state). */
export function MatchProgressTimeline({ status }: { status: string }) {
  const active = stageIndex(status);
  if (active < 0) return null;
  return (
    <ol className="pgTimeline" aria-label="Match progress">
      {STAGES.map((st, idx) => {
        const done = idx < active || (idx === 5 && active === 5);
        const current = idx === active && active < 5;
        return (
          <li
            key={st.key}
            className={done ? "is-done" : current ? "is-current" : ""}
            aria-current={current ? "step" : undefined}
          >
            <span className="pgTimelineDot">
              {done ? <Icon name="check" size={12} /> : idx + 1}
            </span>
            <span className="pgTimelineLabel">{st.label}</span>
          </li>
        );
      })}
    </ol>
  );
}

/** Honest animated discovery pulse for matchmaking/open contract search (zero fake percentages). */
export function DiscoveryPulse({ text = "Checking compatible matches…" }: { text?: string }) {
  return (
    <div className="pgDiscoveryPulse" role="status">
      <span className="pgRadar" aria-hidden>
        <span />
        <span />
      </span>
      <span>{text}</span>
    </div>
  );
}

/** Animated geofence indicator for PlayGrid GPS Check-In (never marks verified before server confirmation). */
export function GeoCheckInVisual({
  verified,
  radiusMetres,
  statusText,
}: {
  verified: boolean;
  radiusMetres?: number;
  statusText: string;
}) {
  return (
    <div className={"pgGeoVisual" + (verified ? " is-verified" : "")}>
      <span className="pgGeoRing" aria-hidden>
        <Icon name={verified ? "matchReady" : "gpsCheckIn"} size={22} />
      </span>
      <div>
        <strong>{verified ? "Attendance verified" : "Venue geofence"}</strong>
        <small>
          {statusText}
          {radiusMetres ? ` · ${radiusMetres} m zone` : ""}
        </small>
      </div>
    </div>
  );
}

/** Lightweight layout-matched skeletons to eliminate jarring layout shifts. */
export function SkeletonCard({ variant = "feed" }: { variant?: "feed" | "venue" | "profile" | "row" }) {
  if (variant === "venue") {
    return (
      <div className="card pgSkeletonCard" aria-hidden>
        <div className="pgSkel pgSkelMedia" />
        <div className="pgSkel pgSkelLine w60" />
        <div className="pgSkel pgSkelLine w40" />
      </div>
    );
  }
  if (variant === "profile") {
    return (
      <div className="card pgSkeletonCard" aria-hidden>
        <div className="pgSkel pgSkelCover" />
        <div className="pgSkel pgSkelLine w40" />
        <div className="pgSkel pgSkelLine w80" />
      </div>
    );
  }
  if (variant === "row") {
    return <div className="pgSkel pgSkelRow" aria-hidden />;
  }
  return (
    <div className="card pgSkeletonCard" aria-hidden>
      <div className="row">
        <div className="pgSkel pgSkelAvatar" />
        <div className="pgSkelGrow">
          <div className="pgSkel pgSkelLine w40" />
          <div className="pgSkel pgSkelLine w25" />
        </div>
      </div>
      <div className="pgSkel pgSkelLine w90" />
      <div className="pgSkel pgSkelLine w60" />
    </div>
  );
}

/** Restrained celebratory banner for verified bookings, mutual contract acceptance, and promotions. */
export function CelebrationBanner({ title, detail }: { title: string; detail?: string }) {
  return (
    <div className="pgCelebrate" role="status">
      <Icon name="matchCompleted" size={20} />
      <div>
        <strong>{title}</strong>
        {detail && <small>{detail}</small>}
      </div>
    </div>
  );
}
