// Hours of the Fallen — online server.
// Serves the game's files and runs every online match. The server holds the whole match: decks,
// hands, health, the clock and the random numbers. Each player is only ever sent what they may see,
// and only sends back what they intend; the server checks every intent against the rules.
'use strict';
const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { WebSocketServer } = require('ws');
const { makeEngine } = require('./engine');

const PORT = Number(process.env.PORT) || 8080;
const PUBLIC = path.join(__dirname, 'public');
const TURN_SECS = Number(process.env.TURN_SECS) || 90;   // time to lay the cards each turn
const SHOW_GRACE = 35;                                    // seconds for the reveal before the clock runs
const AWAY_SECS = Number(process.env.AWAY_SECS) || 120;  // a dropped player's seat is kept this long
const ROOM_TTL = 30 * 60 * 1000;                          // an unfilled room closes after this

const E = makeEngine(PUBLIC, 'vi');
const EN = makeEngine(PUBLIC, 'en'); // the same rules again, to write each turn's story in English for English players

// ---------------------------------------------------------------- static files
const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css', '.mp3': 'audio/mpeg', '.woff2': 'font/woff2', '.png': 'image/png', '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.webp': 'image/webp', '.ico': 'image/x-icon', '.svg': 'image/svg+xml', '.json': 'application/json', '.yaml': 'text/plain; charset=utf-8', '.md': 'text/plain; charset=utf-8' };
const server = http.createServer((req, res) => {
  const url = new URL(req.url, 'http://x');
  if (url.pathname === '/healthz') { res.writeHead(200, { 'content-type': 'text/plain', 'cache-control': 'no-store', 'access-control-allow-origin': '*' }); res.end('hotf-ok'); return; }
  let rel = decodeURIComponent(url.pathname); if (rel === '/' || rel === '') rel = '/index.html';
  const file = path.normalize(path.join(PUBLIC, rel));
  if (!file.startsWith(PUBLIC + path.sep)) { res.writeHead(403); res.end(); return; }
  fs.stat(file, (err, st) => {
    if (err || !st.isFile()) { res.writeHead(404, { 'content-type': 'text/plain' }); res.end('Không tìm thấy'); return; }
    const ext = path.extname(file).toLowerCase();
    res.writeHead(200, { 'content-type': MIME[ext] || 'application/octet-stream', 'content-length': st.size, 'cache-control': ext === '.html' || ext === '.js' ? 'no-cache' : 'public, max-age=86400' });
    fs.createReadStream(file).pipe(res);
  });
});

// ---------------------------------------------------------------- players, rooms, matches
const players = new Map(); // token -> player
const rooms = new Map();   // code -> { code, host, created }
const matches = new Map(); // id -> match
let queue = [];            // players waiting for a quick match

const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const newCode = () => { let c; do { c = Array.from({ length: 6 }, () => CODE_CHARS[crypto.randomInt(CODE_CHARS.length)]).join(''); } while (rooms.has(c)); return c; };
const cleanName = (s, lang) => (String(s || '').replace(/[\u0000-\u001f\u007f<>]/g, '').trim().slice(0, 20)) || `${lang === 'en' ? 'Summoner' : 'Người gọi'} ${crypto.randomInt(1000, 9999)}`;
const cleanLang = l => (l === 'en' ? 'en' : 'vi');
const send = (p, msg) => { if (p && p.ws && p.ws.readyState === 1) p.ws.send(JSON.stringify(msg)); };

// Work inside one match: its own random seed and card counter are loaded into the shared engine.
function withMatch(m, fn) { E.setSeed(m.seed); E.setUid(m.uid); try { return fn(); } finally { m.seed = E.getSeed(); m.uid = E.getUid(); } }

// ---------------------------------------------------------------- what each side may see
const card = c => ({ uid: c.uid, id: c.id });
function pubPlayer(P) {
  return { hp: P.hp, maxHp: P.maxHp, st: JSON.parse(JSON.stringify(P.st)), spirit: P.spirit ? { ...P.spirit, card: P.spirit.card ? card(P.spirit.card) : null } : null,
    summoned: P.summoned, dukes: P.dukes, dealtLast: P.dealtLast, tookLast: P.tookLast, placedLast: P.placedLast, handStart: P.handStart,
    stolenFrom: P.stolenFrom.slice(), peekAll: false, peekN: 0, blinded: P.blinded, barren: P.barren, sealCd: P.sealCd || 0, sealId: null, sealAny: false, spiritOffer: null, deck: P.deck.length };
}
function viewOf(m, s) {
  const G = m.G, me = G.p[s], op = G.p[1 - s], shown = new Set(m.shown ? m.shown[s] : []);
  return {
    hour: G.hour, turn: G.turn,
    me: { ...pubPlayer(me), hand: me.hand.map(card), items: me.items.map(it => ({ id: it.id, card: card(it.card), active: it.active })) },
    op: { ...pubPlayer(op), hand: op.hand.map(c => shown.has(c.uid) ? card(c) : { uid: c.uid, id: '?' }), items: op.items.map(it => ({ id: '?', card: { uid: it.card.uid, id: '?' }, active: it.active })) },
    shown: [...shown],
  };
}
// Records and plays are written from side 0's seat; the player on side 1 sees them turned round.
const flipEntry = (e, s) => (s === 0 ? e : { ...e, s: 1 - e.s, ...(e.to !== undefined ? { to: 1 - e.to } : {}), hp: [e.hp[1], e.hp[0]] });
const playOut = x => ({ card: card(x.card), ab: x.ab, slot: x.slot, tgt: x.tgt, seal: !!x.seal, failed: !!x.failed, bounced: !!x.bounced, cancelled: !!x.cancelled });

// ---------------------------------------------------------------- a turn
function startTurn(m) {
  const G = m.G;
  m.phase = 'plan'; m.drafts = [null, null]; m.ready = [false, false]; m.swaps = [E.tune.swapsPerTurn, E.tune.swapsPerTurn];
  for (const P of G.p) P.handStart = P.hand.length;
  // what each side sees of the other's hand this turn (a peek from last turn, the wind spirit)
  m.shown = [0, 1].map(s => {
    const P = G.p[s], O = G.p[1 - s], out = new Set();
    if (P.peekAll && !P.blinded) O.hand.forEach(c => out.add(c.uid));
    const n = P.blinded ? 0 : P.peekN + (E.spiritOn(P, 'wind') ? 1 : 0);
    const hidden = O.hand.filter(c => !out.has(c.uid)).sort(() => E.rng() - 0.5);
    for (let i = 0; i < n && i < hidden.length; i++) out.add(hidden[i].uid);
    return [...out];
  });
  for (const P of G.p) { P.peekAll = false; P.peekN = 0; }
  const now = Date.now();
  m.deadline = [now + (TURN_SECS + SHOW_GRACE) * 1000, now + (TURN_SECS + SHOW_GRACE) * 1000];
}
// What a side asked for, checked against its hand and the rules; anything wrong is dropped.
function cleanDraft(m, s, d) {
  const G = m.G, P = G.p[s], O = G.p[1 - s], out = { slots: [], item: null, spirit: null, spAb: 0 };
  if (!d || typeof d !== 'object') return out;
  const inHand = uid => P.hand.find(c => c.uid === uid), used = new Set();
  const nSlots = E.slotsOf(P), nFoe = E.slotsOf(O);
  let sealUsed = false;
  (Array.isArray(d.slots) ? d.slots : []).slice(0, nSlots).forEach((x, k) => {
    if (!x) return;
    const c = inHand(x.uid); if (!c || used.has(c.uid) || E.cardKind(c) !== 'demon') return;
    const abil = E.D[c.id].abil, ab = Number.isInteger(x.ab) && x.ab >= 0 && x.ab < abil.length ? x.ab : 0;
    const tgt = E.TARGETED.has(abil[ab].fx) ? (Number.isInteger(x.tgt) && x.tgt >= 0 && x.tgt < nFoe ? x.tgt : 0) : undefined;
    const seal = !!x.seal && !sealUsed && (P.sealCd || 0) <= 0 && E.hasTimeCond(E.D[c.id]); if (seal) sealUsed = true;
    used.add(c.uid); out.slots.push({ card: c, ab, slot: k, tgt, seal });
  });
  if (d.item != null) { const c = inHand(d.item); if (c && !used.has(c.uid) && E.cardKind(c) === 'item') { out.item = c; used.add(c.uid); } }
  if (d.spirit != null) { const c = inHand(d.spirit); if (c && !used.has(c.uid) && E.cardKind(c) === 'spirit') { out.spirit = c; used.add(c.uid); } }
  const spId = out.spirit ? E.spOf(out.spirit) : P.spirit ? P.spirit.id : null;
  if (spId) out.spAb = Number.isInteger(d.spAb) && d.spAb >= 0 && d.spAb < E.SPIRITS[spId].abil.length ? d.spAb : 0;
  return out;
}
function verdict(G, s) { const a = G.p[s].hp > 0, b = G.p[1 - s].hp > 0; return a && b ? null : !a && !b ? 'draw' : a ? 'win' : 'lose'; }
// The turn's story in English: the same turn replayed on a copy taken before it, with the same dice,
// in the English sandbox. Only its logs are kept; the match itself lives in the Vietnamese one.
function englishStory(snap, d) {
  EN.setSeed(snap.seed); EN.setUid(snap.uid);
  const G = snap.G, P = G.p, byUid = new Map();
  for (const s of [0, 1]) for (const c of P[s].hand) byUid.set(c.uid, c);
  const card = c => (c ? byUid.get(c.uid) : null);
  const dd = d.map(x => ({ slots: x.slots.map(y => ({ ...y, card: card(y.card) })), item: card(x.item), spirit: card(x.spirit), spAb: x.spAb }));
  if (dd.some(x => x.slots.some(y => !y.card))) return null;
  for (const s of [0, 1]) { const used = new Set([...dd[s].slots.map(x => x.card.uid), dd[s].item && dd[s].item.uid, dd[s].spirit && dd[s].spirit.uid].filter(Boolean)); P[s].hand = P[s].hand.filter(c => !used.has(c.uid)); P[s].sealId = null; }
  const plays = dd.map(x => x.slots), log = [], endLog = [];
  for (const s of [0, 1]) { if (dd[s].spirit) EN.placeSpirit(G, s, dd[s].spirit, dd[s].spAb, log); else if (P[s].spirit) P[s].spirit.ab = dd[s].spAb; }
  EN.resolveTurn(G, plays, EN.rng, log);
  for (const s of [0, 1]) if (dd[s].item) EN.placeItem(P[s], dd[s].item, EN.rng);
  if (!verdict(G, 0)) EN.endTurn(G, plays, EN.rng, endLog);
  return { log, endLog, hp: [P[0].hp, P[1].hp] };
}
function resolve(m) {
  const snap = m.players.some(p => p.lang === 'en') ? { G: structuredClone(m.G), seed: m.seed, uid: m.uid } : null;
  withMatch(m, () => {
    const G = m.G, P = G.p, d = [0, 1].map(s => cleanDraft(m, s, m.drafts[s]));
    // the plays as chosen, before this turn's effects change them (a flip rewrites x.ab), for the English replay
    const dPlain = snap ? d.map(x => ({ slots: x.slots.map(y => ({ ...y, card: { uid: y.card.uid } })), item: x.item && { uid: x.item.uid }, spirit: x.spirit && { uid: x.spirit.uid }, spAb: x.spAb })) : null;
    for (const s of [0, 1]) { const used = new Set([...d[s].slots.map(x => x.card.uid), d[s].item && d[s].item.uid, d[s].spirit && d[s].spirit.uid].filter(Boolean)); P[s].hand = P[s].hand.filter(c => !used.has(c.uid)); P[s].sealId = null; }
    const plays = d.map(x => x.slots);
    const log = [];
    for (const s of [0, 1]) { if (d[s].spirit) E.placeSpirit(G, s, d[s].spirit, d[s].spAb, log); else if (P[s].spirit) P[s].spirit.ab = d[s].spAb; }
    E.resolveTurn(G, plays, E.rng, log);
    for (const s of [0, 1]) if (d[s].item) E.placeItem(P[s], d[s].item, E.rng);
    const mid = [viewOf(m, 0), viewOf(m, 1)];
    const endLog = [];
    let over = verdict(G, 0);
    if (!over) { E.endTurn(G, plays, E.rng, endLog); over = verdict(G, 0); }
    let en = null;
    if (snap) { try { en = englishStory(snap, dPlain); } catch (e) { console.error('english story', e); } }
    if (en && (en.hp[0] !== G.p[0].hp || en.hp[1] !== G.p[1].hp)) { console.error('english story diverged'); en = null; } // never tell a different story
    if (!over) startTurn(m); else { m.phase = 'over'; m.shown = [[], []]; }
    for (const s of [0, 1]) {
      const p = m.players[s], story = p.lang === 'en' && en ? en : { log, endLog };
      send(p, { t: 'result', plays: [plays[s].map(playOut), plays[1 - s].map(playOut)], log: story.log.map(e => flipEntry(e, s)), endLog: story.endLog.map(e => flipEntry(e, s)),
        mid: mid[s], next: viewOf(m, s), over: over ? verdict(G, s) : null, swapsLeft: m.swaps[s], turnSecs: TURN_SECS });
    }
    if (over) finish(m, null);
  });
}
function finish(m, reason) { m.phase = 'over'; m.endedAt = Date.now(); m.reason = reason; }

// ---------------------------------------------------------------- starting and ending
function startMatch(a, b) {
  const m = { id: crypto.randomUUID(), players: [a, b], seed: crypto.randomInt(1, 2 ** 31 - 1), uid: 1, rematch: [false, false] };
  withMatch(m, () => { m.G = E.newGame(0); startTurn(m); });
  matches.set(m.id, m);
  [a, b].forEach((p, s) => { p.match = m; p.side = s; p.awayAt = null; });
  for (const s of [0, 1]) send(m.players[s], { t: 'start', view: viewOf(m, s), opName: m.players[1 - s].name, swapsLeft: m.swaps[s], turnSecs: TURN_SECS });
  console.log(`match ${m.id.slice(0, 8)} started`); // no player names: the privacy page says they are never stored
}
function endByForfeit(m, loserSide, reason) {
  if (m.phase === 'over') return;
  finish(m, reason);
  for (const s of [0, 1]) send(m.players[s], { t: 'end', result: s === loserSide ? 'lose' : 'win', reason });
}
function leaveEverything(p) {
  queue = queue.filter(q => q !== p);
  for (const [code, r] of rooms) if (r.host === p) rooms.delete(code);
  const m = p.match;
  if (m) {
    if (m.phase !== 'over') endByForfeit(m, p.side, 'surrender');
    const o = m.players[1 - p.side]; if (o && o.match === m && m.rematch[1 - p.side]) send(o, { t: 'rematch', state: 'gone' });
    p.match = null;
  }
}

// ---------------------------------------------------------------- the wire
const wss = new WebSocketServer({ server, path: '/ws', maxPayload: 16 * 1024 });
wss.on('connection', ws => {
  let p = null, tokens = 120, lastFill = Date.now();
  ws.on('message', raw => {
    // at most ~60 messages a second (a person sends a few; this only stops a flood)
    const now = Date.now(); tokens = Math.min(120, tokens + (now - lastFill) * 0.06); lastFill = now; if (--tokens < 0) return;
    let msg; try { msg = JSON.parse(raw); } catch (e) { return; }
    if (!msg || typeof msg.t !== 'string') return;
    if (msg.t === 'hello') {
      const old = typeof msg.token === 'string' && players.get(msg.token);
      if (old) { // the same player again: take the seat back
        if (old.ws && old.ws !== ws) try { old.ws.close(); } catch (e) {}
        p = old; p.ws = ws; if (msg.lang) p.lang = cleanLang(msg.lang); if (msg.name) p.name = cleanName(msg.name, p.lang);
        const m = p.match;
        send(p, { t: 'welcome', token: p.token, name: p.name, inMatch: !!(m && m.phase !== 'over') });
        if (m && m.phase !== 'over') {
          p.awayAt = null; send(m.players[1 - p.side], { t: 'opback' });
          const s = p.side, od = m.drafts[1 - s];
          send(p, { t: 'resume', view: viewOf(m, s), opName: m.players[1 - s].name, ready: m.ready[s], opReady: m.ready[1 - s], opDraft: draftCount(od), draft: m.drafts[s] || null, swapsLeft: m.swaps[s], deadlineMs: Math.max(0, m.deadline[s] - Date.now()), turnSecs: TURN_SECS });
        }
        return;
      }
      const lang = cleanLang(msg.lang);
      p = { token: crypto.randomUUID(), name: cleanName(msg.name, lang), lang, ws, match: null, side: 0, lastEmote: 0 };
      players.set(p.token, p);
      send(p, { t: 'welcome', token: p.token, name: p.name });
      return;
    }
    if (!p) return;
    if (process.env.DEBUG && msg.t !== 'draft') console.log('<', p.name, msg.t, p.match ? p.match.id.slice(0, 8) + ' ' + p.match.phase + ' t' + p.match.G.turn + ' r' + p.match.ready : '-');
    const m = p.match, s = p.side;
    switch (msg.t) {
      case 'name': p.name = cleanName(msg.name); break;
      case 'quick': {
        if (m && m.phase !== 'over') return;
        leaveEverything(p);
        queue = queue.filter(q => q.ws && q.ws.readyState === 1);
        const other = queue.shift();
        if (other && other !== p) startMatch(other, p); else { queue.push(p); send(p, { t: 'queued' }); }
        break;
      }
      case 'create': {
        if (m && m.phase !== 'over') return;
        leaveEverything(p);
        const code = newCode(); rooms.set(code, { code, host: p, created: Date.now() }); send(p, { t: 'room', code });
        break;
      }
      case 'join': {
        if (m && m.phase !== 'over') return;
        const code = String(msg.code || '').toUpperCase().replace(/[^A-Z0-9]/g, '');
        const r = rooms.get(code);
        if (!r || !r.host.ws || r.host.ws.readyState !== 1) { send(p, { t: 'error', msg: p.lang === 'en' ? 'Room not found, or its host has left.' : 'Không tìm thấy phòng này, hoặc chủ phòng đã rời đi.' }); return; }
        if (r.host === p) { send(p, { t: 'room', code }); return; }
        leaveEverything(p); rooms.delete(code); startMatch(r.host, p);
        break;
      }
      case 'cancel': leaveEverything(p); send(p, { t: 'cancelled' }); break;
      case 'leave': leaveEverything(p); break;
      case 'surrender': if (m && m.phase !== 'over') endByForfeit(m, s, 'surrender'); break;
      case 'atplan': if (m && m.phase === 'plan' && !m.ready[s]) { m.deadline[s] = Date.now() + TURN_SECS * 1000; send(p, { t: 'deadline', ms: TURN_SECS * 1000 }); } break;
      case 'swap': {
        if (!m || m.phase !== 'plan' || m.ready[s] || m.swaps[s] <= 0) return;
        withMatch(m, () => {
          const P = m.G.p[s], k = P.hand.findIndex(c => c.uid === msg.uid); if (k < 0) return;
          const c = P.hand.splice(k, 1)[0]; E.intoDeck(P, c, E.rng); E.drawCards(P, 1); m.swaps[s]--;
          send(p, { t: 'hand', hand: P.hand.map(card), deck: P.deck.length, swapsLeft: m.swaps[s] });
        });
        break;
      }
      case 'draft': case 'ready': {
        if (!m || m.phase !== 'plan' || m.ready[s]) return;
        m.drafts[s] = msg.d;
        send(m.players[1 - s], { t: 'opdraft', ...draftCount(msg.d) });
        if (process.env.DEBUG) console.log('ready', m.id.slice(0, 8), s, m.G.turn);
        if (msg.t === 'ready') { m.ready[s] = true; send(m.players[1 - s], { t: 'opready' }); if (m.ready[0] && m.ready[1]) resolve(m); }
        break;
      }
      case 'emote': {
        if (!m || Date.now() - p.lastEmote < 1500) return; p.lastEmote = Date.now();
        const i = Number(msg.i); if (!Number.isInteger(i) || i < 0 || i > 7) return;
        send(p, { t: 'emote', from: 'me', i }); send(m.players[1 - s], { t: 'emote', from: 'op', i });
        break;
      }
      case 'rematch': {
        if (!m || m.phase !== 'over') return;
        const o = m.players[1 - s];
        if (!o || o.match !== m || !o.ws) { send(p, { t: 'rematch', state: 'gone' }); return; }
        m.rematch[s] = true;
        if (m.rematch[1 - s]) { matches.delete(m.id); startMatch(m.players[0], m.players[1]); }
        else { send(p, { t: 'rematch', state: 'waiting' }); send(o, { t: 'rematch', state: 'opwants' }); }
        break;
      }
      case 'ping': send(p, { t: 'pong' }); break;
    }
  });
  ws.on('close', () => {
    if (!p || p.ws !== ws) return;
    p.ws = null;
    queue = queue.filter(q => q !== p);
    for (const [code, r] of rooms) if (r.host === p) rooms.delete(code);
    const m = p.match;
    if (m && m.phase !== 'over') { p.awayAt = Date.now(); send(m.players[1 - p.side], { t: 'opaway', secs: AWAY_SECS }); }
  });
});
const draftCount = d => ({ n: d && Array.isArray(d.slots) ? d.slots.filter(Boolean).length : 0, item: !!(d && d.item != null), spirit: !!(d && d.spirit != null) });

// ---------------------------------------------------------------- the clock
setInterval(() => {
  const now = Date.now();
  for (const [id, m] of matches) {
    if (m.phase === 'plan') {
      for (const s of [0, 1]) if (!m.ready[s] && now > m.deadline[s]) { m.ready[s] = true; send(m.players[1 - s], { t: 'opready' }); send(m.players[s], { t: 'timeup' }); }
      if (m.ready[0] && m.ready[1]) resolve(m);
      for (const s of [0, 1]) { const p = m.players[s]; if (p.awayAt && now - p.awayAt > AWAY_SECS * 1000 && m.phase !== 'over') endByForfeit(m, s, 'away'); }
    }
    if (m.phase === 'over' && now - (m.endedAt || now) > 15 * 60 * 1000) matches.delete(id);
  }
  for (const [code, r] of rooms) if (now - r.created > ROOM_TTL) rooms.delete(code);
  for (const [token, p] of players) if (!p.ws && (!p.match || p.match.phase === 'over') && now - (p.awayAt || 0) > 30 * 60 * 1000) players.delete(token);
}, 1000);

server.listen(PORT, () => console.log(`Hours of the Fallen: http://localhost:${PORT}`));
