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
    "7,9 23,4 41,4 57,9 57,20 51,24 51,38 32,53 13,38 13,24 7,20",
    "12,13 24,9 40,9 52,13 52,18 46,22 46,35 32,46 18,35 18,22 12,18",
    "16,14 48,14 42,21 36,21 36,32 32,39 28,32 28,21 22,21",
    "16,14 32,14 32,39 28,32 28,21 22,21",
    "21,26 25,29 25,36 21,33",
    "43,26 39,29 39,36 43,33"
  ],
  "SILVER": [
    "1,8 23,14 32,3 41,14 63,8 56,23 47,26 53,27 46,36 40,37 32,53 24,37 18,36 11,27 17,26 8,23",
    "9,15 25,20 32,10 39,20 55,15 52,20 40,25 45,29 36,34 32,44 28,34 19,29 24,25 12,20",
    "32,15 39,26 32,39 25,26",
    "32,15 32,39 25,26",
    "4,12 22,19 9,19",
    "60,12 42,19 55,19"
  ],
  "GOLD": [
    "3,10 17,18 20,6 27,14 32,1 37,14 44,6 47,18 61,10 52,38 47,46 32,53 17,46 12,38",
    "9,18 20,25 22,16 29,23 32,12 35,23 42,16 44,25 55,18 48,36 16,36",
    "16,25 25,30 32,21 39,30 48,25 45,34 19,34",
    "32,21 32,34 19,34 16,25 25,30",
    "16,39 48,39 43,44 32,49 21,44",
    "32,39 45,39 32,47"
  ],
  "PLATINUM": [
    "32,1 40,11 51,10 50,21 63,28 50,35 51,46 40,45 32,55 24,45 13,46 14,35 1,28 14,21 13,10 24,11",
    "32,7 39,16 46,15 45,23 55,28 45,33 46,41 39,40 32,49 25,40 18,41 19,33 9,28 19,23 18,15 25,16",
    "32,10 36,24 50,28 36,32 32,46 28,32 14,28 28,24",
    "32,10 32,28 14,28 28,24",
    "32,28 50,28 36,32 32,46",
    "32,23 37,28 32,33 27,28"
  ],
  "DIAMOND": [
    "1,12 16,17 12,4 25,10 32,1 39,10 52,4 48,17 63,12 57,31 48,34 52,37 43,44 38,44 32,55 26,44 21,44 12,37 16,34 7,31",
    "6,18 21,24 18,12 27,16 32,8 37,16 46,12 43,24 58,18 54,28 44,32 32,48 20,32 10,28",
    "13,25 23,16 41,16 51,25 32,45",
    "13,25 51,25 32,45",
    "14,25 24,25 32,44",
    "50,25 40,25 32,44",
    "24,25 32,17 40,25 32,43",
    "23,16 31,17 24,24",
    "41,16 33,17 40,24"
  ]
};
export function TierCrestSvg({tier,size=32}:{tier:string;size?:number}) {
  const key=normalizeTier(tier), p=PALETTES[key], uid="forge"+useId().replace(/[^a-zA-Z0-9]/g,"");
  const [rim,inlay,mark,...facets]=cuts[key];
  const metal="url(#"+uid+")";
  return <svg role="img" aria-label={TIER_META[key].label} width={size*8/7} height={size} viewBox="0 0 64 56" className="arenaMedal">
    <defs><linearGradient id={uid} x1="18%" y1="0%" x2="70%" y2="100%">
      <stop stopColor={p.rimA}/><stop offset=".33" stopColor={p.rimB}/>
      <stop offset=".47" stopColor="white"/><stop offset=".55" stopColor={p.rimB}/><stop offset="1" stopColor={p.rimC}/>
    </linearGradient></defs>
    <polygon points={rim} fill={metal} stroke="#161616" strokeWidth="1.6" strokeLinejoin="round"/>
    <polygon points={inlay} fill={p.coreB} stroke={p.rimC}/>
    <polygon points={mark} fill={metal}/>
    {facets.map((points,i)=><polygon key={i} points={points} fill={i===0?p.coreB:i%2?"white":p.rimA} opacity={i===0 ? 0.4 : 0.72} stroke={p.coreB} strokeWidth=".55"/>)}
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
