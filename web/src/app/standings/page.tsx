"use client";
import { useState } from "react";
import { useData, Named, Standing } from "@/lib/data";
import { Board } from "@/components/Sports";
import { Heading, Result, Tier, Options } from "@/components/ui";
export default function Standings() {
  const seasons = useData<
      (Named & {
        provisionalMinFixtures: number;
        championshipMinFixtures: number;
      })[]
    >("/standings/seasons"),
    [id, set] = useState(""),
    season = seasons.data?.find((s) => s.id === id) || seasons.data?.[0],
    scores = useData<Standing[]>("/standings" + (id ? "?seasonId=" + id : ""));
  return (
    <>
      <Heading title="Rankings" kicker="District competition" />
      <div className="split">
        <div className="flow">
          <Result load={seasons}>
            {(list) => (
              <label>
                Season
                <select
                  value={season?.id}
                  onChange={(e) => set(e.target.value)}
                >
                  <Options items={list} />
                </select>
              </label>
            )}
          </Result>
          <Result load={scores} empty="No ranked teams yet.">
            {(list) => (
              <Board
                full
                rows={list.filter((r) => r.seasonId === season?.id)}
              />
            )}
          </Result>
        </div>
        <aside className="card flow">
          <h2>Competitive tiers</h2>
          <div className="row">
            {["BRONZE", "SILVER", "GOLD", "PLATINUM", "DIAMOND"].map((t) => (
              <Tier key={t} tier={t} />
            ))}
          </div>
          <p>
            Only verified, assigned ranked fixtures affect official standings.
            Friendlies, practice, guest appearances and self-reported games are
            excluded.
          </p>
          {season && (
            <small>
              Provisional threshold · {season.provisionalMinFixtures} fixtures
              <br />
              Championship threshold · {season.championshipMinFixtures} fixtures
            </small>
          )}
        </aside>
      </div>
    </>
  );
}
