// Computer vs computer, both sides the same AI, headless. Checks the game's invariants every turn and,
// with --report, measures each demon: how often it is summoned and its immediate worth (the HP swing of
// the turn with it on the table minus the swing with its slot empty, same cards and dice).
// Usage: node tests/sim.js [games=40] [level=2 (0 Easy … 3 Expert)] [--report] [--json]
// Exit code 1 on any broken invariant or script error.
const args = process.argv.slice(2), num = args.filter(a => !a.startsWith('--'));
global.__SIM = { N: +(num[0] || 40), LV: +(num[1] ?? 2), report: args.includes('--report'), json: args.includes('--json') };
require('./lib/load.js')(`
const { N, LV } = __SIM, OFF = +(process.env.SIM_OFFSET || 0), REPORT = __SIM.report || __SIM.json;
const st = {}; for (const id of DEMON_IDS) st[id] = { hand: 0, legal: 0, played: 0, failed: 0, ok: 0, swing: 0, neg: 0, atk: 0, usedG: 0, winG: 0 };
let games = 0, wins = [0, 0], draws = 0, turns = 0, checks = 0;
const swingOf = (G, s) => G.p[1 - s].hp - G.p[s].hp;
// Both sides plan from the same table, before either lays anything down (as in a real turn, where the
// machine plans while the player is still choosing); only then are the plans carried out.
function planSide(G, s) { const P = G.p[s]; G.diff = LV; P.aiSeen = aiPeek(G, s); return aiPlan(G, s); }
function applyPlan(G, s, pl) {
  const P = G.p[s];
  for (const c of pl.items) P.hand.splice(P.hand.indexOf(c), 1);
  for (const x of pl.plays) P.hand.splice(P.hand.indexOf(x.card), 1);
  if (pl.spirit) P.hand.splice(P.hand.indexOf(pl.spirit), 1);
  for (const c of pl.swaps || []) if (P.hand.includes(c)) { P.hand.splice(P.hand.indexOf(c), 1); intoDeck(P, c, rng); drawCards(P, 1); }
  return pl;
}
function invariants(G) {
  const seen = new Set(); let n = 0;
  if (G.p[0].deck !== G.p[1].deck) throw new Error('decks not shared');
  for (const c of G.p[0].deck) if (isSpiritCard(c)) throw new Error('familiar card in the deck');
  for (const c of [...G.p[0].deck, ...G.p[0].hand, ...G.p[1].hand, ...G.p[0].items.map(i => i.card), ...G.p[1].items.map(i => i.card)]) {
    if (isSpiritCard(c)) continue; if (seen.has(c.uid)) throw new Error('duplicate card ' + c.id); seen.add(c.uid); n++;
  }
  if (n !== DEMON_IDS.length + DECK_ITEMS.length * tune.itemCopies) throw new Error('card count ' + n);
  for (const P of G.p) {
    if (P.hp > P.maxHp) throw new Error('hp over max'); if (P.spirit && P.spirit.left > tune.spiritTurns) throw new Error('familiar stays too long');
    if (P.sealCd < 0) throw new Error('seal cooldown below 0'); if (!Number.isFinite(P.hp)) throw new Error('hp not a number');
  }
  checks++;
}
for (let g = 0; g < N; g++) {
  CONFIG.seed = 5000 + (g + OFF) * 7919; reset(LV); const G = state.G;
  for (const c of state.ai.items) G.p[1].hand.push(c); for (const x of state.ai.plays) G.p[1].hand.push(x.card); if (state.ai.spirit) G.p[1].hand.push(state.ai.spirit);
  const used = [new Set(), new Set()]; let t = 0;
  while (t < 80) {
    t++;
    if (REPORT) for (const s of [0, 1]) for (const c of G.p[s].hand) if (D[c.id]) { st[c.id].hand++; if (condsOk(G, s, c.id, 'any')) st[c.id].legal++; }
    const pls = [planSide(G, 0), planSide(G, 1)]; applyPlan(G, 0, pls[0]); applyPlan(G, 1, pls[1]);
    for (const P of G.p) { P.peekAll = false; P.peekN = 0; }
    for (const s of [0, 1]) { if (pls[s].spirit) placeSpirit(G, s, pls[s].spirit, pls[s].spAb, null); else if (G.p[s].spirit) G.p[s].spirit.ab = pls[s].spAb; }
    const plays = pls.map(p => p.plays.map((x, i) => ({ card: x.card, ab: x.ab, slot: i, tgt: x.tgt, seal: !!x.seal })));
    const cf = [];
    if (REPORT) {
      const seed0 = seed;
      for (const s of [0, 1]) for (let i = 0; i < plays[s].length; i++) {
        const W = structuredClone({ G, plays }); seed = seed0;
        const b0 = swingOf(W.G, s); resolveTurn(W.G, W.plays, rng, null); const withIt = swingOf(W.G, s) - b0;
        const V = structuredClone({ G, plays }); seed = seed0; V.plays[s].splice(i, 1);
        const b1 = swingOf(V.G, s); resolveTurn(V.G, V.plays, rng, null); const without = swingOf(V.G, s) - b1;
        cf.push({ s, i, v: without - withIt });
      }
      seed = seed0;
    }
    resolveTurn(G, plays, rng, []);
    for (const s of [0, 1]) for (const x of plays[s]) used[s].add(x.card.id);
    for (const c of cf) {
      const x = plays[c.s][c.i], r = st[x.card.id]; r.played++;
      if (x.failed) { r.failed++; continue; }
      r.ok++; r.swing += c.v;
      if (D[x.card.id].abil[x.ab].ph === 'attack') { r.atk++; if (c.v <= 0 || x.cancelled || x.bounced) r.neg++; }
    }
    for (const s of [0, 1]) for (const c of pls[s].items) placeItem(G.p[s], c, rng);
    if (G.p[0].hp <= 0 || G.p[1].hp <= 0) break;
    endTurn(G, plays, rng, null); invariants(G);
    if (G.p[0].hp <= 0 || G.p[1].hp <= 0) break;
  }
  games++; turns += t;
  const a = G.p[0].hp > 0, b = G.p[1].hp > 0, w = a && !b ? 0 : b && !a ? 1 : -1;
  if (w < 0) draws++; else wins[w]++;
  for (const s of [0, 1]) for (const id of used[s]) { st[id].usedG++; if (w === s) st[id].winG++; }
}
const sum = { games, wins, draws, avgTurns: +(turns / games).toFixed(1), invariantChecks: checks };
if (__SIM.json) process.stdout.write(JSON.stringify({ ...sum, demons: DEMON_IDS.map(id => ({ id, tier: D[id].tier, ...st[id] })) }));
else {
  console.log(JSON.stringify(sum));
  if (REPORT) {
    for (const t of [1, 2, 3]) { const ids = DEMON_IDS.filter(id => D[id].tier === t), ok = ids.reduce((a, id) => a + st[id].ok, 0), sw = ids.reduce((a, id) => a + st[id].swing, 0); console.log('tier ' + t + ': worth per summon ' + (sw / Math.max(1, ok)).toFixed(2) + ' HP (n=' + ok + ')'); }
    const rows = DEMON_IDS.map(id => ({ id, tier: D[id].tier, r: st[id] })).sort((a, b) => b.tier - a.tier || b.r.swing / Math.max(1, b.r.ok) - a.r.swing / Math.max(1, a.r.ok));
    for (const { id, tier, r } of rows) console.log(id.padEnd(14) + ' T' + tier + '  summons/game ' + (r.ok / games).toFixed(2).padStart(5) + '  worth ' + (r.swing / Math.max(1, r.ok)).toFixed(2).padStart(5) + '  blow negated ' + String(Math.round(100 * r.neg / Math.max(1, r.atk))).padStart(3) + '%  playable in hand ' + String(Math.round(100 * r.legal / Math.max(1, r.hand))).padStart(3) + '%  backlash ' + r.failed);
  }
}
`);
