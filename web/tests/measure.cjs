const { chromium } = require("@playwright/test");
(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  try {
    for (const width of [360, 1366])
      for (let i = 0; i < 3; i++) {
        const page = await browser.newPage({
          viewport: { width, height: 800 },
        });
        await page.addInitScript(() => {
          window.metrics = { cls: 0 };
          for (const type of ["largest-contentful-paint", "layout-shift"])
            new PerformanceObserver((l) => {
              for (const e of l.getEntries())
                if (e.entryType === "layout-shift") {
                  if (!e.hadRecentInput) metrics.cls += e.value;
                } else metrics.lcp = e.startTime;
            }).observe({ type, buffered: true });
        });
        await page.goto(
          process.env.PLAYGRID_WEB_URL || "http://localhost:3000",
        );
        await page.waitForTimeout(2200);
        console.log(
          width,
          await page.evaluate(() => ({
            ...metrics,
            overflow: document.documentElement.scrollWidth - innerWidth,
            transfer: performance
              .getEntriesByType("resource")
              .reduce((s, e) => s + e.transferSize, 0),
          })),
        );
        await page.close();
      }
  } finally {
    await browser.close();
  }
})();
