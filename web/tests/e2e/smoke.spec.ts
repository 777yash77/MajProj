import { test, expect, Page } from "@playwright/test";
import { randomUUID } from "node:crypto";
async function login(page: Page, role: string) {
  await page.goto("/login");
  await page.locator("summary").click();
  await page.getByRole("button", { name: role, exact: true }).click();
  await page.locator("form").getByRole("button", { name: "Sign in" }).click();
}
test("Home, captain matchmaking, hold and owner review", async ({ page }) => {
  test.setTimeout(90000);
  await page.goto("/");
  await expect(page.getByRole("heading", { name: /Your city/i })).toBeVisible();
  await expect(
    page.getByText("Kovai Turf Arena", { exact: true }),
  ).toBeVisible();
  await login(page, "Captain A");
  await page.waitForURL("**/discover");
  await page.goto("/play");
  await page.getByRole("radio",{name:/Football/i}).first().click();
  await page.getByRole("button", { name: "Continue to schedule" }).click();
  const created=page.waitForResponse(r=>r.url().endsWith("/play-now/requests")&&r.request().method()==="POST");
  await page.getByRole("button", { name: "Save team request" }).click();
  expect((await created).ok()).toBeTruthy();
  await expect(page.locator(".pgSavedCard")).toBeVisible();
  await page.goto("/discover");
  await page.getByRole("link", { name: "Check availability" }).first().click();
  await page
    .getByLabel("Calendar date")
    .fill(
      new Date(Date.now() + (10 + Math.floor(Math.random() * 200)) * 86400000)
        .toISOString()
        .slice(0, 10),
    );
  await page.getByRole("button", { name: "Get quote" }).click();
  await page.getByRole("button", { name: "Hold this slot" }).click();
  await page.getByRole("link", { name: "Open bookings" }).click();
  const item = page
    .locator("section")
    .filter({ hasText: "Hold expires" })
    .first();
  await item.locator("summary").first().click();
  await item
    .getByLabel(/Direct UPI reference/)
    .fill("SYNTHETIC-" + randomUUID());
  await item.getByRole("button", { name: "Submit claim" }).click();
  await expect(page.getByText("Waiting for venue").first()).toBeVisible();
  await page.getByRole("button", { name: "Open menu" }).click();
  await page.getByRole("button", { name: "Sign out" }).click();
  await page.waitForURL("**/login");
  await login(page, "Owner CBE");
  await page.waitForURL("**/owner");
  await page.getByRole("button", { name: "Pending", exact: true }).click();
  await page.getByText("Payments & ledger").first().click();
  await expect(page.getByText(/Unverified ·/).first()).toBeVisible();
  await page.getByRole("link", { name: /Open VenueGuard/ }).click();
  await expect(page.getByText(/CAM-DEMO-01/).first()).toBeVisible();
  await page.getByText("Development simulator").click();
  const event = page.waitForResponse(r => r.url().endsWith("/simulate/event") && r.request().method() === "POST");
  await page
    .getByRole("button", { name: "Simulate after hours presence" })
    .click();
  const response = await event;
  expect(response.ok()).toBe(true);
  const observation = await response.json();
  expect(observation.accepted).toBe(true);
  expect(observation.duplicate).not.toBe(true);
  expect(observation.detectionEventId).toBeTruthy();
  await expect(page.getByText(/SIMULATED.*after-hours/i).first()).toBeVisible();
  await page.getByRole("button", { name: "Review evidence" }).first().click();
  await expect(page.getByAltText("Private incident evidence")).toHaveJSProperty(
    "complete",
    true,
  );
  await expect
    .poll(() =>
      page
        .getByAltText("Private incident evidence")
        .evaluate((el: HTMLImageElement) => el.naturalWidth),
    )
    .toBeGreaterThan(0);
});
test("Small-screen registration, interruption, multi-sport setup and theme", async ({
  page,
}) => {
  test.setTimeout(60000);
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto("/login");
  await page.getByRole("button", { name: "Register", exact: true }).click();
  await page.getByLabel("Display Name").fill("Anu Demo");
  await page.getByLabel("Email").fill(randomUUID() + "@playgrid.local");
  await page.getByLabel("Password").fill(randomUUID());
  await page.getByLabel(/I confirm/).check();
  const registration = page.waitForResponse(r => r.url().endsWith("/auth/register") && r.request().method() === "POST");
  await page.getByRole("button", { name: "Create Account" }).click();
  expect((await registration).ok()).toBe(true);
  await expect(page.getByText(/Welcome to PlayGrid, Anu!/i)).toBeVisible();
  await page.getByLabel(/Date of birth/).fill("2001-02-01");
  await page.getByRole("button", { name: "Continue" }).click();
  await expect(page.getByText("Choose one or more sports")).toBeVisible();
  await page.reload();
  await page.getByRole("button", { name: "Football" }).click();
  await page.getByRole("button", { name: "Badminton" }).click();
  await page.getByRole("button", { name: "Continue" }).click();
  await page.getByRole("button", { name: "I need a team" }).click();
  await page.getByRole("button", { name: "Find a doubles partner" }).click();
  await page.getByRole("button", { name: "Save preferences" }).click();
  await page.waitForURL("**/");
  await page.getByRole("tab", { name: "Badminton" }).click();
  await expect(page.getByRole("heading", { name: "Badminton players nearby" })).toBeVisible();
  await page.getByRole("button", { name: "Dark theme" }).click();
  await page.reload();
  await expect(page.locator("html")).toHaveAttribute("data-theme", "dark");
  await page.goto("/onboarding");
  await expect(
    page.getByRole("heading", { name: "Sport preferences" }),
  ).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(
    360,
  );
});

test("Public photo, captain gallery and removal", async ({ page }) => {
  test.setTimeout(90000);
  await login(page, "Captain A");
  await page.waitForURL("**/discover");
  await page.goto("/community");
  const text = "Fixture " + randomUUID();
  await page.getByRole("button",{name:"New post"}).click();
  await page.getByPlaceholder(/Share a highlight/).fill(text);
  await page.locator("input[type=file]").setInputFiles("public/pitch0.webp");
  await page.getByLabel("Photo description").fill("Floodlit football turf");
  const team = page.getByLabel("Team gallery");
  await expect(team.locator("option").nth(1)).toBeAttached();
  await team.selectOption({ index: 1 });
  const id = await team.inputValue();
  await page.getByRole("button", { name: /Publish to District/i }).click();
  const item = page.locator("article").filter({ hasText: text });
  const image = item.getByRole("img");
  await image.scrollIntoViewIfNeeded();
  await expect
    .poll(() => image.evaluate((el: HTMLImageElement) => el.naturalWidth))
    .toBeGreaterThan(0);
  const url = await image.getAttribute("src");
  await page.goto("/teams?id=" + id);
  await page.locator("summary").filter({hasText: /^Team gallery$/}).click();
  await page
    .getByRole("button", { name: /Enlarge photo/ })
    .first()
    .click();
  await expect(page.getByRole("dialog", { name: /Floodlit/ })).toBeVisible();
  await page.keyboard.press("Escape");
  await page.goto("/community");
  page.once("dialog", (dialog) => dialog.accept());
  await item.getByRole("button", { name: "Delete",exact:true }).click();
  await expect(page.getByText(text)).toHaveCount(0);
  await expect
    .poll(async () => (await page.request.get(url!)).status())
    .toBe(404);
});
