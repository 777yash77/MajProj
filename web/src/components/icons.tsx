import React, { useId } from "react";
import { TierBadge } from "./TierEmblem";

/**
 * PlayGrid Custom Icon Library (68 precision SVG icons on a unified 24×24 optical grid).
 * Crisp balanced geometry, 1.8 stroke weight, round caps/joins, outline + filled states.
 */
export const ICON_PATHS = {
  // --- Sports (10) ---
  FOOTBALL:
    "M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 0 1 19 0ZM12 7.2l4.2 3-1.6 4.9H9.4L7.8 10.2ZM12 7.2V2.6m4.2 7.6 4.7-1.5m-6.3 6.4 2.9 4.4M9.4 15.1l-2.9 4.4m1.3-9.3L3.1 8.7",
  CRICKET:
    "M4 17.5 14.2 7.3l3.5 3.5L7.5 21 4 17.5ZM16 5.5l3.5-3.5 2.5 2.5-3.5 3.5M18 16.5a2.8 2.8 0 1 1-5.6 0 2.8 2.8 0 0 1 5.6 0ZM19.5 13.8l2-2",
  VOLLEYBALL:
    "M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 0 1 19 0ZM12 12c-1.8-4.2-4.8-7.4-7.6-8.4M12 12c4.5-1.1 7.9-3.6 9.3-6.2M12 12c-2.6 3.9-4.1 7.2-4.1 9.1M6.4 4.8c2.6 1.5 5 4.2 6.8 7.2M15.8 3.6c-.8 2.7-1.8 5.8-3.8 8.4M3.2 15.5c2.9-.7 6.3-1.9 8.8-3.5",
  BASKETBALL:
    "M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 0 1 19 0ZM2.5 12h19M12 2.5v19M5.3 5.3a10 10 0 0 1 0 13.4M18.7 5.3a10 10 0 0 0 0 13.4",
  HOCKEY:
    "M19.5 3 9.2 19.2a2.5 2.5 0 0 1-2.1 1.2H4.2a1.7 1.7 0 0 1 0-3.4h2.5M19 19a2.2 2.2 0 1 1-4.4 0 2.2 2.2 0 0 1 4.4 0Z",
  BADMINTON:
    "M4.5 19.5a2.8 2.8 0 0 1 0-4l1.8-1.8 4 4-1.8 1.8a2.8 2.8 0 0 1-4 0ZM6.3 13.7 10.6 3l3.6 1.3-5.8 11.5M10.3 17.7 21 13.4l-1.3-3.6-11.5 5.8M11 4.8l8.2 8.2",
  TENNIS:
    "M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 0 1 19 0ZM3.6 7.5a9.8 9.8 0 0 0 11.5-4.3M8.9 20.8a9.8 9.8 0 0 1 11.5-4.3",
  TABLE_TENNIS:
    "M14.5 4.2a6.2 6.2 0 1 0-8.8 8.8l-2.6 2.6a1.4 1.4 0 0 0 0 2l3.3 3.3a1.4 1.4 0 0 0 2 0l2.6-2.6a6.2 6.2 0 0 0 3.5-14.1ZM7.4 11.4l5.2-5.2M20 19a2 2 0 1 1-4 0 2 2 0 0 1 4 0Z",
  INDIVIDUAL_SPORT:
    "M14.5 5a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0ZM7.5 11.5l3-2h3l3 2M10.5 9.5 9 15l-2.5 5.5M13.5 9.5 15 15l2.5 5.5M9 15h6",
  TEAM_SPORT:
    "M11.5 7.5a3 3 0 1 1-6 0 3 3 0 0 1 6 0ZM19.5 8.5a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0ZM3 19.5v-1a4.8 4.8 0 0 1 9.6 0v1M15 14.2a4.3 4.3 0 0 1 6 3.9v1.4",

  // --- PlayGrid-Specific (26) ---
  findOpponent:
    "M17.5 11a6.5 6.5 0 1 1-13 0 6.5 6.5 0 0 1 13 0ZM15.7 15.7 20.5 20.5M8.5 11h5M11 8.5v5",
  challenge:
    "M5 19 19 5M14.5 5H19v4.5M5 5l5.2 5.2m3.6 3.6L19 19M5 14.5 9.5 19",
  contract:
    "M6.5 3h8l4 4v13a1 1 0 0 1-1 1h-11a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1ZM14.5 3v4.5H19M9 11h6.5M9 14.5h4.5M9 18l1.6 1.5L13.5 16.5",
  negotiation:
    "M4 8.5h12m-3-3 3 3-3 3M20 15.5H8m3-3-3 3 3 3",
  contractAccepted:
    "M6.5 3h8l4 4v13a1 1 0 0 1-1 1h-11a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1ZM14.5 3v4.5H19M9 14.5l2.2 2.2 4.3-4.7",
  matchCentre:
    "M12 2.5 4.2 6v5.8c0 4.9 3.3 9.1 7.8 10.2 4.5-1.1 7.8-5.3 7.8-10.2V6ZM9 12h6M12 9v6",
  lineup:
    "M4.2 5.8h3.6v3.6H4.2zM10.5 6.3h9.3M10.5 9.1h5.8M4.2 14.6h3.6v3.6H4.2zM10.5 15.1h9.3M10.5 17.9h6.8",
  substitute:
    "M7 4v12.5m0 0-3-3m3 3 3-3M17 20V7.5m0 0-3 3m3-3 3 3",
  guest:
    "M13 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM3.5 20a6.5 6.5 0 0 1 11-4.8M18.5 14.5v6m-3-3h6",
  gpsCheckIn:
    "M12 20.5s-6.5-5.6-6.5-10.2a6.5 6.5 0 0 1 13 0c0 4.6-6.5 10.2-6.5 10.2ZM14.3 10.2a2.3 2.3 0 1 1-4.6 0 2.3 2.3 0 0 1 4.6 0ZM4.5 21h15",
  verify:
    "M12 2.5 4 6v5.8c0 4.9 3.4 9.1 8 10.2 4.6-1.1 8-5.3 8-10.2V6ZM8.5 12.2l2.4 2.4 4.8-5.1",
  matchReady:
    "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM8.5 12.2l2.4 2.4 4.8-5.1",
  matchCompleted:
    "M6.5 4h11v4.5a5.5 5.5 0 1 1-11 0ZM6.5 6H4a2.5 2.5 0 0 0 2.5 2.5M17.5 6H20a2.5 2.5 0 0 1-2.5 2.5M12 14v5m-4 2h8",
  resultConfirm:
    "M4 5.5h16a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-11a1 1 0 0 1 1-1ZM8 12l2.6 2.6L16 9.2",
  dispute:
    "M12 3.2 2.4 19.6a1 1 0 0 0 .9 1.5h17.4a1 1 0 0 0 .9-1.5ZM12 9v4.8m0 3.2v.4",
  venueBooking:
    "M4 6.5h16a1 1 0 0 1 1 1v11.5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V7.5a1 1 0 0 1 1-1ZM3 10.8h18M7.5 3.5v3.5m9-3.5v3.5M8.5 15l2 2 4.5-4.5",
  availability:
    "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM12 7v5l3.2 2",
  paymentAck:
    "M6.5 4.5h11M6.5 9h11M6.5 4.5h4.8a4.2 4.2 0 0 1 0 8.4H6.5l7.2 7.1",
  recruitment:
    "M4.2 11.2V8.2l10.2-3.8v15.2L4.2 15.8v-4.6Zm10.2-4.6c2.6 0 4.6 1.7 4.6 4.4s-2 4.4-4.6 4.4M7.2 16.5l1.2 4",
  playerAvail:
    "M13 8a3.8 3.8 0 1 1-7.6 0 3.8 3.8 0 0 1 7.6 0ZM3.8 19.8a6.2 6.2 0 0 1 10.2-4.8M15.8 18.2l2 2 3.8-4",
  club:
    "M4 20V8.2l8-4 8 4V20M9.2 20v-4.8h5.6V20M9.2 10h2.1m1.4 0h2.1",
  captain:
    "M12 2.8 4 6.2v5.6c0 4.6 3.3 8.4 8 9.7 4.7-1.3 8-5.1 8-9.7V6.2ZM12 7.8l1.2 2.8 3 .3-2.3 2 .7 3L12 14.3 9.4 15.9l.7-3-2.3-2 3-.3Z",
  sportsmanship:
    "M3.5 12 7.8 7.7 11 11l5.2-5.2L20.5 10M3.5 12l5.1 5.1 2.9-2.9 3.1 3.1 5.9-5.9",
  reliability:
    "M20.5 9.8A9 9 0 1 0 12 21a9 9 0 0 0 8.5-6.2M12 7.2v4.8l3 1.6M17.2 3.8l2 2 3-3",
  ranking:
    "M4 20.5v-8.8h4v8.8Zm6 0V5h4v15.5Zm6 0v-6.2h4v6.2Z",
  friendly:
    "M12 20.2 4.3 12.6a4.9 4.9 0 0 1 6.9-7L12 6.4l.8-.8a4.9 4.9 0 0 1 6.9 7Z",

  // --- Social (15) ---
  home:
    "M3.5 10.5 12 3.5l8.5 7V19a1.5 1.5 0 0 1-1.5 1.5h-4.5v-6.2h-5v6.2H5A1.5 1.5 0 0 1 3.5 19Z",
  explore:
    "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM15.5 8.5l-2.3 5.2-5.2 2.3 2.3-5.2Z",
  createPost:
    "M4 20h4l10.8-10.8-4-4L4 16v4ZM13 7l4 4M18.5 14.5v5m-2.5-2.5h5",
  heart:
    "M12 20.3 4.4 12.7A4.9 4.9 0 0 1 11.3 5.8L12 6.5l.7-.7a4.9 4.9 0 0 1 6.9 6.9Z",
  comment:
    "M4 5h16a1.2 1.2 0 0 1 1.2 1.2v9.6A1.2 1.2 0 0 1 20 17H9l-5 3.6V6.2A1.2 1.2 0 0 1 5.2 5ZM8.5 9.8h7m-7 3.2h4.5",
  reply:
    "M9.2 14.5 4.2 9.5l5-5M4.2 9.5h10a5.8 5.8 0 0 1 5.8 5.8v3.2",
  share:
    "M15.5 5 20 9.5 15.5 14M20 9.5h-9.5A5.5 5.5 0 0 0 5 15v4",
  bookmark:
    "M6.5 3.5h11a1 1 0 0 1 1 1v16L12 16.3l-6.5 4.2v-16a1 1 0 0 1 1-1Z",
  follow:
    "M13 8a3.8 3.8 0 1 1-7.6 0 3.8 3.8 0 0 1 7.6 0ZM3.5 19.8a6.2 6.2 0 0 1 10.6-4.6M18.5 13.8v6m-3-3h6",
  message:
    "M4 4.8h16a1.2 1.2 0 0 1 1.2 1.2v9.8A1.2 1.2 0 0 1 20 17H8.8L4 20.5V6a1.2 1.2 0 0 1 1.2-1.2ZM8.5 9.6h7m-7 3.2h4.5",
  mention:
    "M15.8 12a3.8 3.8 0 1 1-7.6 0 3.8 3.8 0 0 1 7.6 0Zm0 0v1.2a2.4 2.4 0 0 0 4.8 0V12a8.6 8.6 0 1 0-3.8 7.2",
  hashtag:
    "M5 9.2h14M4 14.8h14M10 3.2 8 20.8m8-17.6-2 17.6",
  gallery:
    "M3.5 6.8h13a1 1 0 0 1 1 1v10.5a1 1 0 0 1-1 1h-13a1 1 0 0 1-1-1V7.8a1 1 0 0 1 1-1ZM7.2 4h12.3a1 1 0 0 1 1 1v10.5M7.2 11.4a1.2 1.2 0 1 1-2.4 0 1.2 1.2 0 0 1 2.4 0Zm-3.7 6 4.2-4 2.8 2.6 2.8-2.6 3.7 4",
  bell:
    "M6 10.2a6 6 0 1 1 12 0v4.2l2 3.1H4l2-3.1ZM10 20.2a2.1 2.1 0 0 0 4 0",
  profileEdit:
    "M13 7.8a3.8 3.8 0 1 1-7.6 0 3.8 3.8 0 0 1 7.6 0ZM3.5 19.6a6.2 6.2 0 0 1 8.5-5.7M15.2 18.2l4.2-4.2 1.8 1.8-4.2 4.2H15.2Z",

  // --- Core UI Utility (17) ---
  pin:
    "M19.5 10.2c0 5.6-7.5 10.8-7.5 10.8S4.5 15.8 4.5 10.2a7.5 7.5 0 1 1 15 0ZM14.6 10a2.6 2.6 0 1 1-5.2 0 2.6 2.6 0 0 1 5.2 0Z",
  arrow: "M4.5 12h15m-5.8-5.8 5.8 5.8-5.8 5.8",
  bolt: "M13.6 2.5 4 13.8h7.2L10 21.5 20 10.2h-7.2Z",
  moon: "M20.4 13.2A8.6 8.6 0 1 1 10.8 3.6a7.3 7.3 0 0 0 9.6 9.6Z",
  sun:
    "M16.2 12a4.2 4.2 0 1 1-8.4 0 4.2 4.2 0 0 1 8.4 0ZM12 2.2v2.2m0 15.2v2.2M2.2 12h2.2m15.2 0h2.2M5.1 5.1l1.6 1.6m10.6 10.6 1.6 1.6M5.1 18.9l1.6-1.6M17.3 6.7l1.6-1.6",
  menu: "M3.5 6.5h17M3.5 12h17M3.5 17.5h17",
  close: "M6 6l12 12M6 18 18 6",
  cup:
    "M6.5 3.5h11v5.2a5.5 5.5 0 0 1-11 0ZM6.5 5.5h-3a2.8 2.8 0 0 0 3 4.8M17.5 5.5h3a2.8 2.8 0 0 1-3 4.8M12 14.2V19m-4.2 2h8.4",
  pitch:
    "M3 5.5h18a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1v-11a1 1 0 0 1 1-1ZM12 5.5v13M2 9.2h3v5.6H2m20-5.6h-3v5.6h3M14.8 12a2.8 2.8 0 1 1-5.6 0 2.8 2.8 0 0 1 5.6 0Z",
  calendar:
    "M4 5.8h16a1 1 0 0 1 1 1v12.4a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6.8a1 1 0 0 1 1-1ZM3 10.2h18M7.8 3.2v3.6m8.4-3.6v3.6M8.2 14.2h2m3.6 0h2M8.2 17.2h2",
  people:
    "M12.8 8.2a3.6 3.6 0 1 1-7.2 0 3.6 3.6 0 0 1 7.2 0ZM2.5 20.2v-.8a6.7 6.7 0 0 1 13.4 0v.8M17.2 5.6a3 3 0 0 1 0 5.6M19.2 14.8a4.2 4.2 0 0 1 2.3 4.6v.8",
  alert:
    "M12 3.2 2.4 19.6a1 1 0 0 0 .9 1.5h17.4a1 1 0 0 0 .9-1.5ZM12 9v4.8m0 3.2v.4",
  camera:
    "M3.5 6.2h11a1.2 1.2 0 0 1 1.2 1.2v9.2a1.2 1.2 0 0 1-1.2 1.2h-11a1.2 1.2 0 0 1-1.2-1.2V7.4a1.2 1.2 0 0 1 1.2-1.2ZM15.7 10.2l5.8-3.4v10.4l-5.8-3.4",
  chat:
    "M4 4.8h16a1.2 1.2 0 0 1 1.2 1.2v9.8A1.2 1.2 0 0 1 20 17H8.8L4 20.5V6a1.2 1.2 0 0 1 1.2-1.2ZM8.5 9.6h7m-7 3.2h4.5",
  down: "M6.5 9.5 12 15l5.5-5.5",
  image:
    "M4.2 4.8h15.6a1.2 1.2 0 0 1 1.2 1.2v12a1.2 1.2 0 0 1-1.2 1.2H4.2A1.2 1.2 0 0 1 3 18V6a1.2 1.2 0 0 1 1.2-1.2ZM9.4 9.6a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0Zm-4.9 7.8 4.4-4.2 3.2 3 3-3 4.4 4.2",
  settings:
    "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Zm-3-8.5 1.5 2.2 2.6-.3.9 2.5 2.4 1.1-.8 2.5.8 2.5-2.4 1.1-.9 2.5-2.6-.3L12 20.5l-1.5-2.2-2.6.3-.9-2.5-2.4-1.1.8-2.5-.8-2.5L7 8.9l.9-2.5 2.6.3Z",
  plus: "M12 5v14M5 12h14",
  edit: "M4.2 19.8h3.8L19 8.8l-3.8-3.8L4.2 16v3.8ZM13.2 7l3.8 3.8",
  users:
    "M13.2 8.2a3.4 3.4 0 1 1-6.8 0 3.4 3.4 0 0 1 6.8 0ZM3.5 19.8a6.3 6.3 0 0 1 12.6 0M17.5 6.8a2.5 2.5 0 0 1 0 4.8M18.8 14.5a4.5 4.5 0 0 1 2.2 5.3",
  medal:
    "M5 3h4.6L12 8.2 14.4 3H19l-4.6 7.5M9.6 10.5 5 3M17.8 15.2a5.8 5.8 0 1 1-11.6 0 5.8 5.8 0 0 1 11.6 0Z",
  search:
    "M17.5 11a6.5 6.5 0 1 1-13 0 6.5 6.5 0 0 1 13 0ZM15.8 15.8l4.7 4.7",
  check: "M5 12.6l4.4 4.4L19 7.2",
  clock:
    "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM12 7v5.2l3.4 2",
  copy:
    "M9 8h10a1.5 1.5 0 0 1 1.5 1.5v10A1.5 1.5 0 0 1 19 21H9a1.5 1.5 0 0 1-1.5-1.5v-10A1.5 1.5 0 0 1 9 8ZM5 15.5H4.2A1.2 1.2 0 0 1 3 14.3V4.2A1.2 1.2 0 0 1 4.2 3h10.1a1.2 1.2 0 0 1 1.2 1.2V5",
  play: "M7.5 5.2v13.6L18.8 12Z",
  pause: "M7.5 5.5h3.2v13H7.5ZM13.3 5.5h3.2v13h-3.2Z",
  clips:
    "M4.5 6.2A2.2 2.2 0 0 1 6.7 4h10.6a2.2 2.2 0 0 1 2.2 2.2v11.6a2.2 2.2 0 0 1-2.2 2.2H6.7a2.2 2.2 0 0 1-2.2-2.2ZM4.5 9h15M8.8 4l2.4 5m3.6-5 2.4 5M10.4 12.2v5l4.4-2.5Z",
  chevronUp: "M6.5 14.5 12 9l5.5 5.5",
  crown:
    "M3.5 18.5 2.5 8l5.2 4.2L12 5.5l4.3 6.7L21.5 8l-1 10.5ZM4.5 20.5h15",
  shield:
    "M12 2.6 4.2 6v5.8c0 4.9 3.3 9.1 7.8 10.2 4.5-1.1 7.8-5.3 7.8-10.2V6Z",
  checkCircle:
    "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM8.5 12.2l2.4 2.4 4.8-5",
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
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      shapeRendering="geometricPrecision"
      className={className ? `pgIcon ${className}` : "pgIcon"}
      aria-hidden
    >
      <path d={ICON_PATHS[name]} />
    </svg>
  );
}

const ACHIEVEMENT_STYLE: Record<
  string,
  { label: string; a: string; b: string; rim: string; path: string }
> = {
  RELIABLE_OPPONENT: {
    label: "Reliable",
    a: "#34a063",
    b: "#14482a",
    rim: "#98f2ba",
    path: "M10.5 16.5 14 20l7.5-8",
  },
  FAIR_PLAY: {
    label: "Fair Play",
    a: "#2ea8a8",
    b: "#12424a",
    rim: "#8ff2ee",
    path: "M16 9.2l1.8 4 4.2.5-3.1 2.8.8 4.2-3.7-2.1-3.7 2.1.8-4.2-3.1-2.8 4.2-.5Z",
  },
  RISING_TEAM: {
    label: "Rising",
    a: "#84cc16",
    b: "#2a4f0a",
    rim: "#d9ff70",
    path: "M10 20 15.5 14.5l3 3L22.5 12M18 12h4.5v4.5",
  },
  COMMUNITY_CONTRIBUTOR: {
    label: "Community",
    a: "#7c65d6",
    b: "#2f235c",
    rim: "#d4c8ff",
    path: "M16 9.5v12M10 15.5h12",
  },
  MOST_ACTIVE: {
    label: "Active",
    a: "#e05848",
    b: "#5c1a16",
    rim: "#ffb8ad",
    path: "M17.2 8.5 11.2 16h4.6l-1 7 6.8-8h-4.6Z",
  },
};

/** Sculpted metallic rank & achievement emblems. */
export function RankEmblem({
  tier,
  size = 28,
}: {
  tier: string;
  size?: number;
}) {
  const uid = useId().replace(/[:]/g, "");
  const key = tier.toUpperCase();
  if (["BRONZE", "SILVER", "GOLD", "PLATINUM", "DIAMOND"].includes(key)) {
    return <TierBadge tier={key} size={size} />;
  }
  const s = ACHIEVEMENT_STYLE[key] || ACHIEVEMENT_STYLE.FAIR_PLAY;
  return (
    <span className="rankChip pgAchieveChip" title={s.label}>
      <svg
        width={size}
        height={size}
        viewBox="0 0 32 32"
        className="pgAchieveSvg"
        aria-hidden
      >
        <defs>
          <linearGradient id={`${uid}-bg`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor={s.a} />
            <stop offset="100%" stopColor={s.b} />
          </linearGradient>
        </defs>
        <path
          d="M16 2.5 27.5 7.5v8.8C27.5 22.8 22.5 27.8 16 29.8 9.5 27.8 4.5 22.8 4.5 16.3V7.5Z"
          fill={`url(#${uid}-bg)`}
          stroke={s.rim}
          strokeWidth="2"
        />
        <path
          d="M16 5.2 24.8 9v7.1c0 5-3.8 8.9-8.8 10.6-5-1.7-8.8-5.6-8.8-10.6V9Z"
          fill="none"
          stroke="#ffffff"
          strokeOpacity="0.24"
          strokeWidth="1"
        />
        <path
          d={s.path}
          fill="none"
          stroke="#ffffff"
          strokeWidth="2.1"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
      <span>{s.label}</span>
    </span>
  );
}
