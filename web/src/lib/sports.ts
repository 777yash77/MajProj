export const games = {
  FOOTBALL: "⚽",
  CRICKET: "🏏",
  BASKETBALL: "🏀",
  VOLLEYBALL: "🏐",
  TENNIS: "🎾",
  BADMINTON: "🏸",
};
export const codes = Object.keys(games) as (keyof typeof games)[];
export const court = (s: string) => s === "TENNIS" || s === "BADMINTON";
export const goals = {
  HAVE: "I have a team",
  NEED: "I need a team",
  CREATE: "Create a new team",
  CASUAL: "Play casually",
  OPPONENT: "Find an opponent",
  PARTNER: "Find a doubles partner",
  COURT: "Book a court",
  FRIENDS: "Play with friends",
};
export type Choice = {
  code: keyof typeof games;
  experience?: string;
  position?: string;
  intent?: string;
  days?: number[];
  start?: string;
  end?: string;
  goal?: keyof typeof goals;
  mode?: string;
  radiusKm?: number;
  budgetPaise?: number;
  opponentGender?: string;
  discoverable?: boolean;
};
export type Preferences = {
  displayName: string;
  firstName: string;
  gender: string;
  birthDate: string;
  districtId: string;
  playArea: string;
  radiusKm: number;
  step: number;
  completed: boolean;
  revision: number;
  sports: Choice[];
};
export type District = {
  id: string;
  name: string;
  stateName: string;
  centerLat: number;
  centerLon: number;
};
export function route(s: Choice) {
  return (
    (court(s.code)
      ? s.goal === "COURT"
        ? "/discover"
        : "/courts"
      : s.goal === "CREATE"
        ? "/teams"
        : s.goal === "CASUAL"
          ? "/play"
          : "/find") +
    "?sport=" +
    s.code +
    (s.goal ? "&goal=" + s.goal : "")
  );
}
