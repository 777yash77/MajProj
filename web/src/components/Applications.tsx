import { Feedback, Result } from "./ui";
import { useAction, useData, send, fields } from "@/lib/data";
import Link from "next/link";
export function Applications({
  id,
  refresh,
}: {
  id: string;
  refresh: () => void;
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
  return (
    <>
      <details>
        <summary>Membership requests</summary>
        <Result load={list}>
          {(items) =>
            items
              .filter((x) => x.kind === "APPLICATION" && x.status === "PENDING")
              .map((x) => (
                <div className="item flow" key={x.id}>
                  <Link className="inline" href={"/profile?id=" + x.userId}>
                    Applicant profile →
                  </Link>
                  {x.message}
                  <div className="row">
                    {[true, false].map((accept) => (
                      <button
                        type="button"
                        key={String(accept)}
                        className="btn"
                        disabled={a.busy}
                        onClick={() =>
                          a.run(async () => {
                            await send(
                              "/teams/invitations/" + x.id + "/respond",
                              { accept },
                            );
                            list.reload();
                            refresh();
                          })
                        }
                      >
                        {accept ? "Approve" : "Reject"}
                      </button>
                    ))}
                  </div>
                </div>
              ))
          }
        </Result>
      </details>
      <details>
        <summary>Recruitment details</summary>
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
          <label>
            Open positions
            <input name="positions" maxLength={120} />
          </label>
          <label>
            Playing schedule
            <input name="schedule" maxLength={120} />
          </label>
          <button className="btn">Publish details</button>
        </form>
      </details>
      <Feedback state={a} />
    </>
  );
}
