// Run from web against the local pilot build. Screenshots use development accounts only.
const fs = require('node:fs');
const write=(file, data)=>fs.writeFileSync(file, data);
const {chromium}=require('@playwright/test');
(async()=>{
const browser=await chromium.launch({channel:'chrome'});
try{
const baseURL="http://localhost:3004",dir="../docs/release-evidence/";
const page=await browser.newPage({baseURL,viewport:{width:360,height:800}});
page.setDefaultTimeout(20000);
await page.goto('/login');await page.locator('summary').click();await page.getByRole('button',{name:'Captain A',exact:true}).click();
await page.locator("form").getByRole("button",{name:"Sign in"}).click();
await page.waitForURL('**/discover');
let seen=[],requests=[];
page.on("response",r=>{if(r.status()>=400)seen.push(r.status()+' '+new URL(r.url()).pathname)});
page.on("request",r=>{if(r.url().includes("/api/v1/"))requests.push(new URL(r.url()).pathname)});
const stats=[];
fs.mkdirSync(dir,{recursive:true});
for (const [width,height,route,shot] of [[360,800,'challenges',true],[360,800,'profile',true],[800,360,'messages',false],[768,1024,'contracts',true],[1366,768,'community',true],[1366,768,'',false]]){
await page.setViewportSize({width,height});
requests=[];
await page.goto('/'+route); await page.waitForTimeout(1400);
const metrics=await page.evaluate(()=>({overflow:document.documentElement.scrollWidth-innerWidth,dcl:Math.round(performance.getEntriesByType('navigation')[0].domContentLoadedEventEnd),scripts:performance.getEntriesByType('resource').filter(x=>x.initiatorType==='script').length,paint:Math.round(performance.getEntriesByName('first-contentful-paint')[0]?.startTime||0),images:document.images.length}));
if(metrics.overflow>0) throw Error('Horizontal overflow on '+route);
  stats.push({width,height,route:route||'home',...metrics,apiCount:requests.length});
if(shot)await page.screenshot({path:dir+'pilot-'+route+'-'+width+'.png',animations:'disabled'});
}
console.log(JSON.stringify({stats,seen}));write(dir+'pilot-browser.json',JSON.stringify({browser:browser.version(),stats,seen},null,2)+'\n')
}finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
