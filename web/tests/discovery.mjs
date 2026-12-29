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
const first = await call(a, "/me/preferences");
assert.equal(first.completed, false);
await call(
  a,
  "/me/preferences",
  { ...first, birthDate: "2020-01-01", step: 2 },
  "PUT",
  400,
);
const resume = await call(
  a,
  "/me/preferences",
  { ...first, birthDate: "1999-01-01", step: 2 },
  "PUT",
);
assert.equal((await call(a, "/me/preferences")).step, 2);
async function setup(u, gender, opponentGender) {
  const settings = await call(u, "/me/preferences");
  return call(
    u,
    "/me/preferences",
    {
      ...settings,
      gender,
      step: 3,
      completed: true,
      birthDate: "1999-01-01",
      sports: [
        {
          code: "BADMINTON",
          mode: "SINGLES",
          goal: "OPPONENT",
          days: [1, 2],
          start: "10:00",
          end: "12:00",
          discoverable: true,
          opponentGender,
        },
        { code: "FOOTBALL", goal: "NEED", position: "Defender" },
      ],
    },
    "PUT",
  );
}
const saved = await setup(a, "MALE", "FEMALE");
await setup(b, "FEMALE", "ANY");
await setup(c, "PRIVATE", "ANY");
await call(a, "/me/preferences", resume, "PUT", 409);
assert.equal((await call(a, "/me/preferences")).sports.length, 2);
assert.equal(
  (await call(a, "/me/preferences", { ...saved, radiusKm: 50 }, "PUT"))
    .radiusKm,
  50,
);
await call(
  a,
  "/me/preferences",
  {
    ...(await call(a, "/me/preferences")),
    step: 1,
    completed: false,
    sports: [],
  },
  "PUT",
  400,
);
const players = await call(a, "/courts/players?sport=BADMINTON");
assert(
  players.some((p) => p.userId === b.user.userId) &&
    !players.some((p) => p.userId === c.user.userId),
);
assert(!JSON.stringify(players).includes("gender"));
assert(!("birthDate" in (await call(null, "/players/" + a.user.userId))));
console.log(
  "Registration, age, resume, sports, privacy and gender filters passed",
);
const formats = await call(null, "/sports/formats"),
  format = (code) => formats.find((f) => f.code === code).id;
const time = (ms) => new Date(Date.now() + ms).toISOString();
const game = await call(a, "/courts", {
  formatId: format("BADMINTON_SINGLES"),
  invitedId: b.user.userId,
  place: "Synthetic court",
  startAt: time(10000),
  endAt: time(3600000),
  totalPaise: 40101,
});
await call(c, "/courts/" + game.id + "/join?expectedJoined=1", {}, "POST", 403);
assert.equal(
  (await call(b, "/courts/" + game.id + "/join?expectedJoined=1", {})).status,
  "AGREED",
);
const doubles = await call(a, "/courts", {
  formatId: format("BADMINTON_DOUBLES"),
  partner: true,
  place: "Test doubles",
  startAt: time(7200000),
  endAt: time(10800000),
  totalPaise: 40001,
});
const join = "/courts/" + doubles.id + "/join?expectedJoined=";
await call(b, join + 1, {});
await call(c, join + 1, {}, "POST", 409);
await call(c, join + 2, {});
const cards = await call(b, "/courts");
assert.equal(cards.find((g) => g.id === doubles.id).side, "Home");
assert.equal(cards.find((g) => g.id === game.id).sharePaise, 20050);
console.log(
  "Doubles partnership, stale seat protection and exact split passed",
);
const found = await call(a, "/discovery/teams?sport=FOOTBALL&q=PG-T-2001");
assert(found.length);
const captain = await call(null, "/auth/login", {
  email: "captain.a@playgrid.local",
  password: process.env.PLAYGRID_DEMO_PASSWORD,
  clientType: "WEB",
});
const team = "/teams/" + found[0].id;
const inv = await call(a, team + "/applications", { message: "Test" });
await call(a, team + "/applications", {}, "POST", 409);
assert(
  (await call(captain, "/notifications")).some((n) => n.category === "TEAM"),
);
const response = "/teams/invitations/" + inv.id + "/respond";
await call(a, response, { accept: true }, "POST", 403);
await call(captain, response, { accept: true });
assert((await call(a, "/teams/mine")).some((t) => t.id === found[0].id));
console.log(
  "Team search, duplicate prevention, captain notification, role checks and approval passed",
);
await new Promise((r) => setTimeout(r, 10500));
for (const user of [a, b])
  await call(user, "/courts/" + game.id + "/attend", {});
for (const user of [a, b])
  await call(user, "/courts/" + game.id + "/scores", { home: 2, away: 1 });
assert((await call(a, "/courts/record"))[0].wins == 1);
assert((await call(b, "/courts/record"))[0].wins == 0);
console.log(
  "Direct invite, court agreement, attendance, consensus, individual stats passed",
);

const squad = () => ({
  name: "QA " + randomUUID().slice(0, 8),
  sportFormatId: formats.find((f) => f.teamBased).id,
  districtId: saved.districtId,
});
const { id } = await call(a, "/teams", squad());
await call(a, "/teams", squad());
await call(a, "/teams", squad(), "POST", 409);
for (let member = 2; member <= 12; member++) {
  const newPlayer = await register();
  const request = await call(a, "/teams/" + id + "/invitations", {
    userId: newPlayer.user.userId,
    proposedRole: "MEMBER",
  });
  const answer = await call(
    newPlayer,
    "/teams/invitations/" + request.id + "/respond",
    { accept: true },
    "POST",
    member === 12 ? 409 : 0,
  );
  if (member === 12) assert.equal(answer.code, "ROSTER_CAPACITY_REACHED");
}
assert.equal((await call(a, "/teams/" + id)).team.permanentMemberCount, 11);
console.log("Three permanent teams and Free plan roster boundary passed");
