"use client";
import Link from "next/link";
import { useState } from "react";
import { useLive } from "@/lib/live";
import { useAction, useData, send } from "@/lib/data";
import { Heading, Feedback, Result, Status } from "@/components/ui";
import { formatIst } from "@/lib/api";
type Alert = {
  id: string;
  title: string;
  body: string;
  severity: string;
  category: string;
  read: boolean;
  simulated: boolean;
  createdAt: string;
  actionLink: string;
};
export default function Inbox() {
  const [unread, toggle] = useState(false),
    list = useData<Alert[]>("/notifications?unreadOnly=" + unread),
    a = useAction(),
    live = useLive(list.reload);
  return (
    <>
      <Heading title="Notifications" kicker={"Inbox · " + live}>
        <label className="row">
          <input
            type="checkbox"
            checked={unread}
            onChange={(e) => toggle(e.target.checked)}
          />
          Unread only
        </label>
        {list.data?.some((n) => !n.read) && (
          <button
            className="btn secondary"
            disabled={a.busy}
            onClick={() =>
              a.run(async () => {
                await send("/notifications/read-all");
                list.reload();
                return "All notifications marked read.";
              })
            }
          >
            Mark all read
          </button>
        )}
      </Heading>
      <Feedback state={a} />
      <Result load={list} empty="You’re all caught up.">
        {(items) =>
          items.map((n) => (
            <article key={n.id} className="card compact">
              <div className="row">
                {n.simulated && <Status value="SIMULATED" />}
                <Status value={n.severity} />
                <Status value={n.category} />
                {!n.read && <strong>Unread</strong>}
              </div>
              <h3>{n.title}</h3>
              <p>{n.body}</p>
              <div className="between">
                <small>{formatIst(n.createdAt)}</small>
                {/^\/((teams|matches|messages|community)\?id=[a-f0-9-]+$|courts$)/.test(
                  n.actionLink,
                ) && (
                  <Link href={n.actionLink} className="inline">
                    Review
                  </Link>
                )}
                {!n.read && (
                  <button
                    className="btn secondary"
                    disabled={a.busy}
                    onClick={() =>
                      a.run(async () => {
                        await send("/notifications/" + n.id + "/read");
                        list.reload();
                      })
                    }
                  >
                    Mark read
                  </button>
                )}
              </div>
            </article>
          ))
        }
      </Result>
    </>
  );
}
