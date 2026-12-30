"use client";
import { useEffect, useRef, useState } from "react";
import { apiResponse,formatIst } from "@/lib/api";
import { send,useData,useAction } from "@/lib/data";
import { preparePhoto } from "./SportPhoto";
import { Feedback,Result } from "./ui";

type Photo={id:string;caption:string;album:string;membersOnly:boolean;featured:boolean;cover:boolean;createdAt:string};
function PhotoImage({path,alt}:{path:string;alt:string}){
  const [src,show]=useState("");
  const [failed,fail]=useState(false);
  const box=useRef<HTMLSpanElement>(null);
  useEffect(()=>{
    const ctrl=new AbortController();
    let url="";
    const observer=new IntersectionObserver(entries=>{
      if(!entries.some(e=>e.isIntersecting))return;
      observer.disconnect();
      apiResponse(path,{signal:ctrl.signal}).then(async resp=>{
        if(!resp.ok)throw Error();
        const blob=await resp.blob();
        if(!ctrl.signal.aborted){url=URL.createObjectURL(blob);show(url)}
      }).catch(()=>{if(!ctrl.signal.aborted)fail(true)});
    },{rootMargin:"120px"});
    observer.observe(box.current!);
    return ()=>{observer.disconnect();ctrl.abort();if(url)URL.revokeObjectURL(url)};
  },[path]);
  return <span ref={box} className="albumFrame">{src?<img decoding="async" alt={alt} src={src}/>:failed?"Unavailable":"Loading…"}</span>
}

export default function TeamAlbums({team,manage}:{team:string;manage:boolean}){
  const base="/teams/"+team+"/albums", action=useAction();
  const [offset,page]=useState(0),[album,filter]=useState(""),[featured,only]=useState(false);
  const photos=useData<Photo[]>(base+"?offset="+offset);
  const [files,queue]=useState<{id:string;file:File}[]>([]);
  const [done,progress]=useState(0);
  const [index,view]=useState<number|null>(null);
  const dialog=useRef<HTMLDialogElement>(null), touch=useRef(0), cancel=useRef(false);
  const name=(p:Photo)=>p.album+(p.membersOnly?" · Members":" · Players");
  const all=photos.data||[];
  const albums=Array.from(new Set(all.map(name)));
  const list=all.filter(p=>(!album||album===name(p))&&(!featured||p.featured));
  const current=index===null?undefined:list[index];
  const step=(n:number)=>view(i=>i===null?null:(i+n+list.length)%list.length);
  function change(p:Photo,patch:Partial<Photo>){
    action.run(async()=>{await send(base+"/"+p.id,{featured:p.featured,cover:p.cover,...patch},"PUT");photos.reload()})
  }
  return <div className="card flow">
    {manage&&<details><summary>Add photos</summary>
      <form className="flow" onSubmit={e=>{
        e.preventDefault();
        const form=e.currentTarget,data=new FormData(form);
        action.run(async()=>{
          cancel.current=false;
          progress(0);
          for(const [i,entry] of files.entries()){
            if(cancel.current)break;
            const photo=await preparePhoto(entry.file);
            if(cancel.current)break;
            await send(base,{id:entry.id,photo,caption:data.get("caption"),album:data.get("album"),membersOnly:data.get("private")==="on"});
            queue(items=>items.filter(f=>f.id!==entry.id));
            progress(i+1);
          }
          page(0);filter("");only(false);photos.reload();
          if(!cancel.current)form.reset();
          return cancel.current?"Paused. Resume the remaining photos.":"Album saved.";
        })
      }}>
        <label>Album or match name<input name="album" list="albums" maxLength={80} required placeholder="Training, finals or a match reference"/></label>
        <datalist id="albums">{Array.from(new Set(["Training","Celebrations","Tournament",...all.map(p=>p.album)])).map(n=><option key={n}>{n}</option>)}</datalist>
        <label>Caption for this set<input name="caption" required maxLength={160}/></label>
        <label className="row"><input type="checkbox" name="private" defaultChecked/> Team members only</label>
        <small>Uncheck to share with all signed-in players. Only upload photos you have permission to share.</small>
        <input type="file" multiple aria-label="Album photos" accept="image/jpeg,image/png,image/webp" disabled={action.busy}
          onChange={e=>{queue(Array.from(e.target.files||[]).map(file=>({id:crypto.randomUUID(),file})));progress(0)}}/>
        <div className="row"><button className="btn lime" disabled={!files.length||action.busy}>Upload {files.length||""}</button>
          {action.busy&&<button type="button" onClick={()=>{cancel.current=true}}>Pause after current photo</button>}
          <span role="status">{done} saved · {files.length} remaining</span></div>
      </form></details>}
    <Feedback state={action}/>
    <div className="row"><button className="inline" onClick={()=>{filter("");only(false)}}>Latest</button>
      <button className="inline" aria-pressed={featured} onClick={()=>only(!featured)}>Featured {featured?"✓":""}</button></div>
    <div className="albumGrid">{albums.map(n=>{
      const cover=all.find(p=>name(p)===n&&p.cover)||all.find(p=>name(p)===n)!;
      return <button key={n} aria-pressed={album===n} onClick={()=>filter(album===n?"":n)}><PhotoImage key={cover.id} path={base+"/"+cover.id} alt={cover.caption}/><strong>{n}</strong></button>
    })}</div>
    <Result load={photos} empty="No new albums yet. Earlier community photos are in Team gallery below.">{()=>(
      <div className="albumGrid">{list.map((p,i)=><figure key={p.id}>
        <button onClick={()=>{view(i);dialog.current?.showModal()}}><PhotoImage path={base+"/"+p.id} alt={p.caption}/></button>
        <figcaption>{p.featured&&"★ "}{p.caption}<small>{formatIst(p.createdAt)} · {name(p)}</small></figcaption>
        {manage&&<div className="row">
          <button className="inline" onClick={()=>change(p,{cover:!p.cover})}>{p.cover?"Clear cover":"Set cover"}</button>
          <button className="inline" onClick={()=>change(p,{featured:!p.featured})}>{p.featured?"Unfeature":"Feature"}</button>
          <button className="inline" onClick={()=>{if(confirm("Remove this photo permanently?"))action.run(async()=>{await send(base+"/"+p.id,undefined,"DELETE");photos.reload()})}}>Remove</button>
        </div>}
      </figure>)}{!list.length&&<p>No matching photos on this page.</p>}</div>
    )}</Result>
    <div className="row">{offset>0&&<button className="inline" onClick={()=>{page(offset-48);filter("")}}>Newer photos</button>}{all.length===48&&<button className="inline" onClick={()=>{page(offset+48);filter("")}}>Older photos</button>}</div>
    <dialog className="photo-view arenaViewer" ref={dialog} aria-label="Album viewer" onClose={()=>view(null)}
      onKeyDown={e=>{if(e.key==="ArrowRight")step(1);if(e.key==="ArrowLeft")step(-1)}}
      onTouchStart={e=>{touch.current=e.touches[0].clientX}} onTouchEnd={e=>{const dx=e.changedTouches[0].clientX-touch.current;if(Math.abs(dx)>60)step(dx>0?-1:1)}}>
      <div className="pad flow"><div className="between"><button className="btn" onClick={()=>step(-1)}>Previous</button><button className="btn" onClick={()=>step(1)}>Next</button><button className="btn secondary" onClick={()=>dialog.current?.close()}>Close</button></div>
        {current&&<><PhotoImage key={current.id} path={base+"/"+current.id+"?thumb=false"} alt={current.caption}/><p>{current.caption} · {index!+1} of {list.length}</p></>}
      </div>
    </dialog>
  </div>
}
