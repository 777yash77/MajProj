"use client";
import { useState } from "react";
import { useData, Named, Standing } from "@/lib/data";
import { Board } from "@/components/Sports";
import { Heading, Result, Options } from "@/components/ui";
import { TierCrestSvg, TIER_META, TIER_ORDER } from "@/components/TierEmblem";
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
          <div className="pgTierShowcase">
            {TIER_ORDER.map((t) => {
              const meta = TIER_META[t];
              return (
                <div key={t} className={`pgTierCard is-${t.toLowerCase()}`}>
                  <TierCrestSvg tier={t} size={44} />
                  <div style={{ minWidth: 0 }}>
                    <div className="row" style={{ gap: 6 }}>
                      <strong>{meta.label}</strong>
                      <span className="pgTierRankNum">{meta.num}</span>
                    </div>
                    <small>{meta.title} · {meta.summary}</small>
                  </div>
                </div>
              );
            })}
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
