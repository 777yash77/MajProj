"use client";
import { useState } from "react";
import Link from "next/link";
import { formatIst } from "@/lib/api";
import { useData, useAction, send, label } from "@/lib/data";
import { Heading, Feedback, Result, Status, Icon, RankEmblem } from "@/components/ui";

type CompletionStep = {
  code: string;
  label: string;
  weight: number;
  coins: number;
  completed: boolean;
  claimed: boolean;
  fieldAnchor: string;
};

type RewardSummary = {
  coinBalance: number;
  xpTotal: number;
  level: number;
  nextLevelXp: number;
  isSynthetic: boolean;
  notice: string;
  completion: {
    percentage: number;
    completedSteps: number;
    totalSteps: number;
    coinsEarnedProfile: number;
    coinsRemainingProfile: number;
    nextActionCode?: string | null;
    nextActionMessage?: string | null;
    steps: CompletionStep[];
  };
  catalog: {
    code: string;
    category: string;
    title: string;
    description: string;
    coins: number;
    xp: number;
    claimed: boolean;
  }[];
  cosmetics: {
    code: string;
    itemType: string;
    name: string;
    description: string;
    coinCost: number;
    owned: boolean;
    equipped: boolean;
  }[];
  history: {
    id: string;
    txType: string;
    rewardCode: string;
    coinsDelta: number;
    xpDelta: number;
    balanceAfter: number;
    note: string;
    createdAt: string;
  }[];
  achievements: {
    badgeCode: string;
    title: string;
    unlockedAt: string;
  }[];
  reminders: {
    completed_once: boolean;
    reminders_sent: number;
    dismissed: boolean;
    disabled: boolean;
    timezone: string;
    quiet_start_hour: number;
    quiet_end_hour: number;
  };
};

export default function RewardsPage() {
  const data = useData<RewardSummary>("/rewards/me");
  const a = useAction();
  const [confirmItem, setConfirmItem] = useState<string | null>(null);
  const [tz, setTz] = useState("");
  const [quietStart, setQuietStart] = useState<string>("");
  const [quietEnd, setQuietEnd] = useState<string>("");

  return (
    <>
      <Heading title="Rewards & Coins" kicker="Profile progress & non-monetary perks">
        <div className="row">
          <Link href="/profile?tab=EDIT" className="btn secondary">
            Edit profile
          </Link>
          <Link href="/standings" className="btn">
            Competitive rankings
          </Link>
        </div>
      </Heading>
      <Feedback state={a} />
      <Result load={data}>
        {(r) => {
          const xpPct =
            r.nextLevelXp <= 0
              ? 100
              : Math.min(100, Math.round((r.xpTotal / r.nextLevelXp) * 100));
          const activeConfirm = r.cosmetics.find((c) => c.code === confirmItem);
          const rem = r.reminders;
          return (
            <div className="stack">
              <section className="card flow">
                <div className="between">
                  <div>
                    <small>PlayGrid Wallet</small>
                    <h2 className="pgCoinTick" style={{ marginTop: 4 }}>
                      <Icon name="medal" size={24} />
                      {r.coinBalance} PlayGrid Coins
                    </h2>
                  </div>
                  <div className="row">
                    <span className="rolePill">Level {r.level}</span>
                    {r.isSynthetic && <Status value="SIMULATED" />}
                  </div>
                </div>
                <div className="compact">
                  <div className="between">
                    <small>Experience Points (XP)</small>
                    <small>
                      <strong>
                        {r.xpTotal} / {r.nextLevelXp} XP
                      </strong>
                    </small>
                  </div>
                  <div
                    className="pgCompletionBar"
                    role="progressbar"
                    aria-valuenow={xpPct}
                    aria-valuemin={0}
                    aria-valuemax={100}
                    aria-label="XP progress to next level"
                  >
                    <div className="pgCompletionFill" style={{ width: `${xpPct}%` }} />
                  </div>
                </div>
                <small>
                  <Icon name="verify" size={14} /> {r.notice}
                </small>
              </section>

              <section className="card flow">
                <div className="between">
                  <div>
                    <h3>Profile completion ({r.completion.percentage}%)</h3>
                    <small>
                      {r.completion.completedSteps}/{r.completion.totalSteps} steps ·{" "}
                      {r.completion.coinsEarnedProfile} coins earned ·{" "}
                      {r.completion.coinsRemainingProfile} coins remaining (max 200 profile coins)
                    </small>
                  </div>
                  <div className="row">
                    {!r.completion.steps.find((s) => s.code === "PROFILE_PRIVACY_REVIEW")
                      ?.completed && (
                      <button
                        type="button"
                        className="btn secondary"
                        disabled={a.busy}
                        onClick={() =>
                          a.run(async () => {
                            await send("/rewards/profile-completion/review-privacy", {});
                            data.reload();
                            return "Privacy preferences reviewed (+10 coins if eligible).";
                          })
                        }
                      >
                        Review privacy (+10)
                      </button>
                    )}
                    <Link
                      href={
                        "/profile?tab=EDIT" +
                        (r.completion.nextActionCode
                          ? "&focus=" + encodeURIComponent(r.completion.nextActionCode)
                          : "")
                      }
                      className="btn lime"
                    >
                      Complete profile
                    </Link>
                  </div>
                </div>
                <div className="pgCompletionBar" role="progressbar" aria-valuenow={r.completion.percentage} aria-valuemin={0} aria-valuemax={100}>
                  <div
                    className="pgCompletionFill"
                    style={{ width: `${r.completion.percentage}%` }}
                  />
                </div>
                {r.completion.nextActionMessage && (
                  <small><strong>Next step:</strong> {r.completion.nextActionMessage}</small>
                )}
                <div className="pgStepGrid">
                  {r.completion.steps.map((s) => (
                    <Link
                      key={s.code}
                      href={`/profile?tab=EDIT&focus=${encodeURIComponent(s.fieldAnchor)}`}
                      className={`pgStepItem ${s.completed ? "is-done" : ""}`}
                    >
                      <span>
                        <strong>{s.label}</strong>
                        <small style={{ display: "block" }}>
                          {s.weight}% weight · +{s.coins} coins
                        </small>
                      </span>
                      <span>
                        {s.claimed ? (
                          <Icon name="check" size={16} />
                        ) : (
                          <small>{s.completed ? "Ready" : "Add"}</small>
                        )}
                      </span>
                    </Link>
                  ))}
                </div>
              </section>

              <section className="card flow">
                <div className="between">
                  <h3>Cosmetic personalization shop</h3>
                  <small>Purely visual profile items — zero gameplay or Elo effect</small>
                </div>
                {activeConfirm && (
                  <div className="item compact flow" role="dialog" aria-label="Confirm cosmetic unlock">
                    <div className="between">
                      <div>
                        <strong>Unlock {activeConfirm.name}?</strong>
                        <small style={{ display: "block" }}>
                          Spends {activeConfirm.coinCost} PlayGrid Coins (non-refundable). Balance after:{" "}
                          {Math.max(0, r.coinBalance - activeConfirm.coinCost)}.
                        </small>
                      </div>
                      <div className="row">
                        <button
                          type="button"
                          className="btn secondary"
                          onClick={() => setConfirmItem(null)}
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          className="btn lime"
                          disabled={a.busy || r.coinBalance < activeConfirm.coinCost}
                          onClick={() =>
                            a.run(async () => {
                              await send(`/rewards/cosmetics/${activeConfirm.code}/redeem`, {
                                idempotencyKey: `ui-redeem:${activeConfirm.code}:${Date.now()}`,
                              });
                              setConfirmItem(null);
                              data.reload();
                              return `${activeConfirm.name} unlocked and equipped.`;
                            })
                          }
                        >
                          Confirm unlock
                        </button>
                      </div>
                    </div>
                  </div>
                )}
                <div className="pgStepGrid">
                  {r.cosmetics.map((c) => {
                    const affordable = r.coinBalance >= c.coinCost;
                    return (
                      <article key={c.code} className="item compact flow">
                        <div>
                          <div className="between">
                            <strong>{c.name}</strong>
                            <small>{label(c.itemType)}</small>
                          </div>
                          <small style={{ display: "block", marginTop: 4 }}>
                            {c.description}
                          </small>
                        </div>
                        <div className="between">
                          <strong>{c.coinCost} coins</strong>
                          {c.owned ? (
                            <button
                              type="button"
                              className={c.equipped ? "btn secondary" : "btn lime"}
                              disabled={a.busy}
                              onClick={() =>
                                a.run(async () => {
                                  await send(
                                    `/rewards/cosmetics/${c.code}/equip`,
                                    { equipped: !c.equipped },
                                    "PUT",
                                  );
                                  data.reload();
                                  return c.equipped ? "Unequipped." : "Equipped.";
                                })
                              }
                            >
                              {c.equipped ? "Equipped" : "Equip"}
                            </button>
                          ) : (
                            <button
                              type="button"
                              className={affordable ? "btn lime" : "btn secondary"}
                              disabled={a.busy || !affordable}
                              title={
                                affordable
                                  ? "Unlock cosmetic item"
                                  : `Need ${c.coinCost - r.coinBalance} more coins`
                              }
                              onClick={() => setConfirmItem(c.code)}
                            >
                              {affordable
                                ? "Unlock"
                                : `Need ${c.coinCost - r.coinBalance}`}
                            </button>
                          )}
                        </div>
                      </article>
                    );
                  })}
                </div>
              </section>

              <div className="split">
                <section className="card flow">
                  <h3>Reward catalog</h3>
                  {r.catalog.map((item) => (
                    <div key={item.code} className="between item compact">
                      <div>
                        <strong>{item.title}</strong>
                        <small style={{ display: "block" }}>
                          {item.description}
                        </small>
                      </div>
                      <div className="row" style={{ gap: 6, flexShrink: 0 }}>
                        <small style={{ whiteSpace: "nowrap" }}>
                          +{item.coins}c{item.xp > 0 ? ` · +${item.xp} XP` : ""}
                        </small>
                        {item.claimed ? (
                          <span className="rolePill">Claimed</span>
                        ) : (
                          <Status value="OPEN" />
                        )}
                      </div>
                    </div>
                  ))}
                </section>

                <div className="stack">
                  <section className="card flow">
                    <h3>Achievements</h3>
                    {r.achievements.length > 0 ? (
                      <div className="row">
                        {r.achievements.map((ach) => (
                          <div key={ach.badgeCode} className="compact">
                            <RankEmblem tier="FAIR_PLAY" />
                            <small style={{ display: "block" }}>{ach.title}</small>
                          </div>
                        ))}
                      </div>
                    ) : (
                      <p className="muted">
                        Complete your profile or a verified match to unlock achievements.
                      </p>
                    )}
                  </section>

                  <section className="card flow">
                    <h3>Reminder preferences</h3>
                    <small>
                      Max 4 respectful reminders (24h, 3d, 7d, 14d). Sent so far:{" "}
                      <strong>{rem.reminders_sent}/4</strong>
                      {rem.completed_once ? " · Stopped after 100% completion." : ""}
                    </small>
                    <div className="row">
                      <button
                        type="button"
                        className="btn secondary"
                        disabled={a.busy}
                        onClick={() =>
                          a.run(async () => {
                            await send(
                              "/rewards/reminders/preferences",
                              { snoozeHours: 72 },
                              "PUT",
                            );
                            data.reload();
                            return "Reminders snoozed for 3 days.";
                          })
                        }
                      >
                        Remind me later (3d)
                      </button>
                      <button
                        type="button"
                        className="btn secondary"
                        disabled={a.busy}
                        onClick={() =>
                          a.run(async () => {
                            await send(
                              "/rewards/reminders/preferences",
                              { dismissed: !rem.dismissed },
                              "PUT",
                            );
                            data.reload();
                            return rem.dismissed
                              ? "Completion reminders restored."
                              : "Completion reminders dismissed.";
                          })
                        }
                      >
                        {rem.dismissed ? "Undismiss" : "Dismiss"}
                      </button>
                      <button
                        type="button"
                        className="btn secondary"
                        disabled={a.busy}
                        onClick={() =>
                          a.run(async () => {
                            await send(
                              "/rewards/reminders/preferences",
                              { disabled: !rem.disabled },
                              "PUT",
                            );
                            data.reload();
                            return rem.disabled
                              ? "Reminders enabled."
                              : "Automatic reminders disabled.";
                          })
                        }
                      >
                        {rem.disabled ? "Enable" : "Disable all"}
                      </button>
                    </div>
                    <form
                      className="flow"
                      onSubmit={(e) => {
                        e.preventDefault();
                        a.run(async () => {
                          await send(
                            "/rewards/reminders/preferences",
                            {
                              timezone: tz || rem.timezone,
                              quietStartHour:
                                quietStart !== "" ? Number(quietStart) : rem.quiet_start_hour,
                              quietEndHour:
                                quietEnd !== "" ? Number(quietEnd) : rem.quiet_end_hour,
                            },
                            "PUT",
                          );
                          data.reload();
                          return "Quiet hours and timezone saved.";
                        });
                      }}
                    >
                      <div className="two">
                        <label>
                          Timezone
                          <input
                            value={tz || rem.timezone}
                            onChange={(e) => setTz(e.target.value)}
                            placeholder="Asia/Kolkata"
                          />
                        </label>
                        <label>
                          Quiet hours (start / end)
                          <div className="row" style={{ gap: 6, flexWrap: "nowrap" }}>
                            <input
                              type="number"
                              min={0}
                              max={23}
                              style={{ minWidth: 0 }}
                              aria-label="Quiet start hour"
                              value={quietStart !== "" ? quietStart : String(rem.quiet_start_hour)}
                              onChange={(e) => setQuietStart(e.target.value)}
                            />
                            <input
                              type="number"
                              min={0}
                              max={23}
                              style={{ minWidth: 0 }}
                              aria-label="Quiet end hour"
                              value={quietEnd !== "" ? quietEnd : String(rem.quiet_end_hour)}
                              onChange={(e) => setQuietEnd(e.target.value)}
                            />
                          </div>
                        </label>
                      </div>
                      <button disabled={a.busy} className="btn secondary" style={{ width: "fit-content" }}>
                        Save quiet hours
                      </button>
                    </form>
                  </section>
                </div>
              </div>

              <section className="card flow">
                <h3>Reward ledger history</h3>
                {r.history.length > 0 ? (
                  r.history.map((tx) => (
                    <div key={tx.id} className="between item compact">
                      <span>
                        <strong>{label(tx.txType)}</strong> · {tx.note || label(tx.rewardCode)}
                        <small style={{ display: "block" }}>
                          {formatIst(tx.createdAt)} · Balance after: {tx.balanceAfter}
                        </small>
                      </span>
                      <strong>
                        {tx.coinsDelta >= 0 ? `+${tx.coinsDelta}` : tx.coinsDelta}c
                        {tx.xpDelta > 0 ? ` · +${tx.xpDelta} XP` : ""}
                      </strong>
                    </div>
                  ))
                ) : (
                  <p className="muted">No reward transactions recorded yet.</p>
                )}
              </section>
            </div>
          );
        }}
      </Result>
    </>
  );
}
