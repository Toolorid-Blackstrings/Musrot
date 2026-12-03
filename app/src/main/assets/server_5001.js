// ============ BlackStrings YT SEARCH FIXED - yt.js - Port 5001 ============
// Tries: Innertube API -> HTML Scrape -> 3 Query Variations -> Retry
// Run: node yt.js

const express = require("express");
const app = express();

const PORT = process.env.PORT || 5001;
app.use((req,res,next)=>{
  res.header("Access-Control-Allow-Origin","*");
  if(req.method==="OPTIONS") return res.sendStatus(200);
  next();
});
app.get("/",(req,res)=>res.json({ok:true,app:"BlackStrings YT SEARCH FIXED",port:5001}));

// --- Method 1: Innertube API - Most Reliable ---
async function searchInnertube(query){
  try{
    let res = await fetch("https://www.youtube.com/youtubei/v1/search?key=AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8",{
      method:"POST",
      headers:{"Content-Type":"application/json","User-Agent":"Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0 Safari/537.36"},
      body: JSON.stringify({
        context:{client:{clientName:"WEB",clientVersion:"2.20240111.09.00"}},
        query: query
      })
    });
    let j = await res.json();
    let contents = j?.contents?.twoColumnSearchResultsRenderer?.primaryContents?.sectionListRenderer?.contents?.[0]?.itemSectionRenderer?.contents || [];
    let ids = [];
    for(let c of contents){
      if(c.videoRenderer && c.videoRenderer.videoId) ids.push(c.videoRenderer.videoId);
    }
    return [...new Set(ids)];
  }catch(e){ return []; }
}

// --- Method 2: HTML Scrape Fallback ---
async function searchHTML(query){
  try{
    let html = await fetch("https://www.youtube.com/results?search_query=" + encodeURIComponent(query),{
      headers:{"User-Agent":"Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0 Safari/537.36","Accept-Language":"en-US,en;q=0.9"}
    }).then(r=>r.text());
    let ids = [...html.matchAll(/"videoId":"([a-zA-Z0-9_-]{11})"/g)].map(m=>m[1]);
    return [...new Set(ids)];
  }catch(e){ return []; }
}

async function searchYT(query){
  // Try 3 variations of query
  let queries = [
    query,                    // 1. Exact: "BIRDS OF A FEATHER Billie Eilish"
    query + " official audio", // 2. Official
    query + " song"            // 3. Song
  ];

  for(let q of queries){
    console.log("Trying:", q);
    // Try Innertube first
    let ids = await searchInnertube(q);
    if(ids.length > 0){
      console.log("Found via Innertube:", ids[0]);
      return { id: ids[0], link: "https://www.youtube.com/watch?v=" + ids[0], short: "https://youtu.be/" + ids[0], all_ids: ids.slice(0,5), method: "innertube", tried_query: q };
    }
    // Fallback HTML
    ids = await searchHTML(q);
    if(ids.length > 0){
      console.log("Found via HTML:", ids[0]);
      return { id: ids[0], link: "https://www.youtube.com/watch?v=" + ids[0], short: "https://youtu.be/" + ids[0], all_ids: ids.slice(0,5), method: "html", tried_query: q };
    }
    // Small delay before next try
    await new Promise(r=>setTimeout(r, 300));
  }
  return null;
}

app.get("/yt",async(req,res)=>{
  let q = req.query.q || "";
  if(!q) return res.json({ok:false,error:"Give ?q=SONG"});
  console.log("\n=== Search:", q, "===");
  let yt = await searchYT(q);
  if(!yt) return res.json({ok:false,error:"No YT result",query:q});
  res.json({ok:true,query:q,yt});
});

app.listen(PORT,"0.0.0.0",()=>console.log("YT SEARCH FIXED ON http://0.0.0.0:"+PORT));
