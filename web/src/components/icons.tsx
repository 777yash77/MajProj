import React from "react";

/**
 * PlayGrid Custom Icon Library (68 optimized inline SVG icons on a unified 24×24 optical grid).
 * Consistent 1.85 stroke weight, round caps/joins, outline + active/filled variants.
 * Zero emoji replacements for navigation or domain controls.
 */
export const ICON_PATHS = {
  // --- Sports (10) ---
  FOOTBALL:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM12 7l5 4-2 5H9l-2-5zM12 7V2m5 9 4-2m-6 7 3 4M9 16l-3 4m1-9L3 9",
  CRICKET:
    "M3 16 14 5l5 5L8 21zM17 7l5-5m-7 16a3 3 0 1 1 6 0 3 3 0 0 1-6 0",
  VOLLEYBALL:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM12 12Q9 5 5 5m7 7q6 0 9-5m-9 5q-2 7-7 7m-3-5 6-5m9-9 1 10m-8 7 9 2",
  BASKETBALL:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM2 12h20M12 2v20M5 5q7 7 0 14M19 5q-7 7 0 14",
  HOCKEY:
    "M19 3 9 19a2 2 0 0 1-1.7 1H4a2 2 0 0 1-2-2v-.5c0-1 .8-1.5 1.8-1.5H7M15 20a2 2 0 1 0 4 0 2 2 0 1 0-4 0",
  BADMINTON:
    "M3 19q-2-4 3-6L9 3l5 1 6 6 1 5-10 3q-2 6-8 1Zm3-6 5 5M8 15l6-11m-4 13 10-7",
  TENNIS:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM3 8q10 2 13-5m-8 18q2-10 13-5",
  TABLE_TENNIS:
    "M15 4a6 6 0 1 0-8.5 8.5L3 16l5 5 3.5-3.5A6 6 0 0 0 15 4Zm5 16a2 2 0 1 0 0-4 2 2 0 0 0 0 4",
  INDIVIDUAL_SPORT:
    "M12 4a2.5 2.5 0 1 1 0 5 2.5 2.5 0 0 1 0-5ZM8 21l2-7-2-2 2-3h4l2 3-2 2 2 7M6 12l2-2m10 2-2-2",
  TEAM_SPORT:
    "M9 10a3 3 0 1 1 0-6 3 3 0 0 1 0 6Zm7 1a2.5 2.5 0 1 1 0-5 2.5 2.5 0 0 1 0 5ZM3 20v-1a5 5 0 0 1 10 0v1M15 15a4 4 0 0 1 6 3.5V20",

  // --- PlayGrid-Specific (26) ---
  findOpponent:
    "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14Zm5 12 4 4M8.5 11h5M11 8.5v5",
  challenge:
    "M5 19 19 5M14 5h5v5M5 5l6 6m2 2 6 6M5 14l4 4",
  contract:
    "M6 3h9l4 4v14H6zM15 3v4h4M9 11h7M9 15h5M9 19l1.5 1L13 18",
  negotiation:
    "M4 8h11m-3-3 3 3-3 3M20 16H9m3-3-3 3 3 3",
  contractAccepted:
    "M6 3h9l4 4v14H6zM15 3v4h4M9.5 14.5l2 2 4-4.5",
  matchCentre:
    "M12 2 4 6v6c0 5 3.4 9.5 8 10.5 4.6-1 8-5.5 8-10.5V6zM9 12h6M12 9v6",
  lineup:
    "M4 6h4v4H4zM10 6h10M10 8h6M4 14h4v4H4zM10 14h10M10 16h7",
  substitute:
    "M7 4v12l-3-3m3 3 3-3M17 20V8l3 3m-3-3-3 3",
  guest:
    "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM4 20a8 8 0 0 1 13-6.2M19 15v6m-3-3h6",
  gpsCheckIn:
    "M12 21s-7-6.2-7-11a7 7 0 0 1 14 0c0 4.8-7 11-7 11Zm0-13a2 2 0 1 0 0 4 2 2 0 0 0 0-4M4 21h16",
  verify: "M12 2 3 6v6q0 6 9 10 9-4 9-10V6zM8 12l3 3 5-6",
  matchReady:
    "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Zm-3.5 9 2.3 2.5 4.7-5",
  matchCompleted:
    "M5 4h14v5a7 7 0 0 1-14 0ZM9 16v4m6-4v4M7 20h10M9.5 9l1.8 1.8 3.2-3.6",
  resultConfirm:
    "M4 6h16v12H4zM8 12l2.5 2.5L16 9",
  dispute:
    "M12 3 2 20h20ZM12 9v5m0 3.2v.3",
  venueBooking:
    "M3 7h18v13H3zM3 11h18M7 3v4m10-4v4M8 15l2 2 4-4",
  availability:
    "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16Zm0 4v4l3 2",
  paymentAck:
    "M6 4h12M6 9h12M6 4h5a4 4 0 0 1 0 8H6l7 8",
  recruitment:
    "M4 11V8l10-4v16L4 16v-3m10-5c3 0 5 1.8 5 4s-2 4-5 4M7 16l1 4",
  playerAvail:
    "M12 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7ZM5 20a7 7 0 0 1 11-5.7M16.5 19l2 2 3.5-4",
  club:
    "M4 20V8l8-4 8 4v12M9 20v-5h6v5M9 10h2m2 0h2",
  captain:
    "M12 3 4 6.5v5.5c0 4.5 3.2 8.2 8 9.5 4.8-1.3 8-5 8-9.5V6.5Zm-2.5 8.5 1.5-4 1.5 4 3 .5-2.2 2 .6 3-2.9-1.6-2.9 1.6.6-3-2.2-2Z",
  sportsmanship:
    "M4 12l4-4 3 3 5-5 4 4M4 12l5 5 3-3 3 3 5-5",
  reliability:
    "M12 3a9 9 0 1 0 8.5 6M12 7v5l3 1.5M18 3l2 2 3-3",
  ranking:
    "M4 20V11h4v9Zm6 0V5h4v15Zm6 0v-6h4v6Z",
  friendly:
    "M12 20.5 4 12.6C1 9.5 2.5 4.5 6.8 4.5c2.2 0 3.7 1.2 5.2 2.9 1.5-1.7 3-2.9 5.2-2.9 4.3 0 5.8 5 2.8 8.1Z",

  // --- Social (15) ---
  home: "M3 10 12 3l9 7v11h-6v-7H9v7H3z",
  explore:
    "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Zm3.5 5.5-2.2 5.2-5.2 2.2 2.2-5.2Z",
  createPost:
    "M4 20h4l11-11-4-4L4 16v4Zm12-12 3-3m1 12v-5m-2.5 2.5h5",
  heart:
    "M12 21 3 12C-2 3 9 0 12 7 15 0 26 3 21 12Z",
  comment:
    "M4 5h16v11H9l-5 4ZM8 9.5h8m-8 3h5",
  reply:
    "M9 14 4 9l5-5M4 9h10a6 6 0 0 1 6 6v3",
  share:
    "M16 5l4 4-4 4M20 9H10a6 6 0 0 0-6 6v4",
  bookmark: "M6 3h12v18l-6-4-6 4z",
  follow:
    "M10 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM3 20a7 7 0 0 1 11-5.7M19 14v6m-3-3h6",
  message:
    "M3 4h18v13H9l-6 4ZM8 9h8m-8 4h5",
  mention:
    "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm4-4v1a2.5 2.5 0 0 0 5 0v-1a9 9 0 1 0-4 7.5",
  hashtag:
    "M5 9h14M4 15h14M10 3 8 21m8-18-2 18",
  gallery:
    "M3 6h14v12H3zM7 3h14v12M7 11a1 1 0 1 0 0-2 1 1 0 0 0 0 2Zm-4 5 4-4 3 3 3-3 4 4",
  bell: "M5 10a7 7 0 0 1 14 0v4l2 4H3l2-4ZM10 21h4",
  profileEdit:
    "M11 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM4 20a7 7 0 0 1 9-6.6M16 18l4-4 1.5 1.5-4 4H16Z",

  // --- Core UI Utility (17) ---
  pin: "M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0ZM15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
  arrow: "M4 12h16m-6-6 6 6-6 6",
  bolt: "M14 2 3 14h8l-1 8 11-13h-8z",
  moon: "M21 13A9 9 0 1 1 11 3a8 8 0 0 0 10 10Z",
  sun: "M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0M12 1v2m0 18v2M1 12h2m18 0h2M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2",
  menu: "M3 6h18M3 12h18M3 18h18",
  close: "M5 5l14 14M5 19 19 5",
  cup: "M6 3h12v6a6 6 0 0 1-12 0Zm0 2H2q0 7 5 7m11-7h4q0 7-5 7M12 15v6m-5 0h10",
  pitch:
    "M2 5h20v14H2zM12 5v14M2 9h3v6H2m20-6h-3v6h3M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
  calendar: "M4 5h16v16H4zM8 3v4m8-4v4M4 10h16M8 14h2m4 0h2M8 17h2",
  people:
    "M14 8a4 4 0 1 1-8 0 4 4 0 1 1 8 0M2 21v-2a8 8 0 0 1 16 0v2M17 5q5 3 0 6m2 4q3 1 3 5",
  alert: "M12 2 1 21h22ZM12 9v5m0 3v.5",
  camera: "M3 5h13v14H3zM16 10l6-4v12l-6-4",
  chat: "M3 4h18v13H9l-6 4ZM8 9h8m-8 4h5",
  down: "M6 9l6 6 6-6",
  image:
    "M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1Zm4 4a1.5 1.5 0 1 1 0 3 1.5 1.5 0 0 1 0-3Zm-3 8 5-5 4 4 3-3 4 4",
  settings:
    "M12 9a3 3 0 1 1 0 6 3 3 0 0 1 0-6Zm0-6 2 2 3-1 1 3 3 1-1 3 1 3-3 1-1 3-3-1-2 2-2-2-3 1-1-3-3-1 1-3-1-3 3-1 1-3 3 1Z",
  plus: "M12 5v14M5 12h14",
  edit: "M4 20h4L19 9l-4-4L4 16v4Zm9-13 4 4",
  users:
    "M16 11a3 3 0 1 0-6 0 3 3 0 0 0 6 0ZM5 20a6 6 0 0 1 12 0M19 8a2 2 0 1 1 0 4m2 8a4 4 0 0 0-3-4",
  medal:
    "M4 2h5l3 6 3-6h5l-5 8m-6 0L4 2m14 13a6 6 0 1 1-12 0 6 6 0 1 1 12 0Z",
  search: "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14Zm5 12 4 4",
  check: "M5 12.5l4.5 4.5L19 7.5",
  clock: "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Zm0 5v4l3 2",
  copy: "M8 8h11v12H8zM5 16H4V4h12v1",
} as const;

export type IconName = keyof typeof ICON_PATHS;

export function Icon({
  name,
  size = 19,
  filled = false,
  className,
}: {
  name: IconName;
  size?: number;
  filled?: boolean;
  className?: string;
}) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill={filled ? "currentColor" : "none"}
      stroke="currentColor"
      strokeWidth="1.85"
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
      aria-hidden
    >
      <path d={ICON_PATHS[name]} />
    </svg>
  );
}

const RANK_STYLE: Record<string, { label: string; bg: string; rim: string; mark: string }> = {
  BRONZE: { label: "Bronze", bg: "#8c5a3c", rim: "#d5a27e", mark: "I" },
  SILVER: { label: "Silver", bg: "#5d6b7a", rim: "#c4d0db", mark: "II" },
  GOLD: { label: "Gold", bg: "#9d7417", rim: "#f0cc66", mark: "III" },
  PLATINUM: { label: "Platinum", bg: "#26646e", rim: "#88dce6", mark: "IV" },
  DIAMOND: { label: "Diamond", bg: "#284c8f", rim: "#96c2ff", mark: "V" },
  RELIABLE_OPPONENT: { label: "Reliable", bg: "#28613a", rim: "#8be09f", mark: "✓" },
  FAIR_PLAY: { label: "Fair Play", bg: "#1f5a5a", rim: "#7ee0dc", mark: "★" },
  RISING_TEAM: { label: "Rising", bg: "#6c4814", rim: "#c5f542", mark: "↗" },
  COMMUNITY_CONTRIBUTOR: { label: "Community", bg: "#4a3f78", rim: "#c6bbfa", mark: "+" },
  MOST_ACTIVE: { label: "Active", bg: "#7a3030", rim: "#f7a8a8", mark: "⚡" },
};

/** Restrained geometric vector rank & achievement emblems (zero gaudy gradients). */
export function RankEmblem({
  tier,
  size = 28,
}: {
  tier: string;
  size?: number;
}) {
  const key = tier.toUpperCase();
  const s = RANK_STYLE[key] || RANK_STYLE.BRONZE;
  return (
    <span className="rankChip" title={s.label}>
      <svg width={size} height={size} viewBox="0 0 32 32" aria-hidden>
        <path
          d="M16 2 28 7.5v8.8C28 22.8 22.8 28 16 30 9.2 28 4 22.8 4 16.3V7.5Z"
          fill={s.bg}
          stroke={s.rim}
          strokeWidth="2.2"
        />
        <text
          x="16"
          y="20.5"
          textAnchor="middle"
          fontSize="12"
          fontWeight="800"
          fill="#fff"
          fontFamily="Manrope, system-ui, sans-serif"
        >
          {s.mark}
        </text>
      </svg>
      <span>{s.label}</span>
    </span>
  );
}
