// YT SUGGEST V3 - MUSIC ONLY - Port 4002 - No Unwanted                           const express = require("express");      const app = express();                   app.use((req,res,next)=>{ res.header("Access-Control-Allow-Origin","*"); next(); });                                       
let cache = {};                          function getCache(k){ let c=cache[k]; if(c && Date.now()-c.t<60000) return c.data; return null; }                          function setCache(k,d){ cache[k]={t:Date.now(),data:d}; }
                                         app.get("/", (req,res)=>res.json({ok:true,port:4002,app:"YT Music Suggest V3"})); app.get("/health",(req,res)=>res.json({ok:true,port:4002,music_only:true}));                                               // UNWANTED WORDS - Remove these         const BLOCK = ["how to","how to make","news","live","cricket","football","funny","comedy","vlog","movie","trailer","game","gameplay","minecraft","free fire","pubg","politics","cooking","recipe","tutorial","exam","class","learn","prank","challenge","unboxing","review","iphone","android","hack","mod apk","cracked","18+","sex","xxx","fight","war","election","weather","horoscope","astrology","gaming","roast","meme","cartoon","episode","serial","big boss","news today"];
// MUSIC WORDS - Keep these first
const MUSIC_HINT = ["song","music","lyrics","singer","album","audio","jukebox","lofi","remix","cover","unplugged","live concert","official video"];

function isUnwanted(s){
  let low = s.toLowerCase();
  // Block if contains blocked word
  for(let b of BLOCK){ if(low.includes(b)) return true; }
  // Block if too short / not music - like "thanos", "thor"
  // If suggestion has no music hint AND is not just artist/song name, still keep if it looks like song (2-4 words)
  // We keep song names, we block movie/game names via BLOCK list above
  return false;
}

function musicFilter(list, q){
  let out = [];
  for(let s of list){
    if(isUnwanted(s)) continue;
    out.push(s);
  }
  // If filtered too much, return original filtered by block only
  // Add music versions at end: "q song", "q lyrics"
  // Dedupe
  out = [...new Set(out)];
  // Prioritize: suggestions that contain "song / lyrics / music" first
  out.sort((a,b)=>{
    let aScore = MUSIC_HINT.some(h=>a.toLowerCase().includes(h)) ? 0 : 1;
    let bScore = MUSIC_HINT.some(h=>b.toLowerCase().includes(h)) ? 0 : 1;
    return aScore - bScore;
  });
  return out.slice(0,10);
}

app.get("/suggest", async(req,res)=>{
  let q = (req.query.q || "").trim();
  if(!q) return res.json({ok:true,q:"",suggestions:[]});
  let cached = getCache("music:"+q.toLowerCase());
  if(cached) return res.json({ok:true,q,cached:true,suggestions:cached,music_only:true});
  try{
    let fetch = require("node-fetch");
    // METHOD 1: YouTube MUSIC suggest - ds=ytm = Music Only!
    let url1 = `https://suggestqueries.google.com/complete/search?client=firefox&ds=ytm&q=${encodeURIComponent(q)}`;
    let r1 = await fetch(url1, {headers:{"User-Agent":"Mozilla/5.0 (Linux; Android 14) Chrome/120"}});
    let t1 = await r1.text();
    let d1 = JSON.parse(t1);
    let sug1 = (d1[1]||[]).map(x=>typeof x==="string"?x:x[0]);

    // METHOD 2: Normal YT as backup, then filter
    let url2 = `https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=${encodeURIComponent(q)}`;
    let r2 = await fetch(url2, {headers:{"User-Agent":"Mozilla/5.0 (Linux; Android 14) Chrome/120"}});
    let t2 = await r2.text();
    let d2 = JSON.parse(t2);
    let sug2 = (d2[1]||[]).map(x=>typeof x==="string"?x:x[0]);

    // Combine: YT Music first (pure music), then filtered YT
    let combined = [...new Set([...sug1, ...sug2])];
    let filtered = musicFilter(combined, q);

    // If still empty, add smart music suggestions: "q song", "q lyrics"
    if(filtered.length < 3){
      filtered.push(`${q} song`, `${q} lyrics`, `${q} official video`);
      filtered = [...new Set(filtered)];
    }

    console.log("[4002] Music:", q, "->", filtered.slice(0,4));
    setCache("music:"+q.toLowerCase(), filtered);
    res.json({ok:true,q,suggestions:filtered,music_only:true});
  }catch(e){
    console.log("[4002] Error:", e.message);
    res.json({ok:false,error:e.message,suggestions:[`${q} song`, `${q} lyrics`]});
  }
});

app.listen(4002,"0.0.0.0",()=>console.log("YT MUSIC ONLY V3 ON 4002"));
EOF
~/blackstrings $ node yt4002.js
YT MUSIC ONLY V3 ON 4002 this is an one sever like this all are ok
