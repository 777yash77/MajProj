import { istDay, useData } from "@/lib/data";
import { formatIst } from "@/lib/api";
import { Result, Status } from "./ui";
type Availability = {
  resourceId: string;
  resourceName: string;
  busyIntervals: { startAt: string; endAt: string; status: string }[];
};
export function Calendar({
  id,
  date,
  change,
  resource,
}: {
  id: string;
  date: string;
  change: (day: string) => void;
  resource?: string;
}) {
  const slots = useData<Availability[]>(
    date ? "/venues/" + id + "/availability?date=" + date : null,
  );
  return (
    <section className="flow">
      <div className="between">
        <h3>Availability</h3>
        <button className="inline" type="button" onClick={slots.reload}>
          Refresh
        </button>
      </div>
      <div className="segments">
        {Array.from({ length: 7 }, (_, i) => {
          const day = istDay(i);
          return (
            <button
              key={day}
              type="button"
              aria-pressed={date === day}
              onClick={() => change(day)}
            >
              {i === 0
                ? "Today"
                : new Date(day).toLocaleDateString("en-IN", {
                    weekday: "short",
                    day: "numeric",
                    timeZone: "Asia/Kolkata",
                  })}
            </button>
          );
        })}
      </div>
      <label>
        Calendar date (IST)
        <input
          type="date"
          required
          value={date}
          onChange={(e) => change(e.target.value)}
        />
      </label>
      {date && (
        <Result load={slots} empty="No active resources.">
          {(items) =>
            items
              .filter((r) => !resource || r.resourceId === resource)
              .map((r) => (
                <div className="inset compact" key={r.resourceId}>
                  <strong>{r.resourceName}</strong>
                  {r.busyIntervals.length > 0 && (
                    <DayLoad resource={r} date={date} />
                  )}
                  {!r.busyIntervals.length ? (
                    <small>No recorded allocations for this date.</small>
                  ) : (
                    r.busyIntervals.map((b) => (
                      <div key={b.startAt} className="compact">
                        <Status value={b.status} />
                        <small>
                          {formatIst(b.startAt)} – {formatIst(b.endAt)}
                        </small>
                      </div>
                    ))
                  )}
                </div>
              ))
          }
        </Result>
      )}
    </section>
  );
}

function DayLoad({ resource, date }: { resource: Availability; date: string }) {
  const start = Date.parse(date + "T00:00:00+05:30"),
    day = 86400000;
  const minutes = Math.round(
    resource.busyIntervals.reduce(
      (sum, slot) =>
        sum +
        Math.max(
          0,
          Math.min(start + day, Date.parse(slot.endAt)) -
            Math.max(start, Date.parse(slot.startAt)),
        ),
      0,
    ) / 60000,
  );
  return (
    <div className="compact">
      <small>
        {Math.floor(minutes / 60)}h {minutes % 60}m allocated across 24 hours ·
        Includes holds and blocks
      </small>
      <meter
        min={0}
        max={1440}
        value={minutes}
        aria-label={resource.resourceName + " allocated minutes"}
        className="w-full"
      />
    </div>
  );
}
