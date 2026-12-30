"use client";
import Link from "next/link";
import { useEffect, useState } from "react";
import { useData, label } from "@/lib/data";
import { formatIst } from "@/lib/api";
import { Crest, Result, Heading } from "@/components/ui";
import { TierCrestSvg, TIER_META, TIER_ORDER } from "@/components/TierEmblem";

type Season = {id:string; name:string; formatName:string; districtName:string; provisionalMinFixtures:number; championshipMinFixtures:number};
type TeamRow = {teamId:string; seasonId:string; teamName:string; district:string; position?:number; previousPosition?:number; logoUrl?:string; tier?:string; mine:boolean; score:number; games:number; wins:number; draws:number; losses:number; winRate:number; form?:string};
type Board = {rows:TeamRow[];outside:TeamRow[];total:number};
type Change = {id:number;positionNo:number;tier:string;score:number;games:number;recordedAt:string};

function History({row}:{row:TeamRow}) {
  const [open,toggle]=useState(false);
  const changes=useData<Change[]>(open?"/standings/history?seasonId="+row.seasonId+"&teamId="+row.teamId:null);
  return <details onToggle={e=>toggle(e.currentTarget.open)}><summary>District history</summary>
    {open && <Result load={changes} empty="No published changes yet.">{list=><ol>{list.map(c=>
      <li key={c.id}><strong>#{c.positionNo} · {label(c.tier)}</strong> · {c.score.toFixed(2)} · {formatIst(c.recordedAt)}</li>)}</ol>}</Result>}
  </details>;
}

function Tiers() {
  return <div className="tierRail">{TIER_ORDER.map(t=><div key={t} title={TIER_META[t].summary}>
    <TierCrestSvg tier={t} size={48}/><small>{TIER_META[t].label}</small>
  </div>)}</div>;
}

export default function Standings(){
  const seasons=useData<Season[]>("/standings/seasons");
  const [sport,sportSet]=useState(""), [district,districtSet]=useState(""), [id,choose]=useState("");
  const [scope,changeScope]=useState("DISTRICT"),[tier,changeTier]=useState("");
  const [input,type]=useState(""), [q,search]=useState(""), [offset,move]=useState(0);
  const available=seasons.data||[];
  const compatible=available.filter(v=>!sport||sport===v.formatName);
  const matches=compatible.filter(v=>!district||district===v.districtName);
  const active=matches.find(s=>s.id===id)||matches[0];
  useEffect(()=>{const t=setTimeout(()=>{search(input.trim());move(0)},260);return ()=>clearTimeout(t)},[input]);
  const path=active?"/standings/board?"+new URLSearchParams({seasonId:active.id,scope,tier,q,offset:String(offset)}):null;
  const board=useData<Board>(path);
  const rows=board.data?.rows||[], extra=board.data?.outside||[];
  const top=rows.filter(r=>r.position && r.position<=3 && !q && !tier && !offset);
  const own=[...rows,...extra].filter(r=>r.mine);
  const select=(setter:(s:string)=>void)=> (e:React.ChangeEvent<HTMLSelectElement>)=>{setter(e.target.value);move(0)};
  function entry(r:TeamRow){
    const diff=r.previousPosition && r.position?r.previousPosition-r.position:null;
    return <article key={r.teamId} id={"team-"+r.teamId} className={"boardEntry"+(r.mine?" myEntry":"")}>
      <strong className="place" data-rise={!!(r.mine && diff && diff>0)}>{r.position?"#"+r.position:"—"}</strong>
      <Link href={"/teams?id="+r.teamId} className="boardIdentity">
        <Crest name={r.teamName} size={38} src={r.logoUrl}/>
        <div><strong>{r.teamName}</strong><small>{r.mine?"Your team · ":""}{r.district}</small></div>
      </Link>
      <div className="row">{r.tier?<><TierCrestSvg tier={r.tier} size={31}/>{label(r.tier)}</>:"Provisional"}</div>
      <div><strong>{r.games} played</strong><small>{r.wins}W · {r.draws}D · {r.losses}L · {r.winRate.toFixed(1)}% wins</small></div>
      <div className="recordForm" aria-label="Recent results, latest first">{r.form?.split("").map((v,i)=><span key={i} data-outcome={v}>{v}</span>)||"—"}</div>
      <div className="boardScore"><b>{r.score.toFixed(2)}</b><small>{diff===null?"Score":diff===0?"Unchanged":(diff>0?"↑ ":"↓ ")+Math.abs(diff)}</small></div>
      <History row={r}/>
    </article>
  }
  return <div className="stack arenaBoard">
    <Heading title="Leaderboard" kicker="Team competition"><Link className="btn secondary" href="/teams">My teams</Link></Heading>
    <div className="scopeTabs" role="group" aria-label="Ranking scope">{["DISTRICT","STATE","NATIONAL"].map(value=>
      <button aria-pressed={scope===value} key={value} onClick={()=>{changeScope(value);move(0)}}>{label(value)}</button>)}</div>
    <div className="arenaFilters">
      <label>Sport<select value={sport} onChange={e=>{sportSet(e.target.value);districtSet("");choose("");move(0)}}><option value="">All sports</option>{Array.from(new Set(available.map(s=>s.formatName))).map(n=><option key={n}>{n}</option>)}</select></label>
      <label>District<select value={district} onChange={e=>{districtSet(e.target.value);choose("");move(0)}}><option value="">All districts</option>{Array.from(new Set(compatible.map(s=>s.districtName))).map(n=><option key={n}>{n}</option>)}</select></label>
      <label>Season<select value={active?.id||""} onChange={select(choose)}>{matches.map(s=><option key={s.id} value={s.id}>{s.name}</option>)}</select></label>
      <label>Tier<select value={tier} onChange={select(changeTier)}><option value="">All tiers</option>{TIER_ORDER.map(t=><option key={t} value={t}>{label(t)}</option>)}</select></label>
      <label>Find a team<input type="search" value={input} maxLength={140} placeholder="Name or ID" onChange={e=>type(e.target.value)}/></label>
    </div>
    <div className="arenaStrip">
      <div><small>{active?active.formatName+" · "+active.districtName:"Season guide"}</small>
      <h2>{active?.name||"Competitive tiers"}</h2>
      {active&&<p>{active.provisionalMinFixtures} matches to rank · {active.championshipMinFixtures} for championship eligibility</p>}</div>
      <Tiers/>
    </div>
    <details className="boardHelp"><summary>How are positions decided?</summary>
      <p>Verified assigned games determine the score through results, opponent strength, recent form and activity. More games break a score tie, then a stable team ID. Filters preserve each team’s overall position. Recent form starts with the newest result.</p>
      <p>State and national comparisons use the selected season’s dates and format. Movement compares published district results. Court games have a separate personal record.</p>
    </details>
    {seasons.error&&<p role="alert">{seasons.error}</p>}
    {seasons.data&&!active&&<p>No team seasons are available.</p>}
    {path&&<Result load={board}>{data=><>
      <div className="between"><strong>{data.total? (offset+1)+"–"+(offset+rows.length)+" of "+data.total+" teams":"No eligible teams in this view"}</strong>
        <div className="row">{own.map(r=><a className="inline" key={r.teamId} href={"#team-"+r.teamId}>Jump to {r.teamName}</a>)}</div></div>
      {top.length>0&&<div className="arenaPodium">{top.map(r=><article id={"team-"+r.teamId} key={r.teamId} className={"podiumSlot place"+r.position+(r.mine?" myEntry":"")}>
        <span>0{r.position}</span><Crest name={r.teamName} src={r.logoUrl} size={52}/><Link href={"/teams?id="+r.teamId}><strong>{r.teamName}</strong></Link>
        <div className="row"><TierCrestSvg tier={r.tier!} size={39}/><b>{r.score.toFixed(2)}</b></div>
        <small>{r.games} played · {r.wins}W {r.draws}D {r.losses}L {r.mine?"· Your team":""}</small>
      <small>{r.winRate.toFixed(1)}% wins · {r.form||"—"}{r.previousPosition?" · Previously #"+r.previousPosition:""}</small><History row={r}/>
      </article>)}</div>}
      <div className="boardTable">{rows.filter(r=>!top.includes(r)).map(entry)}</div>
      <div className="between">
        {offset>0&&<button className="btn secondary" onClick={()=>move(Math.max(0,offset-100))}>Previous ranks</button>}
        {offset+100<data.total&&<button className="btn" onClick={()=>move(offset+100)}>… Load next 100</button>}
      </div>
      {!!extra.length&&<section className="flow"><h2>… Your teams</h2>{extra.map(r=><div key={r.teamId}>{entry(r)}
        {r.position&&!tier&&!q&&<button className="inline" onClick={()=>move(Math.max(0,r.position!-5))}>View nearby positions</button>}
      </div>)}</section>}
    </>}</Result>}
  </div>;
}
