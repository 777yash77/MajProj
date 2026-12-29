"use client";
import { useCallback, useRef, useEffect, useState } from "react";
import { Venue, useAction, useData, send, label, fields } from "@/lib/data";
import { formatIst, BACKEND_ORIGIN } from "@/lib/api";
import {
  Feedback,
  Heading,
  Result,
  Options,
  Icon,
  Status,
} from "@/components/ui";
import { useLive } from "@/lib/live";
type Camera = {
  id: string;
  areaLabel: string;
  alias: string;
  sourceType: string;
  simulated: boolean;
  paused: boolean;
  detectorStatus: string;
  lastHeartbeatAt: string;
};
type Incident = {
  id: string;
  incidentRef: string;
  areaLabel: string;
  cameraAlias: string;
  status: string;
  resolution: string;
  severity: string;
  simulated: boolean;
  summaryLabel: string;
  reason: string;
  eventCount: number;
  lastSeenAt: string;
  evidenceObjectId: string;
};
export default function Monitor() {
  const venues = useData<Venue[]>("/owner/venues"),
    [id, set] = useState("");
  return (
    <>
      <Heading title="VenueGuard" kicker="Safety monitoring" />
      <Result load={venues} empty="No assigned venues.">
        {(items) => (
          <>
            <label>
              Venue
              <select
                value={id || items[0].id}
                onChange={(e) => set(e.target.value)}
              >
                <Options items={items} />
              </select>
            </label>
            <Station key={id} id={id || items[0].id} />
          </>
        )}
      </Result>
    </>
  );
}
function Station({ id }: { id: string }) {
  const base = "/owner/venues/" + id + "/monitoring",
    health = useData<{ simulatorEnabled: boolean; cameras: Camera[] }>(
      base + "/status",
    ),
    incidents = useData<Incident[]>(base + "/incidents", true),
    a = useAction();
  const { reload: reloadHealth } = health,
    { reload: reloadQueue } = incidents;
  const refresh = useCallback(() => {
    reloadHealth();
    reloadQueue();
  }, [reloadHealth, reloadQueue]);
  const live = useLive(refresh),
    [filter, set] = useState("All"),
    [sound, toggle] = useState(false),
    audio = useRef<AudioContext | null>(null),
    prev = useRef<Set<string> | null>(null);
  useEffect(
    () => () => {
      audio.current?.close();
    },
    [],
  );
  useEffect(() => {
    if (!incidents.data) return;
    const ids = incidents.data
      .filter((i) => i.status === "NEW")
      .map((i) => i.id);
    const ac = audio.current;
    if (
      ac &&
      sound &&
      prev.current &&
      ids.some((id) => !prev.current?.has(id))
    ) {
      const tone = ac.createOscillator(),
        gain = ac.createGain();
      gain.gain.value = 0.075;
      tone.connect(gain).connect(ac.destination);
      tone.start();
      tone.stop(ac.currentTime + 0.16);
    }
    prev.current = new Set(ids);
  }, [incidents.data, sound]);
  return (
    <>
      <div className="between">
        <span className="row">
          <Icon name="bell" />
          Alert stream · {live}
        </span>
        <div className="row">
          <label className="row">
            <input
              type="checkbox"
              checked={sound}
              onChange={(e) => {
                if (e.target.checked) {
                  audio.current ??= new AudioContext();
                  audio.current.resume();
                }
                toggle(e.target.checked);
              }}
            />
            Sound for new alerts
          </label>
          <button className="btn secondary" onClick={refresh}>
            Refresh
          </button>
        </div>
      </div>
      <p className="warn">
        Observations require human review. Simulations use illustrative frames.
        No validated live action detector is installed.
      </p>
      <Feedback state={a} />
      <Result load={health} empty="No registered cameras.">
        {(h) => (
          <>
            <div className="tiles">
              {h.cameras.map((c) => (
                <div key={c.id} className="card compact">
                  <div className="row">
                    <Icon name="camera" />
                    <strong>
                      {c.alias} · {c.areaLabel}
                    </strong>
                  </div>
                  <div className="row">
                    {c.simulated && <Status value="SIMULATED" />}
                    <Status value={c.paused ? "Paused" : c.detectorStatus} />
                    {c.sourceType}
                  </div>
                  <div className="between">
                    <small>
                      Last heartbeat · {formatIst(c.lastHeartbeatAt)}
                    </small>
                    <button
                      disabled={a.busy}
                      className="btn secondary"
                      onClick={() =>
                        a.run(async () => {
                          await send(base + "/cameras/" + c.id + "/pause", {
                            paused: !c.paused,
                          });
                          refresh();
                        })
                      }
                    >
                      {c.paused ? "Resume" : "Pause"}
                    </button>
                  </div>
                </div>
              ))}
            </div>
            {h.simulatorEnabled && h.cameras.some((c) => c.simulated) && (
              <Simulator
                base={base}
                camera={h.cameras.find((c) => c.simulated)!.id}
                refresh={refresh}
              />
            )}
          </>
        )}
      </Result>
      <div className="between">
        <h2>Incident timeline</h2>
        <div className="segments">
          {["All", "Open", "Urgent"].map((x) => (
            <button key={x} aria-pressed={filter === x} onClick={() => set(x)}>
              {x}
            </button>
          ))}
        </div>
      </div>
      <Result
        load={{
          ...incidents,
          data: incidents.data?.filter(
            (i) =>
              filter === "All" ||
              (filter === "Open"
                ? i.status !== "RESOLVED"
                : i.severity === "URGENT"),
          ),
        }}
        empty="No matching incidents."
      >
        {(items) =>
          items.map((i) => (
            <Review key={i.id} i={i} base={base} refresh={refresh} />
          ))
        }
      </Result>
    </>
  );
}
function Simulator({
  base,
  camera,
  refresh,
}: {
  base: string;
  camera: string;
  refresh: () => void;
}) {
  const a = useAction();
  return (
    <details className="card">
      <summary>Development simulator</summary>
      <div className="flow">
        <Feedback state={a} />
        <div className="row">
          {[
            "AFTER_HOURS_PRESENCE",
            "POTENTIAL_ALTERCATION",
            "PROTECTED_OBJECT_REMOVAL",
            "RESTRICTED_ZONE_ENTRY",
            "SHORT_CONTACT",
            "DUPLICATE",
          ].map((type, index) => (
            <button
              className="btn secondary"
              key={type}
              disabled={a.busy}
              onClick={() =>
                a.run(async () => {
                  const result = await send<{
                    duplicate: boolean;
                    incidentCreated: boolean;
                    reason: string;
                  }>(base + "/simulate/event", {
                    externalEventId:
                      index === 5 ? "fixed-dup-demo-key" : crypto.randomUUID(),
                    cameraId: camera,
                    eventType:
                      index === 4
                        ? "POTENTIAL_ALTERCATION"
                        : index === 5
                          ? "RESTRICTED_ZONE_ENTRY"
                          : type,
                    durationSeconds: index === 4 ? 2 : 8,
                    confidence: 0.88,
                    reason: "Synthetic training observation",
                    duringClosedHours: true,
                    authorizedAccess: false,
                    simulated: true,
                    includeSampleEvidence: true,
                  });
                  refresh();
                  return result.duplicate
                    ? "Duplicate simulation ignored."
                    : result.incidentCreated
                      ? "Simulated observation added."
                      : result.reason || "Simulation processed.";
                })
              }
            >
              Simulate {label(type).toLowerCase()}
            </button>
          ))}
        </div>
      </div>
    </details>
  );
}
function Review({
  i,
  base,
  refresh,
}: {
  i: Incident;
  base: string;
  refresh: () => void;
}) {
  const a = useAction(),
    path = base + "/incidents/" + i.id,
    [open, toggle] = useState(false),
    [url, set] = useState(""),
    timeline = useData<{
      transitions: { toStatus: string; note: string; createdAt: string }[];
    }>(open ? path : null);
  useEffect(() => {
    if (!url) return;
    const hide = () => {
      if (document.hidden) set("");
    };
    const t = setTimeout(() => set(""), 30000);
    document.addEventListener("visibilitychange", hide);
    return () => {
      clearTimeout(t);
      document.removeEventListener("visibilitychange", hide);
    };
  }, [url]);
  function update(action: string, data?: unknown) {
    a.run(async () => {
      await send(path + "/" + action, data);
      refresh();
    });
  }
  return (
    <article className="card flow">
      <div className="row">
        <Icon name="alert" />
        <Status value={i.severity} />
        {i.simulated && <Status value="SIMULATED" />}
        <Status value={i.status} />
        {i.resolution && <Status value={i.resolution} />}
        <small>{i.incidentRef}</small>
      </div>
      <h3>{i.summaryLabel}</h3>
      <p className={"reviewFlag " + i.severity}>
        {i.status === "RESOLVED"
          ? "Staff review recorded"
          : i.simulated
            ? "Simulation · No live detection"
            : "Possible incident · Human verification required"}
      </p>
      <small>
        {i.cameraAlias} · {i.areaLabel} · {i.eventCount} observations ·{" "}
        {formatIst(i.lastSeenAt)}
      </small>
      <p>{i.reason}</p>
      <Feedback state={a} />
      <div className="row">
        {i.status === "NEW" && (
          <button
            className="btn"
            disabled={a.busy}
            onClick={() =>
              update("acknowledge", { note: "Under human review" })
            }
          >
            Acknowledge
          </button>
        )}
        {i.evidenceObjectId && (
          <button
            className="btn secondary"
            disabled={a.busy}
            onClick={() => {
              if (url) set("");
              else
                a.run(async () => {
                  const res = await send<{ signedPath: string }>(
                    base + "/evidence/" + i.evidenceObjectId + "/link",
                    { note: "Human review" },
                  );
                  if (!document.hidden) set(BACKEND_ORIGIN + res.signedPath);
                });
            }}
          >
            {url ? "Close preview" : "Review evidence"}
          </button>
        )}
      </div>
      {url && (
        <figure>
          <figcaption>
            Private · Audited preview ·{" "}
            {i.simulated ? "Simulated sample" : "Evidence"}
          </figcaption>
          <img
            referrerPolicy="no-referrer"
            src={url}
            alt="Private incident evidence"
            className="max-h-80"
          />
        </figure>
      )}
      <details onToggle={(e) => toggle(e.currentTarget.open)}>
        <summary>Review history</summary>
        {open && (
          <Result load={timeline}>
            {(d) =>
              d.transitions.map((t) => (
                <p key={t.createdAt}>
                  {formatIst(t.createdAt)} · {t.toStatus} · {t.note}
                </p>
              ))
            }
          </Result>
        )}
      </details>
      {i.status !== "RESOLVED" && (
        <details>
          <summary>Resolve incident</summary>
          <form
            className="flow"
            onSubmit={(e) => {
              e.preventDefault();
              update("resolve", fields(e.currentTarget));
            }}
          >
            <label>
              Human assessment
              <select required name="resolution">
                <option value="">Select outcome</option>
                {[
                  "BENIGN",
                  "UNDETERMINED",
                  "FALSE_POSITIVE",
                  "CONFIRMED_BY_HUMAN",
                ].map((x) => (
                  <option key={x} value={x}>
                    {label(x)}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Review notes
              <input name="note" required />
            </label>
            <button disabled={a.busy} className="btn">
              Record resolution
            </button>
          </form>
        </details>
      )}
    </article>
  );
}
