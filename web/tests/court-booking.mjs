// Run only against an isolated, seeded development database.
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
const base = "http://127.0.0.1:8080/api/v1";
async function call(
  user,
  path,
  body,
  method = body ? "POST" : "GET",
  expect = 0,
) {
  const res = await fetch(base + path, {
    method,
    headers: {
      "Content-Type": "application/json",
      ...(user ? { Authorization: "Bearer " + user.accessToken } : {}),
    },
    body: JSON.stringify(body),
  });
  const json = await res.json();
  if (expect ? res.status !== expect : !res.ok)
    throw Error(path + " " + res.status + " " + JSON.stringify(json));
  return json;
}
const register = () =>
  call(null, "/auth/register", {
    displayName: "Test Player",
    adultConfirmed: true,
    email: randomUUID() + "@playgrid.local",
    password: randomUUID(),
    clientType: "WEB",
  });
const [a, b, c] = await Promise.all([register(), register(), register()]);

const owner = await call(null, "/auth/login", {
  email: "owner.cbe@playgrid.local",
  password: process.env.PLAYGRID_DEMO_PASSWORD,
  clientType: "WEB",
});
const formats = await call(null, "/sports/formats");
const format = formats.find((f) => f.code === "BADMINTON_SINGLES");
const venues = await call(owner, "/owner/venues");
const venue = venues.find((v) =>
  v.resources.some((r) => r.sportFormatIds.includes(format.id)),
);
assert(venue, "Development court needed");
const r = venue.resources.find((r) => r.sportFormatIds.includes(format.id));
const day = new Date(
  Date.now() + 86400000 * (2 + Math.floor(Math.random() * 210)),
)
  .toISOString()
  .slice(0, 10);
const startAt = day + "T12:30:00Z";
const q = await call(a, "/bookings/quotes", {
  resourceId: r.id,
  sportFormatId: format.id,
  startAt,
  endAt: new Date(
    Date.parse(startAt) + r.slotDurationMin * 60000,
  ).toISOString(),
});
const hold = await call(a, "/bookings/holds", {
  quoteId: q.id,
  bookingFlow: "DIRECT_PAYER",
  idempotencyKey: "hold-" + q.id,
});
const ledger = "/payments/bookings/" + hold.id;
const ob = (await call(a, ledger)).obligations[0];
await call(a, "/payments/obligations/" + ob.id + "/evidence", {
  claimedAmountPaise: ob.amountPaise,
  method: "UPI_EXTERNAL",
  externalReference: "TEST-" + randomUUID(),
  idempotencyKey: randomUUID(),
});
const claim = await call(a, ledger);
assert.equal(claim.venueAcknowledgedReceiptPaise, 0);
assert.equal(claim.pendingReview.length, 0);
const review = (await call(owner, ledger)).pendingReview[0];
assert(review);
const ack = "/payments/evidence/" + review.id + "/acknowledge";
await call(a, ack, { accept: true }, "POST", 403);
await call(owner, ack, { accept: true });
assert.equal(
  (await call(a, ledger)).venueAcknowledgedReceiptPaise,
  ob.amountPaise,
);
await call(owner, "/bookings/" + hold.id + "/confirm", {});
const invitation = { formatId: format.id, bookingId: hold.id, totalPaise: 1 };
await call(b, "/courts", invitation, "POST", 409);
const game = await call(a, "/courts", invitation);
const details = (await call(a, "/courts")).find((g) => g.id === game.id);
assert.equal(details.totalPaise, ob.amountPaise);
assert.equal(details.booked, true);
await call(a, "/courts/" + game.id + "/cancel", {});
assert.equal(
  (await call(a, "/bookings/" + hold.id)).bookingStatus,
  "CONFIRMED",
);
console.log(
  "Owner-only claim review, receipt, confirmation, server-priced terms and retained court passed",
);
await call(
  c,
  "/owner/venues/" + venue.id + "/monitoring/status",
  undefined,
  "GET",
  403,
);
console.log("Unassigned user denied camera status");

const photo = {
  body: "Test",
  audience: "DISTRICT",
  photo: "aW52YWxpZA==",
  photoDescription: "Invalid JPEG",
};
await call(c, "/posts", photo, "POST", 400);
const team = await call(a, "/teams", {
  name: "Media " + randomUUID().slice(0, 6),
  districtId: (await call(a, "/me/preferences")).districtId,
  sportFormatId: formats.find((f) => f.teamBased).id,
});
await call(c, "/posts", { ...photo, galleryTeamId: team.id }, "POST", 403);
const privatePost = await call(a, "/posts", {
  audience: "TEAM",
  teamId: team.id,
  body: "Squad only",
});
await call(a, "/posts/" + privatePost.id + "/comments", {
  body: "Private comment",
});
await call(b, "/posts/" + privatePost.id + "/comments", undefined, "GET", 403);
assert.equal(
  (await call(a, "/posts/" + privatePost.id + "/comments")).length,
  1,
);
const squad = await call(a, "/conversations", {
  kind: "TEAM_GROUP",
  teamAId: team.id,
});
const chat = "/conversations/" + squad.id + "/messages";
await call(a, chat, { body: "Check-in" });
assert.equal((await call(a, chat))[0].body, "Check-in");
await call(c, chat, undefined, "GET", 403);
console.log(
  "Invalid media, gallery permission, private post comments and squad messaging passed",
);
