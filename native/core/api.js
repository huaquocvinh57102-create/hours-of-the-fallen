// The native apps' door into the rules. It runs in the same scope as the game's script (it is
// appended after it in hotf-core.js), so it calls the very functions the web game uses.
// It follows the web game's own single-player turn (startPlan, doReveal, nextEffect, finishTurn in
// public/index.html) step by step, without the drawing and the sounds.
// Every call takes and returns plain JSON strings, so Swift (JavaScriptCore) and Java (JS sandbox)
// talk to it the same way: HOTF.call(name, argsJson) -> resultJson.
const HOTF = (() => {
  let G = null, ai = null, swaps = 0, shown = new Set(), result = null, turnPlayed = 0, online = false;

  const abilInfo = a => ({ n: a.n, d: a.d, fx: a.fx, ph: a.ph, targeted: TARGETED.has(a.fx) });
  function cardInfo(c, s, ally) {
    const k = cardKind(c), out = { uid: c.uid, id: c.id, kind: k };
    if (k === 'demon') {
      const def = D[c.id];
      Object.assign(out, { name: def.name, rank: def.rank, tier: def.tier, lore: def.lore, tale: TALES[c.id] || null, hours: WINDOWS[def.win].t,
        abil: def.abil.map(abilInfo), timed: hasTimeCond(def) });
      if (s !== undefined) out.cond = condList(G, s, c.id, ally === undefined ? 'any' : ally).map(x => ({ t: x.t, ok: !!x.ok, time: !!x.time }));
    } else if (k === 'spirit') {
      const Sp = SPIRITS[spOf(c)];
      Object.assign(out, { name: cardName(c), spirit: spOf(c), d: Sp.d, rare: Sp.rare, abil: Sp.abil.map(abilInfo) });
    } else {
      Object.assign(out, { name: ITEMS[c.id].name, d: ITEMS[c.id].d });
    }
    return out;
  }
  const status = st => { const o = {}; for (const k of Object.keys(st)) if (st[k]) o[k] = { left: st[k].left, wait: st[k].wait, lv: st[k].lv }; return o; };
  const spiritView = sp => sp ? { id: sp.id, name: SPIRITS[sp.id].name, left: sp.left, ab: sp.ab || 0, abil: SPIRITS[sp.id].abil.map(abilInfo) } : null;
  function side(s, mine) {
    const P = G.p[s];
    const o = { hp: P.hp, maxHp: P.maxHp, st: status(P.st), spirit: spiritView(P.spirit), summoned: P.summoned, dukes: P.dukes,
      blinded: P.blinded, barren: P.barren, sealCd: P.sealCd || 0, slots: slotsOf(P), handCount: P.hand.length };
    if (mine) { o.hand = P.hand.map(c => cardInfo(c, s)); o.items = P.items.map(i => ({ id: i.id, name: ITEMS[i.id].name, active: !!i.active })); }
    else {
      o.shown = P.hand.filter(c => shown.has(c.uid)).map(c => cardInfo(c));
      o.items = P.items.map(i => ({ hidden: true, active: !!i.active })); // the foe's item slot stays closed
    }
    return o;
  }
  const RANKS = [{ win: 'king', name: tr('Vua', 'King') }, { win: 'duke', name: tr('Công tước', 'Duke') }, { win: 'pres', name: tr('Chủ tịch', 'President') },
    { win: 'marq', name: tr('Hầu tước', 'Marquis') }, { win: 'knight', name: tr('Hiệp sĩ', 'Knight') }];
  // The sound the web game plays for a line of the reveal (SFX.effect), as a file name in assets/sfx.
  function sfxOf(e) {
    const kind = e.kind, fx = e.fx;
    if (kind === 'backlash' || fx === 'backlash') return 'backlash';
    if (fx === 'shatter') return 'glass';
    if (kind === 'hit' || fx === 'hit' || fx === 'pierce' || fx === 'smash' || fx === 'bleed') return 'hit';
    if (kind === 'heal') return 'heal';
    if (kind === 'shield') return 'shield';
    if (kind === 'spirit' || fx === 'spirit') return 'spirit';
    if (kind === 'seal') return 'bell';
    if (CURSE_FX.has(fx)) return 'curse';
    return 'place';
  }
  const logOut = e => ({ s: e.s, title: e.title, txt: e.txt, kind: e.kind, fx: e.fx, hp: e.hp, sfx: sfxOf(e) });

  function view() {
    if (!G) return { phase: 'none' };
    const h = G.hour, low = Math.min(G.p[0].hp, G.p[1].hp) <= tune.musicLowHp, night = !(h >= 6 && h < 18);
    return { phase: result ? 'end' : 'plan', result, online, turn: G.turn, hour: h, nextHour: (h + tune.hourStep) % 24, night, diff: G.diff,
      deck: G.p[0].deck.length, swaps, sealReady: (G.p[0].sealCd || 0) <= 0, maxSwaps: tune.swapsPerTurn,
      // which ranks may be called now (the clock of hours), and the music the web game would play
      ranksNow: RANKS.filter(r => WINDOWS[r.win].f(h)).map(r => r.name),
      music: low || WINDOWS.king.f(h) ? 'kings' : night ? 'night' : 'day',
      me: side(0, true), op: side(1, false) };
  }

  // startPlan(), the single-player branch: what the player may see this turn, then the machine plans.
  function beginPlan() {
    G.phase = 'plan'; swaps = tune.swapsPerTurn;
    for (const P of G.p) P.handStart = P.hand.length;
    G.p[0].sealId = null;
    const me = G.p[0], op = G.p[1];
    shown = new Set();
    if (me.peekAll && !me.blinded) op.hand.forEach(c => shown.add(c.uid));
    const n = me.blinded ? 0 : me.peekN + (spiritOn(me, 'wind') ? 1 : 0);
    const hidden = op.hand.filter(c => !shown.has(c.uid)).sort(() => rng() - 0.5);
    for (let i = 0; i < n && i < hidden.length; i++) shown.add(hidden[i].uid);
    op.aiSeen = aiPeek(G, 1);
    me.peekAll = false; me.peekN = 0; op.peekAll = false; op.peekN = 0;
    ai = aiPlan(G, 1);
    for (const c of ai.items) op.hand.splice(op.hand.indexOf(c), 1);
    for (const x of ai.plays) op.hand.splice(op.hand.indexOf(x.card), 1);
    if (ai.spirit) op.hand.splice(op.hand.indexOf(ai.spirit), 1);
    for (const c of ai.swaps || []) if (op.hand.includes(c)) { op.hand.splice(op.hand.indexOf(c), 1); intoDeck(op, c, rng); drawCards(op, 1); }
  }

  function newMatch(a) {
    const diff = Math.max(0, Math.min(3, a.diff | 0));
    seed = (a.seed | 0) || 1;
    aiSeed = seed ^ 0x5bd1e995;
    G = newGame(diff); result = null; turnPlayed = 0; online = false;
    if (a.tutorial) give('now'); // the first lesson starts with a demon the player can call at once
    beginPlan();
    return view();
  }

  // The tutorial's tutGive(): make sure the hand holds a card the lesson needs ('now' or 'seal').
  function give(kind) { const keep = state; state = { G }; try { tutGive(kind); } finally { state = keep; } }
  function tutorialGive(a) { if (!G || online) return { error: 'no match' }; give(a.kind === 'seal' ? 'seal' : 'now'); return view(); }

  const handCard = uid => G.p[0].hand.find(c => c.uid === uid);
  function swap(a) {
    const P = G.p[0], c = handCard(a.uid);
    if (!G || result || online || !c || swaps <= 0) return { error: 'swap' };
    P.hand.splice(P.hand.indexOf(c), 1); intoDeck(P, c, rng); drawCards(P, 1); swaps--;
    return view();
  }

  // a.slots = [{ uid, ab, tgt, seal }], a.item = uid | null, a.spirit = uid | null, a.spAb = number
  function readPlan(a) {
    const me = G.p[0], used = new Set();
    const take = (uid, kind) => { const c = handCard(uid); if (!c || used.has(uid) || cardKind(c) !== kind) throw new Error('card ' + uid); used.add(uid); return c; };
    const slots = (a.slots || []).slice(0, slotsOf(me)).map((x, k) => {
      const card = take(x.uid, 'demon'), abil = D[card.id].abil, ab = Math.max(0, Math.min(abil.length - 1, x.ab | 0));
      return { card, ab, slot: k, tgt: TARGETED.has(abil[ab].fx) ? Math.max(0, Math.min(slotsOf(G.p[1]) - 1, x.tgt | 0)) : undefined, seal: !!x.seal };
    });
    if (slots.filter(x => x.seal).length > 1 || (slots.some(x => x.seal) && (me.sealCd || 0) > 0)) throw new Error('seal');
    const item = a.item ? take(a.item, 'item') : null, spirit = a.spirit ? take(a.spirit, 'spirit') : null;
    return { slots, item, spirit, spAb: a.spAb | 0 };
  }

  // Slots whose demon is out of its hour: the ones the Seal can bind (sealTargets() in the web game).
  function sealable(pl) {
    const me = G.p[0], keep = me.sealId; me.sealId = null;
    const out = pl.slots.map(x => hasTimeCond(D[x.card.id]) && condList(G, 0, x.card.id, pl.slots.filter(y => y !== x).map(y => y.card.id)).some(c => c.time && !c.ok));
    me.sealId = keep; return out;
  }
  // The cards of a plan leave the hand while it is judged, as they do when laid on the web table.
  // A new familiar takes the table before the demons are judged (placeSpirit() comes first in the
  // reveal), unless the side is barren, when its card goes back to hand; so it is counted here too.
  function withPlanOut(pl, fn) {
    const me = G.p[0], keep = me.hand.slice(), keepSp = me.spirit, out = new Set([...pl.slots.map(x => x.card), pl.item, pl.spirit].filter(Boolean));
    me.hand = me.hand.filter(c => !out.has(c));
    if (pl.spirit && me.barren > 0) me.hand.push(pl.spirit); // barren: placeSpirit() sends the card back to hand
    else if (pl.spirit) me.spirit = { id: spOf(pl.spirit), card: pl.spirit, left: tune.spiritTurns, fresh: false, ab: pl.spAb };
    try { return fn(); } finally { me.hand = keep; me.spirit = keepSp; }
  }

  // What the conditions say for the cards as they now lie on the table (the Seal counted), and which
  // of them the Seal may bind.
  function check(a) {
    let pl; try { pl = readPlan(a); } catch (e) { return { error: String(e.message) }; }
    return withPlanOut(pl, () => {
      const me = G.p[0], keep = me.sealId, sealed = pl.slots.find(x => x.seal), can = sealable(pl);
      me.sealId = sealed ? sealed.card.id : null;
      const out = pl.slots.map((x, i) => ({ uid: x.card.uid, sealable: can[i], cond: condList(G, 0, x.card.id, pl.slots.filter(y => y !== x).map(y => y.card.id)).map(c => ({ t: c.t, ok: !!c.ok, time: !!c.time })) }));
      me.sealId = keep;
      return { slots: out };
    });
  }

  // doReveal(), then the rest of the turn (nextEffect's end of turn, finishTurn), then the next plan.
  function reveal(a) {
    if (!G || result || online) return { error: 'no match' };
    let pl; try { pl = readPlan(a); } catch (e) { return { error: String(e.message) }; }
    const me = G.p[0], op = G.p[1];
    for (const c of [...pl.slots.map(x => x.card), pl.item, pl.spirit]) if (c) me.hand.splice(me.hand.indexOf(c), 1);
    const can = sealable(pl); pl.slots.forEach((x, i) => { if (!can[i]) x.seal = false; }); // the Seal is never spent on a demon already in its hour
    me.sealId = null;
    const plays = [pl.slots, ai.plays.map((x, i) => ({ card: x.card, ab: x.ab, slot: i, tgt: x.tgt, seal: !!x.seal }))];
    turnPlayed = G.turn;
    const log = [];
    if (pl.spirit) placeSpirit(G, 0, pl.spirit, pl.spAb, log); else if (me.spirit) me.spirit.ab = pl.spAb;
    if (ai.spirit) placeSpirit(G, 1, ai.spirit, ai.spAb, log); else if (op.spirit) op.spirit.ab = ai.spAb;
    resolveTurn(G, plays, rng, log);
    if (pl.item) placeItem(me, pl.item, rng);
    for (const c of ai.items) placeItem(op, c, rng);
    const revealed = plays.map(p => p.map(x => ({ ...cardInfo(x.card), ab: x.ab, tgt: x.tgt, seal: !!x.seal, failed: !!x.failed, cancelled: !!x.cancelled, bounced: !!x.bounced })));
    const endLog = [];
    if (me.hp > 0 && op.hp > 0) endTurn(G, plays, rng, endLog);
    if (me.hp <= 0 || op.hp <= 0) result = me.hp <= 0 && op.hp <= 0 ? 'draw' : op.hp <= 0 ? 'win' : 'lose';
    else beginPlan();
    return { plays: revealed, log: log.concat(endLog).map(logOut), turnPlayed, view: view() };
  }

  // ---- Online: the server holds the match; these turn its messages into the same views.
  // (applyView() and onlineResult() in the web game.) The server sends a side's own view only.
  function netApply(v) { G = G || { diff: -1, phase: 'plan', log: [] }; G.hour = v.hour; G.turn = v.turn; G.p = [viewPlayer(v.me), viewPlayer(v.op)]; shown = new Set(v.shown || []); }
  function netStart(a) { G = null; netApply(a.view); online = true; result = null; swaps = a.swapsLeft ?? tune.swapsPerTurn; return view(); }
  function netHand(a) { const P = G.p[0]; P.hand = a.hand; P.deck = Array.from({ length: a.deck }, (_, i) => ({ uid: -1000 - i, id: '?' })); swaps = a.swapsLeft; return view(); }
  function netResult(a) {
    turnPlayed = G.turn;
    const plays = a.plays.map(p => p.map(x => ({ ...cardInfo(x.card), ab: x.ab, tgt: x.tgt, seal: !!x.seal, failed: !!x.failed, cancelled: !!x.cancelled, bounced: !!x.bounced })));
    netApply(a.next); swaps = a.swapsLeft ?? tune.swapsPerTurn;
    if (a.over) result = a.over;
    return { plays, log: a.log.concat(a.endLog || []).map(logOut), turnPlayed, view: view() };
  }
  function netEnd(a) { result = a.result === 'win' ? 'win' : a.result === 'draw' ? 'draw' : 'lose'; return view(); }
  // What the server reads from a player: the plan, already checked against the hand.
  function netDraft(a) { let pl; try { pl = readPlan(a); } catch (e) { return { error: String(e.message) }; }
    const can = withPlanOut(pl, () => sealable(pl));
    return { slots: pl.slots.map((x, i) => ({ uid: x.card.uid, ab: x.ab, tgt: x.tgt, seal: x.seal && can[i] })), item: pl.item ? pl.item.uid : null, spirit: pl.spirit ? pl.spirit.uid : null, spAb: pl.spAb }; }

  const card = a => { const c = { uid: 0, id: a.id }; return D[a.id] || ITEMS[a.id] || isSpiritCard(c) ? cardInfo(c) : { error: 'card' }; };
  // The rules book (RULE_PAGES), worded for touch like the web game's phone mode.
  const touch = t => PHONE_WORDS.reduce((x, [a, b]) => x.replace(a, b), String(t)).replace(/\s*\((nút|Swap button)[^)]*\)/g, '');
  const rules = () => RULE_PAGES.map(pg => ({ title: pg.title, lines: (pg.lines || []).map(touch), table: pg.table || null, steps: pg.steps || null, list: pg.list || null }));
  const catalog = () => ({ lang: LANG, rules: rules(), demons: DEMON_IDS.map(id => cardInfo({ uid: 0, id })), items: ITEM_IDS.map(id => cardInfo({ uid: 0, id })),
    spirits: SPIRIT_IDS.map(id => cardInfo({ uid: 0, id: 'sp_' + id })), diff: DIFF, diffNote: DIFF_NOTE, title: TITLE });

  const API = { newMatch, view, swap, check, reveal, card, catalog, tutorialGive, netStart, netHand, netResult, netEnd, netDraft };
  return {
    call(name, argsJson) {
      try {
        const f = API[name]; if (!f) return JSON.stringify({ error: 'unknown call ' + name });
        return JSON.stringify(f(argsJson ? JSON.parse(argsJson) : {}));
      } catch (e) { return JSON.stringify({ error: String(e && e.stack || e) }); }
    },
  };
})();
globalThis.HOTF = HOTF;
