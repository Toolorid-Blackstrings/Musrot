// ============ BlackStrings SPOTIFY PERMANENT V3 - FINAL ============
// Run: node spotify.js | Port: 4000
// Logic: spclient = IDs -> embed/track NEXT_DATA = Names - NO API, NO TOKEN

const express = require("express");
const app = express();
const PORT = process.env.PORT || 4000;

app.use((req,res,next)=>{
  res.header("Access-Control-Allow-Origin","*");
  res.header("Access-Control-Allow-Headers","*");
  if(req.method==="OPTIONS") return res.sendStatus(200);
  next();
});

let playlistCache={};

app.get("/",(req,res)=>res.json({ok:true,app:"BlackStrings Spotify PERMANENT V3",port:4000}));
app.get("/health",(req,res)=>res.json({ok:true,port:4000}));

// Fetch ONE track name from embed/track
async function getTrack(id){
  try{
    let h=await fetch(`https://open.spotify.com/embed/track/${id}`,{
      headers:{"User-Agent":"Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0 Safari/537.36","Referer":"https://open.spotify.com/"}
    }).then(r=>r.text());
    let nd=h.match(/<script id="__NEXT_DATA__"[^>]*>([\s\S]*?)<\/script>/);
    if(!nd) return null;
    let j=JSON.parse(nd[1]);
    let e=j?.props?.pageProps?.state?.data?.entity;
    if(!e || !e.name) return null;
    let title=e.name.trim();
    let artist=(e.artists||[]).map(a=>a.name).join(", ")||"Unknown";
    return {title,artist,search:title+" "+artist};
  }catch(e){ return null; }
}

// Fetch in batches of 10 parallel
async function getTracksBatch(ids){
  let out=[];
  for(let i=0;i<ids.length;i+=10){
    let chunk=ids.slice(i,i+10);
    let results=await Promise.all(chunk.map(id=>getTrack(id)));
    for(let r of results) if(r) out.push(r);
    console.log(`Tracks ${i}-${i+chunk.length} done: ${out.length}/${ids.length}`);
  }
  return out;
}

app.get("/playlist",async(req,res)=>{
  try{
    let url=req.query.url||"";
    let m=url.match(/playlist\/([a-zA-Z0-9]+)/);
    if(!m) return res.json({ok:false,error:"Invalid Spotify link"});
    let pid=m[1];
    if(playlistCache[pid]) return res.json({...playlistCache[pid],cached:true});

    // STEP 1: Embed playlist -> Token + Name
    let html=""; let name="Spotify Playlist"; let token="";
    try{
      html=await fetch("https://open.spotify.com/embed/playlist/"+pid,{
        headers:{"User-Agent":"Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0 Safari/537.36","Referer":"https://open.spotify.com/"}
      }).then(r=>r.text());
      let nm=html.match(/<title>([^<]+)<\/title>/);
      if(nm) name=nm[1].replace(" | Spotify","").trim();
      let tm=html.match(/"accessToken"\s*:\s*"([^"]+)"/);
      if(tm) token=tm[1];
      console.log("Embed len:",html.length,"Token:",token?"YES":"NO","Name:",name);
    }catch(e){}

    if(!token) return res.json({ok:false,error:"No token - try again"});

    // STEP 2: spclient -> IDs ONLY
    let ids=[];
    try{
      let j=await fetch(`https://spclient.wg.spotify.com/playlist/v2/playlist/${pid}`,{
        headers:{"Authorization":"Bearer "+token,"Accept":"application/json","User-Agent":"Mozilla/5.0"}
      }).then(r=>r.json());
      let items=j?.contents?.items||[];
      console.log("Spclient items:",items.length);
      for(let it of items){
        let id=(it.uri||"").split(":").pop();
        if(id && id.length===22) ids.push(id);
      }
      console.log("IDs got:",ids.length);
    }catch(e){ console.log("Spclient err",e.message); }

    if(ids.length===0) return res.json({ok:false,error:"0 IDs - Playlist maybe private"});

    // STEP 3: embed/track -> Names - THE WORKING ONE
    let tracks=await getTracksBatch(ids);
    console.log("FINAL tracks:",tracks.length);

    if(tracks.length===0) return res.json({ok:false,error:"0 songs - Try again"});
    let final=[]; let seen=new Set();
    for(let t of tracks){ let k=t.title.toLowerCase()+"|"+t.artist.toLowerCase(); if(seen.has(k)) continue; seen.add(k); final.push(t); }
    let out={ok:true,id:pid,name,count:final.length,tracks:final,note:"Spotify = Names Only - PERMANENT V3"};
    playlistCache[pid]=out;
    res.json(out);
  }catch(e){ res.json({ok:false,error:e.message}); }
});

app.listen(PORT,"0.0.0.0",()=>console.log("SPOTIFY PERMANENT V3 ON http://0.0.0.0:"+PORT));
