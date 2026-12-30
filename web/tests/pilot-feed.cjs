// Run against an isolated development instance only. Reuses the same synthetic stories.
const { chromium } = require("@playwright/test");
const assert = require("node:assert/strict");
const url = process.env.PLAYGRID_WEB_URL || "http://localhost:3004";
if (!["localhost","127.0.0.1"].includes(new URL(url).hostname)) throw Error("Local QA only");
(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  try {
    const page = await browser.newPage({ baseURL: url, viewport: { width: 360, height: 800 } });
    page.setDefaultTimeout(12000);
    await page.goto("/login");
    await page.locator("summary").click();
    await page.getByRole("button", { name: "Captain A", exact: true }).click();
    await page.locator("form").getByRole("button", { name: "Sign in" }).click();
    await page.waitForURL("**/discover");
    const feed = page.waitForResponse(r => r.url().includes("/api/v1/posts?") && r.request().method()==="GET");
    await page.goto("/community");
    const endpoint = (await feed).url().split("?")[0];
    assert(["localhost","127.0.0.1"].includes(new URL(endpoint).hostname));
    const headers = { Authorization: "Bearer " + await page.evaluate(() => sessionStorage.getItem("pg_access_token")) };
    const q="PilotQA3012";
    const initial=await (await page.request.get(endpoint+"?q="+q,{headers})).json();
    for(let n=initial.length;n<16;n++){
      const result=await page.request.post(endpoint,{headers,data:{sportCode:"CRICKET",audience:"DISTRICT",body:"Synthetic practice update "+n+" #"+q}});
      assert(result.ok());
    }
    const cdp=await page.context().newCDPSession(page);
    await cdp.send("Emulation.setCPUThrottlingRate",{rate:4});
    const stories=page.locator("article.story").filter({hasText:q});
    const open=async()=>{
      await page.reload();
      await page.locator("article.story").first().waitFor();
      const loaded = page.waitForResponse(r=>r.url().includes("q="+q) && r.request().method()==="GET");
      await page.getByLabel("Search posts").fill(q);
      await loaded;
      await stories.nth(15).waitFor({state:"attached"});
      assert.equal(await stories.count(),16);
    };
    const samples=[];
    for(let n=0;n<3;n++){
      await open();
      const item=stories.nth(10), like=item.getByRole("button",{name:/^Like /});
      const id=await item.getAttribute("id");
      await like.evaluate(el=>el.scrollIntoView({block:"center",behavior:"instant"}));
      await page.waitForTimeout(250);
      const top=await page.evaluate(()=>scrollY);
      const old=await like.getAttribute("aria-pressed");
      const response=page.waitForResponse(r=>r.url().includes(id+"/like") && r.request().method()==="PUT");
      await like.evaluate(el=>{window.tap=performance.now();el.click()});
      const res=await response;
      assert(res.ok());
      await page.waitForFunction(()=>document.querySelector('article.story button[aria-label^="Like "]:disabled')===null);
      const ms=await page.evaluate(()=>Math.round(performance.now()-window.tap));
      assert.notEqual(await like.getAttribute("aria-pressed"),old);
      const replies=item.getByRole("button",{name:/repl(y|ies)/});
      await replies.click();
      await item.getByLabel("Comment").waitFor();
      await replies.click();
      const moved=Math.abs(top-await page.evaluate(()=>scrollY));
      assert(moved<5,"Feed moved "+moved);
      await cdp.send("HeapProfiler.collectGarbage");
      const {usedSize}=await cdp.send("Runtime.getHeapUsage");
      samples.push({trial:n+1,likeSettledMs:ms,apiMs:Math.round(res.request().timing().responseStart),scrollShift:moved,heapAfterGc:usedSize});
      await open();
      assert.notEqual(await like.getAttribute("aria-pressed"),old);
      const path="**/posts/"+id+"/like*";
      await page.route(path,route=>route.abort("internetdisconnected"));
      const failed=page.waitForEvent("requestfailed",r=>r.url().includes(id+"/like"));
      await like.click();
      await failed;
      await page.waitForTimeout(250);
      assert.notEqual(await like.getAttribute("aria-pressed"),old);
      await page.unroute(path);
      assert((await page.request.put(endpoint+"/"+id+"/like?enabled="+old,{headers})).ok());
    }
    console.log(JSON.stringify({browser:browser.version(),samples},null,2));
  } finally { await browser.close(); }
})().catch(e=>{console.error(e);process.exitCode=1});
