"use client";
import { useData, useAction, send, Venue, label } from "@/lib/data";
import { Heading, Status, Feedback, Result } from "@/components/ui";
type Overview = {
  totalUsers: number;
  pendingVenues: number;
  openReports: number;
  openResultDisputes: number;
  openPaymentDisputes: number;
  outboxPending: number;
  monitoringHealthAggregate: {
    totalCameras: number;
    onlineOrDemoCameras: number;
    rawMediaAccessNote: string;
  };
};
export default function Admin() {
  const info = useData<Overview>("/admin/overview"),
    reports =
      useData<
        {
          id: string;
          targetType: string;
          reasonCode: string;
          details: string;
          excerpt: string;
        }[]
      >("/admin/reports"),
    list = useData<(Venue & { approvalStatus: string })[]>("/admin/venues"),
    a = useAction();
  function change(path: string, status?: string) {
    if (
      confirm(
        status
          ? "Set venue to " + label(status) + "?"
          : "Rebuild official standings from verified results?",
      )
    )
      a.run(async () => {
        await send(
          "/admin/" + path,
          status ? { status, note: "Reviewed by admin" } : undefined,
        );
        info.reload();
        list.reload();
        return "Updated.";
      });
  }
  return (
    <>
      <Heading title="Administration" kicker="Platform moderation">
        <button
          className="btn secondary"
          disabled={a.busy}
          onClick={() => change("rankings/rebuild")}
        >
          Rebuild standings
        </button>
      </Heading>
      <Feedback state={a} />
      <Result load={info}>
        {(v) => (
          <>
            <div className="tiles">
              {Object.entries({
                Users: v.totalUsers,
                "Pending venues": v.pendingVenues,
                "Open reports": v.openReports,
                "Score disputes": v.openResultDisputes,
                "Payment disputes": v.openPaymentDisputes,
                "Cameras online or demo":
                  v.monitoringHealthAggregate.onlineOrDemoCameras +
                  " / " +
                  v.monitoringHealthAggregate.totalCameras,
              }).map(([k, x]) => (
                <div key={k} className="card">
                  <small>{k}</small>
                  <h2>{x}</h2>
                </div>
              ))}
            </div>
            <p>{v.monitoringHealthAggregate.rawMediaAccessNote}</p>
          </>
        )}
      </Result>
      <section className="card flow">
        <h2>Moderation queue</h2>
        <Result load={reports} empty="No open reports.">
          {(items) =>
            items.map((r) => (
              <article key={r.id} className="flow item">
                <h3>
                  {label(r.targetType)} · {label(r.reasonCode)}
                </h3>
                <p>{r.details}</p>
                {r.excerpt && (
                  <blockquote className="inset">{r.excerpt}</blockquote>
                )}
                <div className="row">
                  {[false, true]
                    .filter((remove) => !remove || r.excerpt)
                    .map((remove) => (
                      <button
                        key={String(remove)}
                        disabled={a.busy}
                        className={remove ? "btn danger" : "btn secondary"}
                        onClick={() => {
                          const note = prompt(
                            "Record the reason for this review decision.",
                          );
                          if (!note) return;
                          a.run(async () => {
                            await send("/admin/reports/" + r.id + "/review", {
                              remove,
                              note,
                            });
                            reports.reload();
                            info.reload();
                            return "Review saved.";
                          });
                        }}
                      >
                        {remove ? "Remove content" : "Dismiss report"}
                      </button>
                    ))}
                </div>
              </article>
            ))
          }
        </Result>
      </section>
      <section className="card flow">
        <h2>Venue approvals</h2>
        <Result load={list}>
          {(items) =>
            items.map((v) => (
              <div key={v.id} className="between item">
                <div>
                  <strong>{v.name}</strong>
                  <small>{v.areaLabel}</small>
                </div>
                <Status value={v.approvalStatus} />
                <div className="row">
                  {["APPROVED", "SUSPENDED"].map((status) => (
                    <button
                      className="btn secondary"
                      key={status}
                      disabled={a.busy}
                      onClick={() =>
                        change("venues/" + v.id + "/approval", status)
                      }
                    >
                      {status === "APPROVED" ? "Approve" : "Suspend"}
                    </button>
                  ))}
                </div>
              </div>
            ))
          }
        </Result>
      </section>
    </>
  );
}
