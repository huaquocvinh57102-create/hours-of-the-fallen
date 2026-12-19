// The native apps run the rules from native/core/build/hotf-core.js inside a bare JavaScript engine
// (JavaScriptCore on iOS, a V8 sandbox on Android): no page, no window, no web helpers. This builds
// that file, loads it into an empty Node context (only the language's own built-ins, like those
// engines), and plays whole matches through HOTF.call, both languages, every difficulty.
// Usage: node tests/core-check.js [matches per difficulty = 3]
'use strict';
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const root = path.join(__dirname, '..');
execFileSync(process.execPath, [path.join(root, 'native', 'build-core.js')], { stdio: 'inherit' });
const code = fs.readFileSync(path.join(root, 'native', 'core', 'build', 'hotf-core.js'), 'utf8');
const N = +(process.argv[2] || 3);

function engine(lang) {
  const ctx = vm.createContext({});
  vm.runInContext(`globalThis.HOTF_LANG = ${JSON.stringify(lang)};`, ctx);
  vm.runInContext(code, ctx, { filename: 'hotf-core.js' });
  return (name, args) => {
    const r = JSON.parse(vm.runInContext(`HOTF.call(${JSON.stringify(name)}, ${JSON.stringify(args ? JSON.stringify(args) : '')})`, ctx));
    if (r && r.error) throw new Error(`${lang} ${name}: ${r.error}`);
    return r;
  };
}

// A plain player: puts down an item, a familiar, and the demons whose conditions hold; swaps the rest.
let dice = 12345;
const roll = n => { dice = (dice * 1103515245 + 12345) & 0x7fffffff; return dice % n; };
function play(call, diff, seed) {
  let v = call('newMatch', { diff, seed }), turns = 0;
  while (v.phase === 'plan') {
    if (++turns > 100) throw new Error('match did not end');
    const hand = v.me.hand;
    const bad = hand.filter(c => c.kind === 'demon' && !c.cond.every(x => x.ok));
    for (const c of bad.slice(0, v.swaps)) if (roll(2)) v = call('swap', { uid: c.uid });
    const h = v.me.hand, plan = { slots: [], item: null, spirit: null, spAb: roll(2) };
    const item = h.find(c => c.kind === 'item'); if (item) plan.item = item.uid;
    const sp = h.find(c => c.kind === 'spirit'); if (sp && roll(2)) plan.spirit = sp.uid;
    for (const c of h.filter(c => c.kind === 'demon')) {
      if (plan.slots.length >= v.me.slots) break;
      const slots = plan.slots.concat([{ uid: c.uid, ab: roll(c.abil.length), tgt: roll(v.op.slots), seal: false }]);
      const ok = call('check', { ...plan, slots }).slots.every(s => s.cond.every(x => x.ok));
      if (ok || roll(25) === 0) plan.slots = slots; // now and then a summoning against the conditions
    }
    // the Seal: try it on any laid demon; the rules keep it only for one out of its hour
    const sealTry = v.sealReady && plan.slots.length ? roll(plan.slots.length) : -1;
    if (sealTry >= 0) plan.slots[sealTry].seal = true;
    const judged = plan.slots.length ? call('check', plan).slots : [];
    const r = call('reveal', plan);
    // what check() promised is what the reveal judged: a demon shown as callable never turns on its caller
    judged.forEach((j, i) => { if (j.cond.every(x => x.ok) === !!r.plays[0][i].failed) throw new Error('check and reveal disagree on ' + r.plays[0][i].id); });
    if (sealTry >= 0 && !judged[sealTry].sealable && r.plays[0][sealTry].seal) throw new Error('Seal spent on a demon in its hour');
    if (!Array.isArray(r.log) || r.plays.length !== 2) throw new Error('bad reveal');
    for (const e of r.log) if (typeof e.title !== 'string' || typeof e.txt !== 'string') throw new Error('log line without text');
    v = r.view;
    for (const s of [v.me, v.op]) if (!Number.isFinite(s.hp) || s.hp > s.maxHp) throw new Error('bad hp ' + s.hp);
  }
  if (!['win', 'lose', 'draw'].includes(v.result)) throw new Error('no result');
  return { turns, result: v.result };
}

for (const lang of ['vi', 'en']) {
  const call = engine(lang);
  const cat = call('catalog');
  if (cat.lang !== lang || cat.demons.length !== 72) throw new Error('catalog ' + lang);
  const tally = { win: 0, lose: 0, draw: 0 }; let turns = 0;
  for (let diff = 0; diff < 4; diff++) for (let g = 0; g < N; g++) { const r = play(call, diff, 900 + g * 31 + diff); tally[r.result]++; turns += r.turns; }
  console.log(`core ${lang} ok: ${4 * N} matches, avg ${(turns / (4 * N)).toFixed(1)} turns, player ${tally.win}-${tally.lose}-${tally.draw}`);
}
// the same seed gives the same match (the apps can replay a match from its seed)
const a = engine('en'), b = engine('en');
dice = 1; const sa = JSON.stringify([play(a, 2, 77), a('view')]); dice = 1; const sb = JSON.stringify([play(b, 2, 77), b('view')]);
if (sa !== sb) throw new Error('same seed, different match');
console.log('core deterministic ok');

// A familiar laid this turn takes the table before the demons are judged, so check() must count it:
// Decarabia needs one, Asmoday refuses one. Lay them with a new familiar and compare check() with the reveal.
{
  const call = engine('en'); let seen = 0;
  for (let g = 0; g < 150; g++) {
    let v = call('newMatch', { diff: 0, seed: 1000 + g }), t = 0;
    while (v.phase === 'plan' && t++ < 60) {
      const h = v.me.hand, sp = h.find(c => c.kind === 'spirit'), d = h.find(c => c.id === 'decarabia' || c.id === 'asmoday');
      const ok = h.find(c => c.kind === 'demon' && c.cond.every(x => x.ok)); // otherwise play on, so familiars come
      const plan = sp && d ? { slots: [{ uid: d.uid, ab: 0 }], spirit: sp.uid, spAb: 0 } : { slots: ok ? [{ uid: ok.uid, ab: 0 }] : [] };
      const j = plan.slots.length ? call('check', plan).slots : [];
      const r = call('reveal', plan);
      if (sp && d) j.forEach((x, i) => { seen++; if (x.cond.every(c => c.ok) === !!r.plays[0][i].failed) throw new Error(`check and reveal disagree on ${r.plays[0][i].id} with a new familiar`); });
      v = r.view;
    }
  }
  if (!seen) throw new Error('no familiar case met');
  console.log(`core familiar ok: ${seen} demons judged with a new familiar`);
}

// Every card the apps can show has a face in native/cards (node native/render-cards.js makes them).
{
  const dir = path.join(__dirname, '..', 'native', 'cards'), missing = [];
  for (const lang of ['vi', 'en']) {
    const cat = engine(lang)('catalog');
    for (const c of cat.demons.concat(cat.items)) if (!fs.existsSync(path.join(dir, c.id + '.jpg'))) missing.push(c.id);
    for (const c of cat.spirits) if (!fs.existsSync(path.join(dir, `${c.id}.${lang}.jpg`))) missing.push(`${c.id}.${lang}`);
  }
  if (!fs.existsSync(path.join(dir, 'back.jpg'))) missing.push('back');
  if (missing.length) throw new Error('card faces missing (run node native/render-cards.js): ' + [...new Set(missing)].join(', '));
  console.log('core card faces ok');
}
