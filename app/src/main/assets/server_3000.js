// ============ BlackStrings index.js - FULL - ALL IN ONE ============
// Run: node index.js
// Spotify = Names Only | Search = yt-dlp ytsearch | Audio = yt-dlp -g Stream Only, NO Download

const express = require("express");
const { exec } = require("child_process");
const app = express();
const PORT = process.env.PORT || 3000;
app.use((req, res, next) => {
  res.header("Access-Control-Allow-Origin", "*");
  res.header("Access-Control-Allow-Headers", "*");
  res.header("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  if (req.method === "OPTIONS") return res.sendStatus(200);
  next();
});
app.use(express.json());

let audioCache = {};
let searchCache = {};
let playlistCache = {};

function run(cmd, timeout = 15000) {
  return new Promise((resolve) => {
    exec(cmd, { maxBuffer: 1024 * 1024 * 5, timeout }, (err, stdout) => {
      if (err) return resolve({ ok: false, err: err.message, out: stdout || "" });
      resolve({ ok: true, out: stdout || "" });
    });
  });
}
function esc(s) { return String(s).replace(/"/g, "").replace(/`/g, "").replace(/\$/g, ""); }

app.get("/", (req, res) => res.json({ ok: true, app: "BlackStrings", mode: "STREAM ONLY - NO DOWNLOAD", endpoints: ["/playlist?url=", "/search?q=&page=&limit=", "/audio?id=", "/play?q=", "/prefetch?ids="] }));
app.get("/health", (req, res) => res.json({ ok: true, audioCached: Object.keys(audioCache).length, searchCached: Object.keys(searchCache).length }));

// ================= PLAYLIST - 3 METHODS =================
app.get("/playlist", async (req, res) => {
  try {
    let url = req.query.url || "";
    let m = url.match(/playlist\/([a-zA-Z0-9]+)/);
    if (!m) return res.json({ ok: false, error: "Invalid Spotify link" });
    let pid = m[1];
    if (playlistCache[pid]) return res.json({ ...playlistCache[pid], cached: true });
    let tracks = [];
    let name = "Spotify Playlist";
    // METHOD 1: yt-dlp Spotify
    try {
      let cmd = `yt-dlp --flat-playlist --dump-json --no-playlist --skip-download --quiet "https://open.spotify.com/playlist/${pid}" 2>/dev/null`;
      let r = await run(cmd, 20000);
      if (r.ok && r.out.trim()) {
        for (let line of r.out.trim().split("\n")) {
          if (!line.trim().startsWith("{")) continue;
          try {
            let j = JSON.parse(line);
            let title = j.title || j.track || "";
            let artist = j.artist || j.uploader || (j.artists ? j.artists.join(", ") : "") || "Unknown";
            if (title.includes(" - ") && artist === "Unknown") { let p = title.split(" - "); title = p[0].trim(); artist = p.slice(1).join(" - ").trim(); }
            if (!title || title.length < 2) continue;
            if (title.toLowerCase().includes("spotify")) continue;
            tracks.push({ title: title.trim(), artist: artist.trim(), search: title.trim() + " " + artist.trim() });
          } catch (e) {}
        }
      }
      console.log("Method1 yt-dlp got:", tracks.length);
    } catch (e) {}
    // METHOD 2: Embed HTML
    if (tracks.length === 0) {
      try {
        let html = await fetch("https://open.spotify.com/embed/playlist/" + pid, { headers: { "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0 Safari/537.36" } }).then(r => r.text());
        console.log("Embed HTML len:", html.length);
        let nm = html.match(/<title>([^<]+)<\/title>/);
        if (nm) name = nm[1].replace(" | Spotify", "").trim();
        let re = /"name"\s*:\s*"((?:[^"\\]|\\.)+)"\s*,\s*"artists"\s*:\s*\[\s*\{\s*"name"\s*:\s*"((?:[^"\\]|\\.)+)"/g;
        let seen = new Set(); let mm;
        while ((mm = re.exec(html)) !== null && tracks.length < 300) {
          let title = mm[1].replace(/\\/g, "").trim(); let artist = mm[2].replace(/\\/g, "").trim();
          if (!title || !artist) continue; if (title.length < 2 || title.length > 120) continue;
          if (title.toLowerCase() === name.toLowerCase()) continue;
          let key = title.toLowerCase() + "|" + artist.toLowerCase(); if (seen.has(key)) continue; seen.add(key);
          tracks.push({ title, artist, search: title + " " + artist });
        }
        console.log("Method2 embed got:", tracks.length);
        if (tracks.length === 0) {
          let allNames = [...html.matchAll(/"name":"((?:[^"\\]|\\.)+)"/g)].map(x => x[1].replace(/\\/g, ""));
          for (let i = 1; i + 1 < allNames.length; i += 2) {
            let title = allNames[i]?.trim(); let artist = allNames[i+1]?.trim();
            if (!title || !artist) continue; if (title.length < 2) continue;
            tracks.push({ title, artist, search: title + " " + artist });
            if (tracks.length >= 200) break;
          }
        }
      } catch (e) {}
    }
    // METHOD 3: Public Page
    if (tracks.length === 0) {
      try {
        let html2 = await fetch("https://open.spotify.com/playlist/" + pid, { headers: { "User-Agent": "Mozilla/5.0" } }).then(r => r.text());
        let re3 = /"name"\s*:\s*"((?:[^"\\]|\\.)+)"[^}]{0,200}?"artists"/g; let seen3 = new Set(); let mm3;
        while ((mm3 = re3.exec(html2)) !== null && tracks.length < 200) {
          let title = mm3[1].replace(/\\/g, "").trim(); if (!title || title.length < 2) continue;
          if (seen3.has(title.toLowerCase())) continue; seen3.add(title.toLowerCase());
          tracks.push({ title, artist: "Unknown", search: title });
        }
      } catch (e) {}
    }
    if (tracks.length === 0) return res.json({ ok: false, error: "0 songs - Playlist is PRIVATE. Make it PUBLIC: Spotify App > Playlist > 3 dots > Make Public. ID: " + pid });
    let final = []; let seenF = new Set();
    for (let t of tracks) { let k = t.title.toLowerCase() + "|" + t.artist.toLowerCase(); if (seenF.has(k)) continue; seenF.add(k); final.push(t); }
    let out = { ok: true, id: pid, name, count: final.length, tracks: final, note: "Spotify = Names Only" };
    playlistCache[pid] = out;
    res.json(out);
  } catch (e) { res.json({ ok: false, error: e.message }); }
});

// ================= SEARCH - CHUNK - SMALL & FAST =================
app.get("/search", async (req, res) => {
  try {
    let q = req.query.q || "";
    let page = parseInt(req.query.page || "1");
    let limit = parseInt(req.query.limit || "15");
    if (!q) return res.json({ ok: false, error: "no query" });
    if (limit > 100) limit = 100; if (page < 1) page = 1;
    let cacheKey = q.toLowerCase();
    let all = null;
    if (searchCache[cacheKey] && searchCache[cacheKey].length > 0) { all = searchCache[cacheKey]; }
    else {
      let need = Math.min(Math.max(limit * page, 15), 100);
      let cmd = `yt-dlp "ytsearch${need}:${esc(q)}" --flat-playlist --dump-json --no-playlist --skip-download --no-warnings --quiet 2>/dev/null`;
      let r = await run(cmd, 15000);
      if (!r.ok) return res.json({ ok: false, error: "Search failed - try again" });
      all = []; let seen = new Set();
      for (let line of r.out.trim().split("\n")) {
        if (!line.trim().startsWith("{")) continue;
        try {
          let j = JSON.parse(line); let id = j.id;
          if (!id || id.length !== 11) continue; if (seen.has(id)) continue; seen.add(id);
          let title = j.title || q; let dur = j.duration || 0;
          if ((j.url || "").includes("/shorts/")) continue;
          if (title.toLowerCase().includes("#shorts") && dur < 70) continue;
          if (dur > 0 && dur < 30) continue;
          all.push({ id, title, thumb: j.thumbnail || `https://i.ytimg.com/vi/${id}/hqdefault.jpg`, url: `https://www.youtube.com/watch?v=${id}`, duration: dur, type: "VIDEO" });
        } catch (e) {}
      }
      searchCache[cacheKey] = all;
      setTimeout(() => { delete searchCache[cacheKey]; }, 10 * 60 * 1000);
    }
    let start = (page - 1) * limit; let end = start + limit; let chunk = all.slice(start, end);
    res.json({ ok: true, query: q, page, limit, count: chunk.length, totalFound: all.length, hasMore: end < all.length, nextPage: end < all.length ? page + 1 : null, results: chunk, note: "Chunk - No Shorts" });
  } catch (e) { res.json({ ok: false, error: e.message }); }
});

// ================= AUDIO - STREAM ONLY - NO DOWNLOAD =================
app.get("/audio", async (req, res) => {
  try {
    let id = req.query.id || "";
    if (!id || id.length !== 11) return res.json({ ok: false, error: "Invalid video id" });
    if (audioCache[id]) return res.json({ ok: true, id, audioUrl: audioCache[id], quality: "BEST - Cached - Instant", cached: true });
    let videoUrl = `https://www.youtube.com/watch?v=${id}`;
    let cmd = `yt-dlp -g -f "251/140/bestaudio/best" --no-playlist --no-warnings --quiet "${videoUrl}"`;
    let r = await run(cmd, 10000);
    if (!r.ok || !r.out.trim().startsWith("http")) {
      let r2 = await run(`yt-dlp -g -f "bestaudio/best" --no-playlist --quiet "${videoUrl}"`, 10000);
      if (!r2.ok || !r2.out.trim().startsWith("http")) return res.json({ ok: false, error: "Audio failed" });
      r = r2;
    }
    let audioUrl = r.out.trim().split("\n")[0];
    audioCache[id] = audioUrl;
    setTimeout(() => { delete audioCache[id]; }, 5 * 60 * 60 * 1000);
    res.json({ ok: true, id, audioUrl, quality: "BEST - Opus 251 - Stream Only", cached: false });
  } catch (e) { res.json({ ok: false, error: e.message }); }
});

// ================= PREFETCH =================
app.get("/prefetch", async (req, res) => {
  try {
    let ids = (req.query.ids || "").split(",").filter(x => x.length === 11);
    let done = [];
    await Promise.all(ids.map(async (id) => {
      if (audioCache[id]) { done.push(id); return; }
      let r = await run(`yt-dlp -g -f "251/140/bestaudio/best" --no-playlist --quiet "https://www.youtube.com/watch?v=${id}"`, 10000);
      if (r.ok && r.out.trim().startsWith("http")) { audioCache[id] = r.out.trim().split("\n")[0]; done.push(id); }
    }));
    res.json({ ok: true, prefetched: done, totalCached: Object.keys(audioCache).length });
  } catch (e) { res.json({ ok: false, error: e.message }); }
});

// ================= PLAY - 1 CALL: Search + Audio =================
app.get("/play", async (req, res) => {
  try {
    let q = req.query.q || "";
    if (!q) return res.json({ ok: false, error: "no query" });
    let cacheKey = q.toLowerCase();
    let topId = null, topTitle = q, topThumb = "";
    if (searchCache[cacheKey] && searchCache[cacheKey][0]) { topId = searchCache[cacheKey][0].id; topTitle = searchCache[cacheKey][0].title; topThumb = searchCache[cacheKey][0].thumb; }
    else {
      let cmd = `yt-dlp "ytsearch5:${esc(q)}" --flat-playlist --dump-json --no-playlist --skip-download --quiet 2>/dev/null`;
      let r = await run(cmd, 12000);
      if (!r.ok) return res.json({ ok: false, error: "Search failed" });
      // Pick best match from 5, not just first
      let best = null, bestScore = -1;
      for (let line of r.out.trim().split("\n")) {
        if (!line.trim().startsWith("{")) continue;
        try {
          let j = JSON.parse(line); let id = j.id; if (!id || id.length !== 11) continue;
          let t = (j.title || "").toLowerCase(); let qq = q.toLowerCase();
          let words = qq.split(" ").filter(w => w.length > 2); let m = words.filter(w => t.includes(w)).length;
          let sc = words.length ? m / words.length : 0;
          if (t.includes("shorts")) sc -= 1; if (t.includes("live")) sc -= 0.2; if (t.includes("remix")) sc -= 0.2;
          if (sc > bestScore) { bestScore = sc; best = j; }
        } catch (e) {}
      }
      if (!best) return res.json({ ok: false, error: "Not found" });
      topId = best.id; topTitle = best.title; topThumb = best.thumbnail || `https://i.ytimg.com/vi/${topId}/hqdefault.jpg`;
    }
    if (!topId) return res.json({ ok: false, error: "Not found" });
    if (audioCache[topId]) return res.json({ ok: true, query: q, id: topId, title: topTitle, thumb: topThumb, audioUrl: audioCache[topId], cached: true, quality: "BEST - Instant" });
    let r2 = await run(`yt-dlp -g -f "251/140/bestaudio/best" --no-playlist --quiet "https://www.youtube.com/watch?v=${topId}"`, 10000);
    if (!r2.ok) return res.json({ ok: false, error: "Audio failed" });
    let audioUrl = r2.out.trim().split("\n")[0];
    audioCache[topId] = audioUrl;
    res.json({ ok: true, query: q, id: topId, title: topTitle, thumb: topThumb, audioUrl, cached: false, quality: "BEST - Opus 251 - Stream Only" });
  } catch (e) { res.json({ ok: false, error: e.message }); }
});

app.listen(PORT, "0.0.0.0", () => {
  console.log(`BlackStrings FAST Server ON http://0.0.0.0:${PORT}`);
  console.log(`Mode: STREAM ONLY - NO DOWNLOAD - yt-dlp -g`);
});
