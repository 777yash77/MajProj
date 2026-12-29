const { chromium } = require("playwright"),
  path = require("path"),
  sharp = require("sharp"),
  dir = process.env.PG_OUTPUT || require("node:os").tmpdir(),
  axe = require("axe-core").source;
(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  const shots = [];
  for (const [acc, routes] of [
    ["", ["/", "/login"]],
    [
      "captain.a",
      [
        "/",
        "/play",
        "/discover",
        "/teams",
        "/profile",
        "/find",
        "/standings",
        "/matches",
        "/challenges",
        "/community",
        "/notifications",
        "/bookings",
        "/onboarding",
        "/courts",
      ],
    ],
    ["owner.cbe", ["/owner", "/owner/monitoring"]],
    ["admin", ["/admin"]],
  ]) {
    const ctx = await browser.newContext({reducedMotion:"reduce"});
    if(process.env.PG_DARK==="1")await ctx.addInitScript(()=>localStorage.setItem("pg-theme","dark"));
    if (acc) {
      const res = await ctx.request.post(
        "http://127.0.0.1:8080/api/v1/auth/login",
        {
          data: {
            email: acc + "@playgrid.local",
            password: process.env.PLAYGRID_DEMO_PASSWORD,
            clientType: "WEB",
          },
        },
      );
      const token = (await res.json()).accessToken;
      if (!token) throw Error("login");
      await ctx.addInitScript(
        (t) => sessionStorage.setItem("pg_access_token", t),
        token,
      );
    }
    const page = await ctx.newPage();
    page.on("pageerror", (e) => console.log("ERROR", e.message.slice(0, 150)));
    page.on("console", (m) => {
      if (m.type() === "error")
        console.log("console", page.url(), m.text().slice(0, 140));
    });
    page.on("response", (r) => {
      if (r.status() >= 400) console.log(r.status(), r.url().split("?")[0]);
    });
    for (const url of routes) {
      await page.setViewportSize({ width: 1440, height: 940 });
      await page.goto("http://localhost:3000" + url);
      await page.waitForTimeout(850);
      await page
        .waitForFunction(() => !document.querySelector(".skeleton"), null, {
          timeout: 6000,
        })
        .catch(() => {});
      await page.evaluate(() => document.fonts.ready);
      const name = (acc || "guest") + url.replaceAll("/", "_");
      for (const width of [1440, 360, 768]) {
        await page.setViewportSize({ width, height: 900 });
        await page.waitForTimeout(110);
        const info = await page.evaluate(() => [
          document.documentElement.scrollWidth,
          document.querySelector("h1")?.textContent,
          document.querySelector("[role=alert]")?.innerText,
        ]);
        if (info[0] > width || info[2]) console.log("issue", name, width, info);
        const file = path.join(dir, name + width + ".png");
        await page.screenshot({
          path: file,
          fullPage: width!==360 || process.env.PG_DARK!=="1",
          animations: "disabled",
        });
        if (width !== 768) shots.push({ file, width });
      }
      if(process.env.PG_DARK==="1")await page.setViewportSize({width:360,height:800});
      await page.addScriptTag({ content: axe });
      const issues = await page.evaluate(async () => {
        const a = await window.axe.run(document, {
          runOnly: ["wcag2a", "wcag2aa", "wcag21aa", "wcag21a","wcag22aa"],
        });
        return a.violations.map((i) => [i.id, i.nodes[0].target]);
      });
      console.log(name, issues);
    }
    await ctx.close();
  }
  for (const w of [360, 1440]) {
    const list = shots.filter((s) => s.width === w),
      height = w === 360 ? 410 : 285,
      width = w === 360 ? 160 : 420,
      cols = w === 360 ? 7 : 4;
    const layers = await Promise.all(
      list.map(async ({ file }, i) => ({
        input: await sharp(file)
          .resize(width, height, {
            fit: "contain",
            position: "top",
            background: "#ddd",
          })
          .png()
          .toBuffer(),
        left: (i % cols) * width,
        top: Math.floor(i / cols) * height,
      })),
    );
    await sharp({
      create: {
        width: width * cols,
        height: height * Math.ceil(list.length / cols),
        channels: 3,
        background: "#ddd",
      },
    })
      .composite(layers)
      .png()
      .toFile(path.join(dir, "sheet" + w + ".png"));
  }
  await browser.close();
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
