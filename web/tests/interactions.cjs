const { chromium } = require("playwright");
const assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  try {
    const page = await browser.newPage({
      viewport: { width: 360, height: 800 },
      reducedMotion: "reduce",
    });
    const cdp = await page.context().newCDPSession(page);
    await cdp.send("Emulation.setCPUThrottlingRate", { rate: 4 });
    await page.addInitScript(() => {
      window.interactions = [];
      new PerformanceObserver((list) => {
        for (const event of list.getEntries())
          if (event.interactionId) window.interactions.push(event.duration);
      }).observe({ type: "event", durationThreshold: 16, buffered: true });
    });
    await page.goto("http://localhost:3000/");
    await page.getByText("Kovai Turf Arena", { exact: true }).waitFor();
    await page.keyboard.press("Tab");
    assert.equal(
      await page.evaluate(() => document.activeElement.getAttribute("href")),
      "#main",
    );
    const button = page.getByRole("button", { name: "Open menu" });
    const dialog = page.getByRole("dialog");
    const samples = [];
    for (let i = 0; i < 20; i++) {
      await button.focus();
      await page.keyboard.press("Enter");
      await dialog.waitFor();
      await page.keyboard.press("Escape");
      await dialog.waitFor({ state: "hidden" });
      assert(await button.evaluate((b) => b === document.activeElement));
      if (i === 4 || i === 19) {
        await cdp.send("HeapProfiler.collectGarbage");
        const { documents, nodes, jsEventListeners } = await cdp.send(
          "Memory.getDOMCounters",
        );
        samples.push({ documents, nodes, jsEventListeners });
      }
    }
    console.log("Menu cycles 5 and 20", samples);
    console.log(
      "Max sampled interaction event duration in ms",
      await page.evaluate(() => Math.max(...window.interactions)),
    );
    await page.addStyleTag({ content: "html {font-size: 125%}" });
    assert.equal(
      await page.evaluate(() => document.documentElement.scrollWidth),
      360,
    );
    await page.route("**/api/v1/venues**", (route) =>
      route.abort("internetdisconnected"),
    );
    await page.reload();
    await page
      .getByText(/Check your connection/)
      .first()
      .waitFor();
    await page.unrouteAll();
    await page.getByRole("button", { name: /retry/i }).first().click();
    await page.getByText("Kovai Turf Arena", { exact: true }).waitFor();
    console.log(
      "Keyboard, focus return, text resize and venue network recovery passed",
    );
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exit(1);
});
