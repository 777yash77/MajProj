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

export function TierCrestSvg({
  tier,
  size = 32,
}: {
  tier: string;
  size?: number;
}) {
  const key = normalizeTier(tier);
  const p = PALETTES[key];
  const uid = useId().replace(/[:]/g, "");
  const w = Math.round(size * 1.12);

  return (
    <span
      className={`pgTierCrest is-${key.toLowerCase()}`}
      style={{ width: w, height: size }}
      aria-hidden
    >
      <span className="pgTierAura" />
      <svg
        width={w}
        height={size}
        viewBox="0 0 64 56"
        className="pgTierSvg"
        focusable="false"
      >
        <defs>
          <linearGradient id={`${uid}-rim`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor={p.rimA} />
            <stop offset="52%" stopColor={p.rimB} />
            <stop offset="100%" stopColor={p.rimC} />
          </linearGradient>
          <linearGradient id={`${uid}-left`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor={p.leftA} />
            <stop offset="100%" stopColor={p.leftB} />
          </linearGradient>
          <linearGradient id={`${uid}-right`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor={p.rightA} />
            <stop offset="100%" stopColor={p.rightB} />
          </linearGradient>
          <radialGradient id={`${uid}-core`} cx="50%" cy="32%" r="72%">
            <stop offset="0%" stopColor={p.coreA} />
            <stop offset="100%" stopColor={p.coreB} />
          </radialGradient>
          <linearGradient id={`${uid}-icon`} x1="50%" y1="0%" x2="50%" y2="100%">
            <stop offset="0%" stopColor={p.iconA} />
            <stop offset="100%" stopColor={p.iconB} />
          </linearGradient>
          <radialGradient id={`${uid}-gem`} cx="38%" cy="30%" r="70%">
            <stop offset="0%" stopColor={p.gemA} />
            <stop offset="100%" stopColor={p.gemB} />
          </radialGradient>
          <linearGradient id={`${uid}-sheen`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#fff" stopOpacity="0" />
            <stop offset="45%" stopColor="#fff" stopOpacity="0.68" />
            <stop offset="55%" stopColor="#fff" stopOpacity="0.85" />
            <stop offset="100%" stopColor="#fff" stopOpacity="0" />
          </linearGradient>
          <clipPath id={`${uid}-clip`}>
            <path d={shieldClipPath(key)} />
          </clipPath>
        </defs>

        {/* Escalating Outer Wings / Shoulder Flanges */}
        {key === "SILVER" && (
          <g>
            <path d="M13 18 3 13 8 27 16 30Z" fill={`url(#${uid}-left)`} stroke={p.rimC} strokeWidth="1.2" />
            <path d="M51 18 61 13 56 27 48 30Z" fill={`url(#${uid}-right)`} stroke={p.rimC} strokeWidth="1.2" />
          </g>
        )}
        {key === "GOLD" && (
          <g>
            <path d="M14 14 2 8 6 20 14 23Z" fill={`url(#${uid}-rim)`} stroke={p.rimC} strokeWidth="1.1" />
            <path d="M14 22 4 21 9 32 18 33Z" fill={`url(#${uid}-left)`} stroke={p.rimC} strokeWidth="1.1" />
            <path d="M50 14 62 8 58 20 50 23Z" fill={`url(#${uid}-rim)`} stroke={p.rimC} strokeWidth="1.1" />
            <path d="M50 22 60 21 55 32 46 33Z" fill={`url(#${uid}-right)`} stroke={p.rimC} strokeWidth="1.1" />
            {/* Crown spire */}
            <path d="M27 8 32 1 37 8Z" fill={`url(#${uid}-rim)`} stroke={p.rimC} strokeWidth="1" />
          </g>
        )}
        {key === "PLATINUM" && (
          <g>
            <path d="M14 12 1 5 6 19 15 22Z" fill={`url(#${uid}-rim)`} stroke={p.rimC} strokeWidth="1.1" />
            <path d="M13 20 3 23 11 35 19 34Z" fill={`url(#${uid}-left)`} stroke={p.rimC} strokeWidth="1.1" />
            <path d="M50 12 63 5 58 19 49 22Z" fill={`url(#${uid}-rim)`} stroke={p.rimC} strokeWidth="1.1" />
            <path d="M51 20 61 23 53 35 45 34Z" fill={`url(#${uid}-right)`} stroke={p.rimC} strokeWidth="1.1" />
            <path d="M24 9 32 1 40 9 32 6Z" fill={`url(#${uid}-rim)`} />
          </g>
        )}
        {key === "DIAMOND" && (
          <g className="pgTierWings">
            <path d="M16 11 1 3 5 16 14 19Z" fill={`url(#${uid}-left)`} stroke={p.rimA} strokeWidth="0.9" />
            <path d="M14 18 2 18 8 29 16 28Z" fill={`url(#${uid}-rim)`} stroke={p.rimC} strokeWidth="0.9" />
            <path d="M16 27 6 33 15 41 21 37Z" fill={`url(#${uid}-right)`} stroke={p.rimA} strokeWidth="0.7" />
            <path d="M48 11 63 3 59 16 50 19Z" fill={`url(#${uid}-right)`} stroke={p.rimA} strokeWidth="0.9" />
            <path d="M50 18 62 18 56 29 48 28Z" fill={`url(#${uid}-rim)`} stroke={p.rimC} strokeWidth="0.9" />
            <path d="M48 27 58 33 49 41 43 37Z" fill={`url(#${uid}-left)`} stroke={p.rimA} strokeWidth="0.7" />
            {/* Floating zenith crystal */}
            <path
              className="pgTierZenith"
              d="M32 0 36 5 32 10 28 5Z"
              fill={`url(#${uid}-gem)`}
              stroke="#ffffff"
              strokeWidth="0.9"
            />
          </g>
        )}

        {/* Main Sculpted Faceted Shield */}
        <path
          d={shieldClipPath(key)}
          fill={`url(#${uid}-rim)`}
          stroke={p.rimC}
          strokeWidth="1.6"
        />
        {/* 3D Left / Right Split Armor Bevels */}
        <path d="M32 7 14 13 17 37 32 50Z" fill={`url(#${uid}-left)`} opacity="0.92" />
        <path d="M32 7 50 13 47 37 32 50Z" fill={`url(#${uid}-right)`} opacity="0.95" />
        {/* Recessed Inner Core */}
        <path
          d="M32 12 45 16.5 42.5 35.5 32 45.5 21.5 35.5 19 16.5Z"
          fill={`url(#${uid}-core)`}
          stroke={`url(#${uid}-rim)`}
          strokeWidth="1.2"
        />

        {/* Tier-Specific Signature Inner Symbol */}
        {key === "BRONZE" && (
          <g>
            <path
              d="M22 25 32 19 42 25 40 30 32 25 24 30Z"
              fill={`url(#${uid}-icon)`}
              stroke={p.rimC}
              strokeWidth="0.8"
            />
            <path
              d="M25 33 32 29 39 33 32 39Z"
              fill={`url(#${uid}-icon)`}
              opacity="0.85"
            />
            {/* Forged rivets */}
            <circle cx="17" cy="18" r="1.4" fill={p.rimA} />
            <circle cx="47" cy="18" r="1.4" fill={p.rimA} />
          </g>
        )}
        {key === "SILVER" && (
          <g>
            <path
              d="M21 23 32 16 43 23 41 27.5 32 21.5 23 27.5Z"
              fill={`url(#${uid}-icon)`}
            />
            <path
              d="M23 30.5 32 24.5 41 30.5 32 40.5Z"
              fill={`url(#${uid}-icon)`}
              opacity="0.92"
            />
            <path d="M32 14 34 17 32 20 30 17Z" fill="#fff" opacity="0.85" />
          </g>
        )}
        {key === "GOLD" && (
          <g>
            {/* Sovereign 3-point Crown */}
            <path
              d="M21 22 26 26.5 32 16 38 26.5 43 22 40.5 33.5H23.5Z"
              fill={`url(#${uid}-icon)`}
              stroke={p.rimC}
              strokeWidth="0.9"
            />
            <rect x="24.5" y="35.2" width="15" height="2.4" rx="1.2" fill={`url(#${uid}-rim)`} />
            {/* Radiant Crown Gem */}
            <path d="M32 25.5 35 29.5 32 33 29 29.5Z" fill={`url(#${uid}-gem)`} stroke="#fff8d6" strokeWidth="0.6" />
          </g>
        )}
        {key === "PLATINUM" && (
          <g>
            {/* 8-Point Astral Star Prism */}
            <path
              d="M32 14 35.2 24.5 44.5 20.5 38 28.5 45.5 32.5 36.5 34 32 43 27.5 34 18.5 32.5 26 28.5 19.5 20.5 28.8 24.5Z"
              fill={`url(#${uid}-icon)`}
              stroke="#0a3a45"
              strokeWidth="0.7"
            />
            <path d="M32 23 36.5 29 32 35 27.5 29Z" fill={`url(#${uid}-gem)`} />
          </g>
        )}
        {key === "DIAMOND" && (
          <g>
            {/* Multi-faceted Apex Diamond Crystal */}
            <path
              d="M21 24 27 16.5H37L43 24 32 41.5Z"
              fill={`url(#${uid}-icon)`}
              stroke="#fff"
              strokeWidth="0.8"
            />
            <path d="M21 24H43L32 41.5Z" fill={`url(#${uid}-gem)`} opacity="0.55" />
            <path d="M27 16.5 32 24 37 16.5Z" fill="#ffffff" opacity="0.82" />
            <path d="M26 24 32 31.5 38 24Z" fill="#e2f7ff" opacity="0.9" />
            <path d="M32 24 32 41.5 43 24Z" fill="#4f46e5" opacity="0.32" />
          </g>
        )}

        {/* Clipped Diagonal Metallic Sheen Sweep */}
        <g clipPath={`url(#${uid}-clip)`}>
          <rect
            className="pgTierSheen"
            x="-24"
            y="-10"
            width="22"
            height="80"
            fill={`url(#${uid}-sheen)`}
            transform="skewX(-22)"
          />
        </g>

        {/* Crisp Sparkle Flares (Gold, Platinum, Diamond) */}
        {(key === "GOLD" || key === "PLATINUM" || key === "DIAMOND") && (
          <g className="pgTierSpark pgTierSparkA">
            <path
              d="M47 13 48.5 16.5 52 18 48.5 19.5 47 23 45.5 19.5 42 18 45.5 16.5Z"
              fill={p.spark}
            />
          </g>
        )}
        {(key === "PLATINUM" || key === "DIAMOND") && (
          <g className="pgTierSpark pgTierSparkB">
            <path
              d="M17 31 18.2 33.8 21 35 18.2 36.2 17 39 15.8 36.2 13 35 15.8 33.8Z"
              fill={p.spark}
            />
          </g>
        )}
      </svg>
    </span>
  );
}

function shieldClipPath(key: TierKey) {
  switch (key) {
    case "BRONZE":
      return "M32 6 50 12.5 47.5 36.5 32 50 16.5 36.5 14 12.5Z";
    case "SILVER":
      return "M32 5 51 12 48 37.5 32 51 16 37.5 13 12Z";
    default:
      return "M32 6 51.5 12.5 48.5 38 32 52 15.5 38 12.5 12.5Z";
  }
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
