import { useId } from "react";

export type TierKey = "BRONZE" | "SILVER" | "GOLD" | "PLATINUM" | "DIAMOND";

export const TIER_ORDER: TierKey[] = [
  "BRONZE",
  "SILVER",
  "GOLD",
  "PLATINUM",
  "DIAMOND",
];

export const TIER_META: Record<
  TierKey,
  { label: string; title: string; num: string; summary: string }
> = {
  BRONZE: {
    label: "Bronze",
    title: "Vanguard",
    num: "I",
    summary: "Forged starter division",
  },
  SILVER: {
    label: "Silver",
    title: "Sentinel",
    num: "II",
    summary: "Tempered district contenders",
  },
  GOLD: {
    label: "Gold",
    title: "Champion",
    num: "III",
    summary: "Crowned competitive tier",
  },
  PLATINUM: {
    label: "Platinum",
    title: "Paragon",
    num: "IV",
    summary: "Elite astral challengers",
  },
  DIAMOND: {
    label: "Diamond",
    title: "Mythic",
    num: "V",
    summary: "Apex district legends",
  },
};

const PALETTES: Record<
  TierKey,
  {
    rimA: string;
    rimB: string;
    rimC: string;
    leftA: string;
    leftB: string;
    rightA: string;
    rightB: string;
    coreA: string;
    coreB: string;
    iconA: string;
    iconB: string;
    glow: string;
    gemA: string;
    gemB: string;
    spark: string;
  }
> = {
  BRONZE: {
    rimA: "#f2ba88",
    rimB: "#a85c2d",
    rimC: "#5c2b12",
    leftA: "#d88d55",
    leftB: "#8f4a22",
    rightA: "#7b3d1a",
    rightB: "#421e0c",
    coreA: "#3b1b0c",
    coreB: "#1c0b04",
    iconA: "#ffcf9f",
    iconB: "#b86431",
    glow: "rgba(217, 130, 68, 0.42)",
    gemA: "#ffd6a8",
    gemB: "#c96f32",
    spark: "#ffe0bd",
  },
  SILVER: {
    rimA: "#f4f9ff",
    rimB: "#9bb0c4",
    rimC: "#455666",
    leftA: "#e3edf7",
    leftB: "#8ca2b8",
    rightA: "#6e8398",
    rightB: "#344454",
    coreA: "#22303e",
    coreB: "#101822",
    iconA: "#ffffff",
    iconB: "#a9bfd4",
    glow: "rgba(182, 208, 232, 0.50)",
    gemA: "#ffffff",
    gemB: "#88c2ff",
    spark: "#f0f7ff",
  },
  GOLD: {
    rimA: "#fff5b8",
    rimB: "#e8a81e",
    rimC: "#7c4704",
    leftA: "#ffdf6b",
    leftB: "#c9850d",
    rightA: "#a36306",
    rightB: "#5a3102",
    coreA: "#321f06",
    coreB: "#160d02",
    iconA: "#fff7c4",
    iconB: "#e59d14",
    glow: "rgba(255, 198, 48, 0.62)",
    gemA: "#fff3b0",
    gemB: "#ff6b00",
    spark: "#fff8c9",
  },
  PLATINUM: {
    rimA: "#e6ffff",
    rimB: "#4ccad4",
    rimC: "#0f4e5c",
    leftA: "#c3fbff",
    leftB: "#2fa1b0",
    rightA: "#1b6f7e",
    rightB: "#0b3642",
    coreA: "#0c2b35",
    coreB: "#05141a",
    iconA: "#efffff",
    iconB: "#45d9e0",
    glow: "rgba(74, 232, 235, 0.64)",
    gemA: "#eaffff",
    gemB: "#00e5ff",
    spark: "#d6ffff",
  },
  DIAMOND: {
    rimA: "#f0f8ff",
    rimB: "#5d9bff",
    rimC: "#4e2ac2",
    leftA: "#cfeaff",
    leftB: "#3b7ef7",
    rightA: "#5842e8",
    rightB: "#1b1d63",
    coreA: "#101a47",
    coreB: "#080b26",
    iconA: "#f2fbff",
    iconB: "#76d7ff",
    glow: "rgba(110, 168, 255, 0.78)",
    gemA: "#ffffff",
    gemB: "#9b5cff",
    spark: "#ffffff",
  },
};

export function normalizeTier(raw: string): TierKey {
  const up = (raw || "BRONZE").toUpperCase();
  if (up === "SILVER" || up === "GOLD" || up === "PLATINUM" || up === "DIAMOND") {
    return up;
  }
  return "BRONZE";
}

// Three forged layers per silhouette. Geometry matches the Flutter painter.
const cuts: Record<TierKey,string[]> = {
  "BRONZE": [
    "32,4 54,12 52,35 32,53 12,35 10,12",
    "15,16 32,10 49,16 47,32 32,46 17,32",
    "20,20 32,26 44,20 44,28 32,37 20,28"
  ],
  "SILVER": [
    "2,12 21,14 32,2 43,14 62,12 53,30 45,32 45,40 32,53 19,40 19,32 11,30",
    "11,19 24,21 32,10 40,21 53,19 42,29 39,39 32,46 25,39 22,29",
    "32,17 41,27 32,39 23,27"
  ],
  "GOLD": [
    "32,1 41,6 52,8 54,18 60,28 54,38 52,48 42,50 32,55 22,50 12,48 10,38 4,28 10,18 12,8 23,6",
    "32,7 48,13 54,28 48,43 32,49 16,43 10,28 16,13",
    "17,20 26,26 32,15 38,26 47,20 42,37 22,37"
  ],
  "PLATINUM": [
    "32,1 43,14 59,6 54,23 62,30 48,37 49,50 38,46 32,55 26,46 15,50 16,37 2,30 10,23 5,6 21,14",
    "32,9 41,21 51,16 46,28 53,30 42,34 40,42 32,47 24,42 22,34 11,30 18,28 13,16 23,21",
    "32,15 35,25 44,28 35,31 32,41 29,31 20,28 29,25"
  ],
  "DIAMOND": [
    "1,19 13,4 26,7 32,1 38,7 51,4 63,19 55,35 47,35 32,55 17,35 9,35",
    "7,20 16,11 25,14 32,8 39,14 48,11 57,20 50,29 45,28 32,48 19,28 14,29",
    "15,21 23,15 32,19 41,15 49,21 32,42"
  ]
};
export function TierCrestSvg({tier,size=32}:{tier:string;size?:number}) {
  const key=normalizeTier(tier), p=PALETTES[key], uid="forge"+useId().replace(/[^a-zA-Z0-9]/g,"");
  const [rim,inlay,mark]=cuts[key];
  const metal="url(#"+uid+")";
  return <svg role="img" aria-label={TIER_META[key].label} width={size*8/7} height={size} viewBox="0 0 64 56" className="arenaMedal">
    <defs><linearGradient id={uid} x1="18%" y1="0%" x2="70%" y2="100%">
      <stop stopColor={p.rimA}/><stop offset=".33" stopColor={p.rimB}/>
      <stop offset=".47" stopColor="white"/><stop offset=".55" stopColor={p.rimB}/><stop offset="1" stopColor={p.rimC}/>
    </linearGradient></defs>
    <polygon points={rim} fill={metal} stroke="#292238" strokeWidth="1.6" strokeLinejoin="round"/>
    <polygon points={inlay} fill={p.coreB} stroke={p.rimC}/>
    <polygon points={mark} fill={metal}/>
    <path d="M32 10V44L18 26Z" fill="white" opacity=".17"/>
    {key==="DIAMOND" && <path d="M15 21H49M23 15L32 42 41 15M32 19V42" stroke={p.coreB} strokeWidth="1.5" fill="none"/>}
  </svg>
}

export function TierBadge({
  tier,
  size = 28,
  showTitle = false,
}: {
  tier: string;
  size?: number;
  showTitle?: boolean;
}) {
  const key = normalizeTier(tier);
  const meta = TIER_META[key];
  return (
    <span className={`tier pgTierPill is-${key.toLowerCase()}`} title={`${meta.label} · ${meta.title}`}>
      <TierCrestSvg tier={key} size={size} />
      <span className="pgTierText">
        <strong>{meta.label}</strong>
        {showTitle && <small>{meta.title}</small>}
      </span>
    </span>
  );
}
