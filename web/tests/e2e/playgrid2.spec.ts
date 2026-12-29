import { test, expect, Page } from "@playwright/test";
import { randomUUID } from "node:crypto";
async function captain(p: Page, name: string) {
  await p.goto("/login");
  await p.locator("summary").click();
  await p.getByRole("button", { name, exact: true }).click();
  await p.locator("form").getByRole("button", { name: "Sign in" }).click();
  await p.waitForURL("**/discover");
}
test("Official team chat delivers both ways without exposing actors", async ({
  page,
  browser,
  baseURL,
}) => {
  test.setTimeout(60000);
  const b = await browser.newPage({ baseURL });
  try {
    await captain(page, "Captain A");
    await captain(b, "Captain B");
    await page.goto("/messages");
    await b.goto("/messages");
    await expect(b.getByText("Connected", { exact: true })).toBeVisible();
    await page.getByRole("button", { name: /New conversation/ }).click();
    await page.getByLabel("Channel").selectOption("TEAM_OFFICIAL_DM");
    const recipient = page.getByLabel("Contact team");
    const team = recipient
      .locator("option")
      .filter({ hasText: "Pollachi Raiders" })
      .first();
    await expect(team).toBeAttached();
    await recipient.selectOption((await team.getAttribute("value")) as string);
    await page.getByText("Open conversation").click();
    await page.waitForURL("**/messages?id=*");
    await expect(page.locator(".conversation header")).toContainText("PG-T-2002");
    const text = "Training " + randomUUID();
    await page.getByPlaceholder("Write a message…").fill(text);
    await page.getByRole("button", { name: "Send", exact: true }).click();
    await expect(page.locator(".bubble").filter({ hasText: text })).toBeVisible();
    await expect(b.locator(".threadRow").filter({ hasText: text })).toBeVisible(
      { timeout: 12000 },
    );
    await b.locator(".threadRow").filter({ hasText: text }).first().click();
    await expect(b.locator(".bubble").filter({ hasText: text })).toContainText(
      "PG-T-2001",
    );
    const reply = "Confirmed " + randomUUID();
    await b.getByPlaceholder("Write a message…").fill(reply);
    await b.getByRole("button", { name: "Send", exact: true }).click();
    await expect(
      page.locator(".bubble").filter({ hasText: reply }),
    ).toContainText("PG-T-2002", { timeout: 10000 });
    await b.setViewportSize({ width: 360, height: 800 });
    await expect(b.getByText("← Inbox")).toBeVisible();
    expect(await b.evaluate(() => document.documentElement.scrollWidth)).toBe(
      360,
    );
  } finally {
    await b.close();
  }
});
test("Cricket, community actions and responsive screens", async ({ page }) => {
  test.setTimeout(90000);
  await captain(page, "Captain A");
  await page.goto("/play?sport=CRICKET");
  await expect(
    page
      .getByRole("combobox", { name: "Sport", exact: true })
      .locator("option:checked"),
  ).toHaveText("Cricket");
  await page.getByLabel("Players per side").fill("8");
  await page.goto("/community");
  const article = page.locator("article.story").first();
  await expect(article).toBeVisible();
  const like = article.getByRole("button", { name: /^Like / });
  const previous = await like.getAttribute("aria-pressed");
  await like.click();
  await expect(like).toHaveAttribute(
    "aria-pressed",
    previous === "true" ? "false" : "true",
  );
  await article.getByLabel("Bookmark").click();
  await article.getByRole("button", { name: /repl(y|ies)/ }).click();
  const msg = "Reply " + randomUUID();
  await article.getByLabel("Comment").fill(msg);
  await article
    .getByRole("button", { name: "Reply", exact: true })
    .first()
    .click();
  await expect(article.getByText(msg, { exact: false }).first()).toBeVisible();
  for (const width of [360, 768, 1366]) {
    await page.setViewportSize({ width, height: 800 });
    for (const path of [
      "/",
      "/community",
      "/messages",
      "/matches?id=new",
      "/teams",
      "/discover",
      "/play",
      "/profile",
      "/notifications",
      "/standings",
      "/bookings",
      "/challenges",
      "/courts",
    ]) {
      await page.goto(path);
      await page.waitForTimeout(220);
      expect
        .soft(
          await page.evaluate(() => document.documentElement.scrollWidth),
          path + " " + width,
        )
        .toBe(width);
      if (["/", "/community", "/messages", "/matches?id=new"].includes(path))
        await page.screenshot({
          path:
            "test-results/" +
            width +
            "-" +
            (path.slice(1).split("?")[0] || "home") +
            ".png",
        });
    }
  }
});

test("Feed pagination preserves an open discussion without duplicates", async ({ page }) => {
  test.setTimeout(60000);
  await captain(page, "Captain A");
  const feed = page.waitForResponse(r => r.url().includes("/api/v1/posts?") && r.request().method() === "GET");
  await page.goto("/community");
  const api = (await feed).url().split("?")[0];
  const headers = { Authorization: "Bearer " + await page.evaluate(() => sessionStorage.getItem("pg_access_token")) };
  const tag = "scroll-" + randomUUID();
  const ids: string[] = [];
  try {
    for (let i = 0; i < 23; i++) {
      const response = await page.request.post(api, {
        headers,
        data: { sportCode: "CRICKET", audience: "DISTRICT", body: "Synthetic " + tag + " " + i },
      });
      expect(response.ok()).toBeTruthy();
      ids.push((await response.json()).id);
    }
    await page.getByLabel("Search posts").fill(tag);
    const posts = page.locator("article.story").filter({hasText: tag});
    await expect(posts).toHaveCount(20);
    const replies = posts.nth(12).getByRole("button", { name: /repl(y|ies)/ });
    await replies.scrollIntoViewIfNeeded();
    await replies.click();
    const top = await page.evaluate(() => scrollY);
    await expect(replies).toHaveAttribute("aria-expanded", "true");
    await posts.nth(12).getByLabel("Bookmark").click();
    await expect(posts.nth(12).getByLabel("Bookmark")).toHaveAttribute("aria-pressed","true");
    expect(Math.abs((await page.evaluate(() => scrollY)) - top)).toBeLessThan(4);
    await posts.nth(19).scrollIntoViewIfNeeded();
    await expect(posts).toHaveCount(23);
    expect(new Set(await posts.evaluateAll(nodes => nodes.map(n => n.id))).size).toBe(23);
    await expect(replies).toHaveAttribute("aria-expanded", "true");
  } finally {
    for (const id of ids) await page.request.delete(api + "/" + id, { headers });
  }
});
