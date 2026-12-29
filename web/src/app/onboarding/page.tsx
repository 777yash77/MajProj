"use client";
import { useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { useAction, useData, send, paise, label } from "@/lib/data";
import {
  Preferences,
  District,
  Choice,
  codes,
  court,
  games,
  goals,
} from "@/lib/sports";
import { Feedback, Result, Icon } from "@/components/ui";
export default function Onboarding() {
  const preferences = useData<Preferences>("/me/preferences"),
    districts = useData<District[]>("/districts");
  return (
    <Result load={preferences}>
      {(p) => (
        <Result load={districts}>
          {(d) => <Wizard initial={p} districts={d} />}
        </Result>
      )}
    </Result>
  );
}
function Wizard({
  initial,
  districts,
}: {
  initial: Preferences;
  districts: District[];
}) {
  const [p, set] = useState({
      ...initial,
      step: initial.completed ? 1 : initial.step,
    }),
    a = useAction(),
    router = useRouter();
  const update = (patch: Partial<Preferences>) =>
    set((v) => ({ ...v, ...patch }));
  function save(step: number, finish = false) {
    a.run(async () => {
      const next = await send<Preferences>(
        "/me/preferences",
        { ...p, step, completed: initial.completed || finish },
        "PUT",
      );
      if (finish) {
        router.replace("/");
        return;
      }
      set(next);
      window.scrollTo(0, 0);
    });
  }
  const titles = [
    "",
    "Your player details",
    "What do you play?",
    "Make it yours",
  ];
  return (
    <div className="wizard stack">
      <div className="strip flow">
        {!initial.completed && !initial.revision && (
          <span className="kick">
            <Icon name="bolt" size={32} />
          </span>
        )}
        <h1>
          {initial.completed
            ? "Sport preferences"
            : initial.revision
              ? "Continue setup"
              : "Welcome to PlayGrid, " + initial.firstName + "!"}
        </h1>
        <p>
          Step {p.step} of 3 · {titles[p.step]}
        </p>
        <progress max={3} value={p.step} aria-label="Setup progress" />
      </div>
      <form
        className="card stack"
        onSubmit={(e) => {
          e.preventDefault();
          save(Math.min(p.step + 1, 3), p.step === 3);
        }}
      >
        <fieldset disabled={a.busy} className="flow" key={p.step}>
          {p.step === 1 ? (
            <>
              <div className="two">
                <label>
                  First name
                  <input
                    required
                    maxLength={80}
                    value={p.firstName}
                    onChange={(e) => update({ firstName: e.target.value })}
                  />
                </label>
                <label>
                  Display name
                  <input
                    required
                    maxLength={80}
                    value={p.displayName}
                    onChange={(e) => update({ displayName: e.target.value })}
                  />
                </label>
                <label>
                  Gender
                  <select
                    value={p.gender}
                    onChange={(e) => update({ gender: e.target.value })}
                  >
                    <option value="PRIVATE">Prefer not to say</option>
                    <option value="MALE">Male</option>
                    <option value="FEMALE">Female</option>
                    <option value="OTHER">Other</option>
                  </select>
                </label>
                <label>
                  Date of birth · 18+
                  <input
                    required
                    type="date"
                    value={p.birthDate || ""}
                    onChange={(e) => update({ birthDate: e.target.value })}
                  />
                </label>
                <label>
                  District and state
                  <select
                    required
                    value={p.districtId || ""}
                    onChange={(e) => update({ districtId: e.target.value })}
                  >
                    <option value="">Select district</option>
                    {districts.map((d) => (
                      <option key={d.id} value={d.id}>
                        {d.name}, {d.stateName}
                      </option>
                    ))}
                  </select>
                </label>
                <label>
                  Preferred playing area
                  <input
                    maxLength={120}
                    placeholder="Neighbourhood or park"
                    value={p.playArea || ""}
                    onChange={(e) => update({ playArea: e.target.value })}
                  />
                </label>
              </div>
              <small>
                Only your display name is public here. Distances use district
                centres. No background tracking.
              </small>
              <label>
                Travel radius · {p.radiusKm} km
                <input
                  type="range"
                  min={1}
                  max={100}
                  value={p.radiusKm}
                  onChange={(e) => update({ radiusKm: Number(e.target.value) })}
                />
              </label>
              <div className="segments">
                {[5, 10, 15, 25, 50].map((r) => (
                  <button
                    type="button"
                    key={r}
                    aria-pressed={p.radiusKm === r}
                    onClick={() => update({ radiusKm: r })}
                  >
                    {r} km
                  </button>
                ))}
              </div>
            </>
          ) : p.step === 2 ? (
            <>
              <h2>Choose one or more sports</h2>
              <div className="sportGrid">
                {codes.map((code) => {
                  const chosen = p.sports.some((s) => s.code === code);
                  return (
                    <button
                      key={code}
                      type="button"
                      aria-pressed={chosen}
                      onClick={() =>
                        update({
                          sports: chosen
                            ? p.sports.filter((s) => s.code !== code)
                            : [...p.sports, { code }],
                        })
                      }
                    >
                      <img alt="" src={"/"+code+".webp"} width="384" height="384"/>
                      {label(code)} {chosen ? "✓" : ""}
                    </button>
                  );
                })}
              </div>
            </>
          ) : (
            p.sports.map((s) => (
              <Sport
                key={s.code}
                sport={s}
                patch={(x) =>
                  update({
                    sports: p.sports.map((t) =>
                      t.code === s.code ? { ...t, ...x } : t,
                    ),
                  })
                }
              />
            ))
          )}
        </fieldset>
        <Feedback state={a} />
        <div className="between">
          {p.step > 1 ? (
            <button
              type="button"
              className="btn secondary"
              disabled={a.busy}
              onClick={() => update({ step: p.step - 1 })}
            >
              Back
            </button>
          ) : (
            <Link href="/" className="inline">
              {initial.completed ? "Cancel" : "Finish later"}
            </Link>
          )}
          <button
            disabled={a.busy || (p.step === 2 && !p.sports.length)}
            className="btn lime"
          >
            {a.busy
              ? "Saving…"
              : p.step === 3
                ? "Save preferences"
                : "Continue"}
            <Icon name="arrow" />
          </button>
        </div>
      </form>
    </div>
  );
}
function Sport({
  sport: s,
  patch,
}: {
  sport: Choice;
  patch: (p: Partial<Choice>) => void;
}) {
  const isCourt = court(s.code);
  function pick(
    title: string,
    key: "intent" | "experience" | "mode" | "opponentGender",
    values: string[],
  ) {
    return (
      <label>
        {title}
        <select
          value={s[key] || ""}
          onChange={(e) => patch({ [key]: e.target.value || null })}
        >
          <option value="">No preference</option>
          {values.map((v) => (
            <option key={v} value={v}>
              {label(v)}
            </option>
          ))}
        </select>
      </label>
    );
  }
  return (
    <section className="inset flow">
      <h2>
        {games[s.code]} {label(s.code)}
      </h2>
      <strong>
        {isCourt
          ? "How would you like to play?"
          : "Do you already have a team?"}
      </strong>
      <div className="segments">
        {(Object.keys(goals) as (keyof typeof goals)[])
          .filter(
            (k) =>
              isCourt ===
              ["OPPONENT", "PARTNER", "COURT", "FRIENDS"].includes(k),
          )
          .map((goal) => (
            <button
              key={goal}
              type="button"
              aria-pressed={s.goal === goal}
              onClick={() =>
                patch({
                  goal,
                  ...(goal === "PARTNER" ? { mode: "DOUBLES" } : {}),
                })
              }
            >
              {goals[goal]}
            </button>
          ))}
      </div>
      {isCourt && (
        <label className="row">
          <input
            type="checkbox"
            checked={!!s.discoverable}
            onChange={(e) => patch({ discoverable: e.target.checked })}
          />
          Let compatible players find me and invite me. Gender is optional and
          used only for matching.
        </label>
      )}
      <details>
        <summary>
          Experience, schedule {isCourt ? "and budget" : "and position"} ·
          Optional
        </summary>
        <div className="flow">
          <div className="two">
            {pick("Experience", "experience", [
              "BEGINNER",
              "INTERMEDIATE",
              "ADVANCED",
              "COMPETITIVE",
            ])}
            {pick("Style", "intent", ["FRIENDLY", "COMPETITIVE"])}
            {isCourt ? (
              <>
                {pick("Format", "mode", ["SINGLES", "DOUBLES"])}
                {pick("Preferred opponent gender", "opponentGender", [
                  "MALE",
                  "FEMALE",
                ])}
                <label>
                  Travel radius (km)
                  <input
                    type="number"
                    min={1}
                    max={200}
                    value={s.radiusKm ?? ""}
                    onChange={(e) =>
                      patch({
                        radiusKm: e.target.value
                          ? Number(e.target.value)
                          : undefined,
                      })
                    }
                  />
                </label>
                <label>
                  Budget per player (₹)
                  <input
                    type="number"
                    min={0}
                    step=".01"
                    defaultValue={
                      s.budgetPaise == null
                        ? ""
                        : String(s.budgetPaise).padStart(3, "0").slice(0, -2) +
                          "." +
                          String(s.budgetPaise).padStart(3, "0").slice(-2)
                    }
                    onChange={(e) =>
                      patch({
                        budgetPaise: e.target.value
                          ? paise(e.target.value)
                          : undefined,
                      })
                    }
                  />
                </label>
              </>
            ) : (
              <label>
                Preferred position
                <input
                  maxLength={80}
                  value={s.position || ""}
                  onChange={(e) => patch({ position: e.target.value })}
                />
              </label>
            )}
          </div>
          <div className="segments">
            {["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].map((d, i) => {
              const days = s.days || [],
                on = days.includes(i + 1);
              return (
                <button
                  key={d}
                  type="button"
                  aria-pressed={on}
                  onClick={() =>
                    patch({
                      days: on
                        ? days.filter((t) => t !== i + 1)
                        : [...days, i + 1],
                    })
                  }
                >
                  {d}
                </button>
              );
            })}
          </div>
          <div className="two">
            <label>
              From (IST)
              <input
                type="time"
                value={s.start || ""}
                onChange={(e) => patch({ start: e.target.value || undefined })}
              />
            </label>
            <label>
              To (IST)
              <input
                type="time"
                value={s.end || ""}
                onChange={(e) => patch({ end: e.target.value || undefined })}
              />
            </label>
          </div>
        </div>
      </details>
    </section>
  );
}
