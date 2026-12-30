import { Feedback, Result } from "./ui";
import { useAction, useData, send, fields } from "@/lib/data";
import Link from "next/link";
export function Applications({
  id,
  refresh,
  plain = false,
}: {
  id: string;
  refresh: () => void;
  plain?: boolean;
}) {
  const list = useData<
      {
        id: string;
        kind: string;
        status: string;
        userId: string;
        message: string;
      }[]
    >("/teams/" + id + "/invitations"),
    a = useAction();

  const requestsContent = (
    <Result load={list}>
      {(items) => {
        const pending = items.filter(
          (x) => x.kind === "APPLICATION" && x.status === "PENDING",
        );
        if (!pending.length) {
          return (
            <small className="muted">
              No pending membership requests right now.
            </small>
          );
        }
        return pending.map((x) => (
          <div className="pgLeaderRow" key={x.id}>
            <div>
              <Link className="inline" href={"/profile?id=" + x.userId}>
                Applicant profile →
              </Link>
              {x.message && (
                <small style={{ display: "block", marginTop: 4 }}>
                  {x.message}
                </small>
              )}
            </div>
            <div className="row" style={{ gap: 6 }}>
              {[true, false].map((accept) => (
                <button
                  type="button"
                  key={String(accept)}
                  className={accept ? "btn lime" : "btn secondary"}
                  disabled={a.busy}
                  onClick={() =>
                    a.run(async () => {
                      await send(
                        "/teams/invitations/" + x.id + "/respond",
                        { accept },
                      );
                      list.reload();
                      refresh();
                      return accept ? "Player approved." : "Request rejected.";
                    })
                  }
                >
                  {accept ? "Approve" : "Reject"}
                </button>
              ))}
            </div>
          </div>
        ));
      }}
    </Result>
  );

  const recruitmentForm = (
    <form
      className="flow"
      onSubmit={(e) => {
        e.preventDefault();
        const data = fields(e.currentTarget);
        a.run(async () => {
          await send("/discovery/teams/" + id, data, "PUT");
          return "Recruitment details updated.";
        });
      }}
    >
      <div className="two">
        <label>
          Experience
          <select name="experience">
            <option value="">All levels</option>
            {["BEGINNER", "INTERMEDIATE", "ADVANCED", "COMPETITIVE"].map(
              (x) => (
                <option key={x}>{x}</option>
              ),
            )}
          </select>
        </label>
        <label>
          Style
          <select name="intent">
            <option>FRIENDLY</option>
            <option>COMPETITIVE</option>
          </select>
        </label>
      </div>
      <div className="two">
        <label>
          Open positions
          <input name="positions" maxLength={120} placeholder="e.g. Keeper, Defender" />
        </label>
        <label>
          Playing schedule
          <input name="schedule" maxLength={120} placeholder="e.g. Weekday evenings" />
        </label>
      </div>
      <button className="btn lime" style={{ width: "fit-content" }}>
        Publish details
      </button>
    </form>
  );

  if (plain) {
    return (
      <div className="stack">
        <div className="pgSubCard">
          <div className="pgSubCardHeader">
            <h3>Pending membership requests</h3>
          </div>
          {requestsContent}
        </div>
        <div className="pgSubCard">
          <div className="pgSubCardHeader">
            <h3>Discovery listing details</h3>
          </div>
          {recruitmentForm}
        </div>
        <Feedback state={a} />
      </div>
    );
  }

  return (
    <>
      <details>
        <summary>Membership requests</summary>
        {requestsContent}
      </details>
      <details>
        <summary>Recruitment details</summary>
        {recruitmentForm}
      </details>
      <Feedback state={a} />
    </>
  );
}
