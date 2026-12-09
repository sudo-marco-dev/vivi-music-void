/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.connect

object ViviConnectWebUi {
    fun buildHtml(deviceName: String): String = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover"/>
<title>${escapeHtml(deviceName)} · Vivi Connect</title>
<style>
  :root {
    --bg: #0b0d10;
    --card: #151921;
    --card-hi: #1e2430;
    --accent: #1ed760;
    --text: #f3f5f8;
    --muted: #98a2b3;
    --border: rgba(255,255,255,0.08);
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  body {
    margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg); color: var(--text);
    display: flex; justify-content: center; min-height: 100vh; padding: 16px;
  }
  .wrap { width: 100%; max-width: 520px; display: flex; flex-direction: column; gap: 14px; padding-bottom: 36px; }
  .header { display: flex; align-items: center; justify-content: space-between; padding: 4px 2px; }
  .badge { display: inline-flex; align-items: center; gap: 8px; background: rgba(30,215,96,0.14); color: var(--accent); padding: 6px 12px; border-radius: 999px; font-size: 13px; font-weight: 600; }
  .dot { width: 8px; height: 8px; border-radius: 50%; background: var(--accent); }
  .card { background: var(--card); border: 1px solid var(--border); border-radius: 18px; padding: 16px; }
  .now { display: flex; gap: 14px; align-items: center; }
  .art { width: 76px; height: 76px; border-radius: 12px; background: var(--card-hi); object-fit: cover; flex-shrink: 0; }
  .meta { min-width: 0; flex: 1; }
  .title { font-size: 17px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .artist { font-size: 14px; color: var(--muted); margin-top: 3px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .controls { display: flex; align-items: center; justify-content: center; gap: 18px; margin-top: 16px; }
  button {
    border: none; background: transparent; color: var(--text); cursor: pointer;
    display: inline-flex; align-items: center; justify-content: center; border-radius: 999px;
  }
  .btn-icon { width: 42px; height: 42px; background: var(--card-hi); font-size: 18px; }
  .btn-play { width: 56px; height: 56px; background: #fff; color: #000; font-size: 22px; font-weight: 700; }
  .seek-row, .vol-row { display: flex; align-items: center; gap: 10px; margin-top: 14px; font-size: 12px; color: var(--muted); }
  input[type=range] { flex: 1; accent-color: var(--accent); height: 6px; }
  .search-box { display: flex; gap: 8px; }
  .search-box input {
    flex: 1; background: var(--card-hi); border: 1px solid var(--border); border-radius: 999px;
    padding: 10px 14px; color: var(--text); font-size: 14px; outline: none;
  }
  .search-box button { background: var(--accent); color: #000; font-weight: 700; padding: 0 16px; font-size: 13px; }
  .list { display: flex; flex-direction: column; gap: 6px; max-height: 300px; overflow-y: auto; margin-top: 10px; }
  .row {
    display: flex; align-items: center; gap: 10px; padding: 8px; border-radius: 12px;
    background: rgba(255,255,255,0.02); cursor: pointer;
  }
  .row.active { background: rgba(30,215,96,0.14); }
  .row img { width: 42px; height: 42px; border-radius: 8px; object-fit: cover; background: var(--card-hi); }
  .row-text { flex: 1; min-width: 0; }
  .row-title { font-size: 14px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .row-sub { font-size: 12px; color: var(--muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .pill-btn { background: var(--card-hi); color: var(--text); padding: 6px 10px; font-size: 12px; border-radius: 999px; }
  .pin-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.82); display: none; align-items: center; justify-content: center; padding: 20px; z-index: 20; }
  .pin-box { width: 100%; max-width: 340px; background: var(--card); border: 1px solid var(--border); border-radius: 20px; padding: 20px; text-align: center; }
  .pin-box input { width: 100%; margin: 12px 0; padding: 12px; border-radius: 12px; border: 1px solid var(--border); background: var(--card-hi); color: var(--text); font-size: 20px; text-align: center; letter-spacing: 6px; }
  .pin-box button { width: 100%; background: var(--accent); color: #000; padding: 12px; font-weight: 700; font-size: 15px; border-radius: 12px; }
</style>
</head>
<body>
<div class="wrap">
  <div class="header">
    <div class="badge"><span class="dot"></span><span id="devName">${escapeHtml(deviceName)}</span></div>
    <span id="connStatus" style="font-size:12px;color:var(--muted);">Connecting…</span>
  </div>

  <div class="card">
    <div class="now">
      <img id="art" class="art" src="" alt=""/>
      <div class="meta">
        <div id="title" class="title">Nothing playing</div>
        <div id="artist" class="artist">Pick a song or search below</div>
      </div>
      <button class="btn-icon" id="likeBtn" onclick="sendCmd({type:'TOGGLE_LIKE'})" title="Like">♡</button>
    </div>

    <div class="seek-row">
      <span id="posTxt">0:00</span>
      <input id="seekBar" type="range" min="0" max="1000" value="0"/>
      <span id="durTxt">0:00</span>
    </div>

    <div class="controls">
      <button class="btn-icon" id="shufBtn" onclick="sendCmd({type:'SET_SHUFFLE',enabled:!state.shuffleEnabled})">🔀</button>
      <button class="btn-icon" onclick="sendCmd({type:'SKIP_PREV'})">⏮</button>
      <button class="btn-play" id="playBtn" onclick="sendCmd({type:'TOGGLE_PLAY_PAUSE'})">▶</button>
      <button class="btn-icon" onclick="sendCmd({type:'SKIP_NEXT'})">⏭</button>
      <button class="btn-icon" id="repBtn" onclick="sendCmd({type:'CYCLE_REPEAT'})">🔁</button>
    </div>

    <div class="vol-row">
      <button class="pill-btn" id="muteBtn" onclick="sendCmd({type:'TOGGLE_MUTE'})">🔊</button>
      <input id="volBar" type="range" min="0" max="100" value="100"/>
      <span id="volTxt">100%</span>
    </div>
  </div>

  <div class="card">
    <form class="search-box" onsubmit="doSearch(event)">
      <input id="searchInput" type="search" placeholder="Search songs to play or queue…"/>
      <button type="submit">Search</button>
    </form>
    <div id="searchList" class="list" style="display:none;"></div>
  </div>

  <div class="card">
    <div style="display:flex;justify-content:space-between;align-items:center;">
      <strong id="queueHeader" style="font-size:15px;">Queue</strong>
    </div>
    <div id="queueList" class="list"></div>
  </div>
</div>

<div id="pinModal" class="pin-overlay">
  <div class="pin-box">
    <div style="font-size:18px;font-weight:700;">Enter Pairing PIN</div>
    <div id="pinErr" style="font-size:13px;color:var(--muted);margin-top:6px;">Check the Vivi Connect panel on this device</div>
    <input id="pinInput" type="tel" maxlength="6" placeholder="0000"/>
    <button onclick="submitPin()">Pair Device</button>
  </div>
</div>

<script>
const params = new URLSearchParams(location.search);
let token = params.get('t') || '';
let state = {};
let ws = null;
let seeking = false;
let volDragging = false;
let rafId = null;

function fmt(ms) {
  const s = Math.max(0, Math.floor((ms || 0) / 1000));
  const m = Math.floor(s / 60);
  const r = s % 60;
  return m + ':' + (r < 10 ? '0' : '') + r;
}

function esc(str) {
  return String(str || '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
}

function sendCmd(obj) {
  if (ws && ws.readyState === 1) ws.send(JSON.stringify(obj));
}

function connectWs(pin) {
  const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
  ws = new WebSocket(proto + '//' + location.host + '/ws');
  ws.onopen = () => {
    document.getElementById('connStatus').textContent = 'Connected';
    sendCmd({ type: 'AUTH', token: token, pin: pin || '', clientName: 'Web Remote' });
  };
  ws.onclose = () => {
    document.getElementById('connStatus').textContent = 'Reconnecting…';
    setTimeout(() => connectWs(pin), 2000);
  };
  ws.onmessage = (ev) => {
    const env = JSON.parse(ev.data);
    if (env.type === 'AUTH_REQUIRED' || env.type === 'AUTH_ERROR') {
      document.getElementById('pinModal').style.display = 'flex';
      if (env.message) document.getElementById('pinErr').textContent = env.message;
    } else if (env.type === 'AUTH_OK') {
      document.getElementById('pinModal').style.display = 'none';
      if (env.state) applyState(env.state);
    } else if (env.type === 'STATE' && env.state) {
      applyState(env.state);
    } else if (env.type === 'SEARCH_RESULTS') {
      renderSearch(env.searchResults || []);
    }
  };
}

function submitPin() {
  const pin = document.getElementById('pinInput').value.trim();
  sendCmd({ type: 'AUTH', token: token, pin: pin, clientName: 'Web Remote' });
}

function applyState(s) {
  state = s;
  document.getElementById('devName').textContent = s.deviceName || 'ViviMusic';
  document.getElementById('title').textContent = s.title || 'Nothing playing';
  document.getElementById('artist').textContent = s.artists || '';
  document.getElementById('art').src = s.thumbnailUrl || '';
  document.getElementById('playBtn').textContent = s.isPlaying ? '⏸' : '▶';
  document.getElementById('likeBtn').textContent = s.isLiked ? '♥' : '♡';
  document.getElementById('likeBtn').style.color = s.isLiked ? 'var(--accent)' : 'var(--text)';
  document.getElementById('shufBtn').style.color = s.shuffleEnabled ? 'var(--accent)' : 'var(--muted)';
  document.getElementById('repBtn').style.color = s.repeatMode > 0 ? 'var(--accent)' : 'var(--muted)';
  document.getElementById('muteBtn').textContent = s.isMuted ? '🔇' : '🔊';
  if (!volDragging) {
    const pct = Math.round((s.isMuted ? 0 : (s.volume || 0)) * 100);
    document.getElementById('volBar').value = pct;
    document.getElementById('volTxt').textContent = pct + '%';
  }
  renderQueue(s.queue || [], s.currentIndex);
}

function tickSeek() {
  if (!seeking && state.durationMs > 0) {
    const elapsed = state.isPlaying ? Math.max(0, Date.now() - (state.timestampEpochMs || Date.now())) : 0;
    const pos = Math.min(state.durationMs, (state.positionMs || 0) + elapsed);
    document.getElementById('posTxt').textContent = fmt(pos);
    document.getElementById('durTxt').textContent = fmt(state.durationMs);
    document.getElementById('seekBar').max = state.durationMs;
    document.getElementById('seekBar').value = pos;
  }
  rafId = requestAnimationFrame(tickSeek);
}

function renderQueue(items, curIdx) {
  const el = document.getElementById('queueList');
  document.getElementById('queueHeader').textContent = 'Queue (' + items.length + ')';
  el.innerHTML = items.map((q, idx) =>
    '<div class="row' + (idx === curIdx ? ' active' : '') + '" onclick="sendCmd({type:\'JUMP_TO_QUEUE_INDEX\',index:' + idx + '})">' +
    '<img src="' + esc(q.thumbnailUrl || '') + '" alt=""/>' +
    '<div class="row-text"><div class="row-title">' + esc(q.title) + '</div>' +
    '<div class="row-sub">' + esc((q.artists || []).map(a => a.name).join(', ')) + '</div></div>' +
    (idx !== curIdx ? '<button class="pill-btn" onclick="event.stopPropagation();sendCmd({type:\'REMOVE_QUEUE_ITEM\',index:' + idx + '})">✕</button>' : '') +
    '</div>'
  ).join('');
}

function doSearch(ev) {
  ev.preventDefault();
  const q = document.getElementById('searchInput').value.trim();
  if (!q) return;
  sendCmd({ type: 'SEARCH_YTM', query: q });
}

function renderSearch(list) {
  const el = document.getElementById('searchList');
  el.style.display = list.length ? 'flex' : 'none';
  el.innerHTML = list.map((item, i) =>
    '<div class="row" onclick="playSearchItem(' + i + ')">' +
    '<img src="' + esc(item.thumbnailUrl || '') + '" alt=""/>' +
    '<div class="row-text"><div class="row-title">' + esc(item.title) + '</div>' +
    '<div class="row-sub">' + esc(item.artists) + '</div></div>' +
    '<button class="pill-btn" onclick="event.stopPropagation();queueSearchItem(' + i + ')">+ Queue</button>' +
    '</div>'
  ).join('');
  window._lastSearch = list;
}

function playSearchItem(i) {
  const item = window._lastSearch[i];
  if (!item) return;
  sendCmd({ type: 'PLAY_SONG', song: toQueueItem(item) });
}
function queueSearchItem(i) {
  const item = window._lastSearch[i];
  if (!item) return;
  sendCmd({ type: 'ADD_TO_QUEUE', song: toQueueItem(item) });
}
function toQueueItem(item) {
  return {
    id: item.id, title: item.title,
    artists: [{ name: item.artists }],
    durationSec: item.durationSec || 0,
    thumbnailUrl: item.thumbnailUrl, explicit: !!item.explicit
  };
}

const sb = document.getElementById('seekBar');
sb.addEventListener('input', () => { seeking = true; document.getElementById('posTxt').textContent = fmt(Number(sb.value)); });
sb.addEventListener('change', () => { seeking = false; sendCmd({ type: 'SEEK_TO', positionMs: Number(sb.value) }); });

const vb = document.getElementById('volBar');
vb.addEventListener('input', () => {
  volDragging = true;
  document.getElementById('volTxt').textContent = vb.value + '%';
  sendCmd({ type: 'SET_VOLUME', volume: Number(vb.value) / 100.0 });
});
vb.addEventListener('change', () => { volDragging = false; });

connectWs('');
tickSeek();
</script>
</body>
</html>"""

    private fun escapeHtml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '&' -> append("&amp;")
                '"' -> append("&quot;")
                else -> append(ch)
            }
        }
    }
}
