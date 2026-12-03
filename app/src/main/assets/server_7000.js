// ============ BlackStrings DOWNLOAD SERVER - Port 7000 ============
// Run: node download.js
// Uses yt-dlp to download MP3 to phone
const express = require("express");
const { exec } = require("child_process");
const fs = require("fs");
const path = require("path");
const app = express();
const PORT = process.env.PORT || 7000; 
const DL_DIR = "/sdcard/Download/BlackStrings";

if(!fs.existsSync(DL_DIR)) fs.mkdirSync(DL_DIR, {recursive:true});

app.use((req,res,next)=>{ res.header("Access-Control-Allow-Origin","*"); next(); });
app.get("/health",(req,res)=>res.json({ok:true,port:7000}));
app.get("/",(req,res)=>res.json({ok:true,app:"Download Server",port:7000}));

// GET /download?id=VIDEOID&title=SongName
app.get("/download",async(req,res)=>{
  let id = req.query.id || "";
  let title = (req.query.title || "song").replace(/[^a-zA-Z0-9 _-]/g,"").trim() || "song";
  if(!id) return res.json({ok:false,error:"Give ?id="});
  let vid = id;
  let m = id.match(/(?:v=|youtu\.be\/)([a-zA-Z0-9_-]{11})/);
  if(m) vid = m[1];

  let fileName = `${title} - ${vid}.mp3`;
  let filePath = path.join(DL_DIR, fileName);
  // If already downloaded, send instantly
  if(fs.existsSync(filePath)){
    console.log(`[7000] Already exists: ${fileName}`);
    return res.download(filePath, fileName);
  }
  console.log(`[7000] Downloading: ${title} (${vid})...`);
  let url = `https://www.youtube.com/watch?v=${vid}`;
  // Download MP3 - Best Audio, 192k
  let cmd = `yt-dlp -x --audio-format mp3 --audio-quality 192K -o "${filePath}" --no-playlist "${url}"`;
  exec(cmd, {timeout: 120000}, (err, stdout, stderr)=>{
    if(err){
      console.log("[7000] Fail:", err.message);
      return res.json({ok:false,error:"Download failed - Try again"});
    }
    if(!fs.existsSync(filePath)) return res.json({ok:false,error:"File not created"});
    console.log(`[7000] Done: ${fileName}`);
    res.download(filePath, fileName);
  });
});

// List downloaded songs
app.get("/list",(req,res)=>{
  let files = fs.existsSync(DL_DIR) ? fs.readdirSync(DL_DIR).filter(f=>f.endsWith(".mp3")) : [];
  res.json({ok:true,count:files.length,files});
});

app.listen(PORT,"0.0.0.0",()=>console.log("DOWNLOAD ON http://0.0.0.0:"+PORT+" -> "+DL_DIR)); this in my second server note it 
