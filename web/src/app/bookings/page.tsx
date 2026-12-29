"use client";
import Link from "next/link";
import { Booking, Team, useData } from "@/lib/data";
import { Heading, Result } from "@/components/ui";
import { Reservation } from "@/components/Reservations";
export default function Bookings() {
  const list = useData<Booking[]>("/bookings/mine"),
    teams = useData<Team[]>("/teams/mine");
  return (
    <>
      <Heading kicker="Direct UPI · Test mode" title="My bookings">
        <div className="row">
          <Link className="btn secondary" href="/challenges">
            Challenges
          </Link>
          <Link className="btn" href="/discover">
            Find venues
          </Link>
        </div>
      </Heading>
      <p>
        Reservations and payments have separate statuses. PlayGrid holds no
        funds. Only the recipient can acknowledge a claim.
      </p>
      <Result
        load={list}
        empty="No bookings yet. Choose a venue to request your first quote."
      >
        {(items) => (
          <div className="two items-start">
            {items.map((b) => (
              <Reservation
                key={b.id}
                b={b}
                reload={list.reload}
                teams={teams.data}
              />
            ))}
          </div>
        )}
      </Result>
    </>
  );
}
