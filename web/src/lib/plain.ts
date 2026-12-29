/**
 * Plain-language copy mapper for PlayGrid.
 * Converts backend codes and enum names into clear, calm human English.
 */
const ERROR_MESSAGES: Record<string, string> = {
  SLOT_ALREADY_ALLOCATED: "This venue is already booked for that time.",
  VENUE_UNAVAILABLE: "This venue or court was closed after you requested a quote.",
  HOLD_EXPIRED: "Your 10-minute hold expired before confirmation. Pick a slot again.",
  QUOTE_EXPIRED: "This quote expired. Request a fresh price to continue.",
  MAX_TEAMS_REACHED: "You can be part of up to 3 permanent teams at once.",
  ROSTER_CAPACITY_REACHED: "This team's roster is full on its current plan.",
  CONTRACT_NOT_OPEN: "This agreement is no longer accepting opponents.",
  CONTRACT_EXPIRED: "This agreement has expired and can no longer be accepted.",
  STALE_VERSION: "Terms were updated. Review the latest version before accepting.",
  FIXTURE_TERMINAL: "This match is already completed or cancelled.",
  DISPUTE_ALREADY_OPEN: "A review is already open for this payment.",
  AMOUNT_EXCEEDS_BALANCE: "That amount is more than the remaining balance.",
  USERNAME_TAKEN: "That username is already in use. Try another.",
  TRANSFER_ADMIN_FIRST: "Transfer team admin ownership before leaving.",
  CONVERSATION_ACCESS_DENIED: "You no longer have access to this conversation.",
  NOT_FOUND: "This item is no longer available.",
  UNAUTHENTICATED: "Please sign in to continue.",
  FORBIDDEN: "You don't have permission to do that.",
  RATE_LIMITED: "Too many attempts right now. Please wait a moment and try again.",
};

const STATUS_LABELS: Record<string, string> = {
  OPEN: "Open",
  DRAFT: "Draft",
  NEGOTIATING: "Negotiating",
  AWAITING_ACCEPTANCE: "Waiting for acceptance",
  AWAITING_VENUE_CONFIRMATION: "Waiting for venue",
  CONFIRMED: "Confirmed",
  ACTIVE: "Active",
  COMPLETED: "Completed",
  CANCELLED: "Cancelled",
  EXPIRED: "Expired",
  DISPUTED: "Under review",
  CLAIMED: "Unverified claim",
  PARTIALLY_ACKNOWLEDGED: "Partially confirmed",
  ACKNOWLEDGED: "Confirmed",
  HOLD: "10m Hold",
  AWAITING_CONFIRMATION: "Waiting for venue",
  OPPONENT_CONFIRMED: "Opponent confirmed",
  LINEUPS_CONFIRMED: "Lineups ready",
  AWAITING_CHECK_IN: "Check-in open",
  READY_TO_START: "Ready to play",
  IN_PROGRESS: "Live",
  RESULT_PENDING: "Waiting for score",
  VERIFIED: "Verified",
  FOR_YOU: "For you",
  LATEST: "Latest",
  FOLLOWING: "Following",
  DISTRICT: "District",
  STATE: "State",
  NATIONAL: "National",
  SAVED: "Saved",
  CO_ADMIN: "Co-admin",
  FREE_AGENT: "Join alone",
  TEST_MANUAL_DIRECT: "Direct UPI",
};

export function plainError(raw: string, code?: string): string {
  if (code && ERROR_MESSAGES[code]) return ERROR_MESSAGES[code];
  const hit = Object.entries(ERROR_MESSAGES).find(([k]) => raw.includes(k));
  return hit ? hit[1] : raw;
}

export function plainStatus(text: string): string {
  if (!text) return "";
  const up = text.toUpperCase();
  if (STATUS_LABELS[up]) return STATUS_LABELS[up];
  return text
    .replaceAll("_", " ")
    .toLowerCase()
    .replace(/^./, (c) => c.toUpperCase());
}
