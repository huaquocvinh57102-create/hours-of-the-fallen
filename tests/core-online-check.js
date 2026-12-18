// The native apps play online through the same server as the web game. This starts server.js on a
// spare port, connects two players the way the apps do (hello, quick match, ready with a draft),
// each with its own rules bundle (native/core) turning the server's messages into views, and plays
// until the match ends. Checks that the apps' views agree with the server's story every turn, and that
// a player who lays cards but lets the clock run out (draft sent, never ready) has them revealed as laid.
// Usage: node tests/core-online-check.js
'use strict';
const { spawn, execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const WebSocket = require('ws');

const root = path.join(__dirname, '..');
execFileSync(process.execPath, [path.join(root, 'native', 'build-core.js')], { stdio: 'ignore' });
const code = fs.readFileSync(path.join(root, 'native', 'core', 'build', 'hotf-core.js'), 'utf8');
function engine(lang) {
  const ctx = vm.createContext({});
  vm.runInContext(`globalThis.HOTF_LANG = ${JSON.stringify(lang)};`, ctx);
  vm.runInContext(code, ctx);
  return (name, args) => {
    const r = JSON.parse(vm.runInContext(`HOTF.call(${JSON.stringify(name)}, ${JSON.stringify(JSON.stringify(args || {}))})`, ctx));
    if (r && r.error) throw new Error(`${name}: ${r.error}`);
    return r;
  };
}

const PORT = 18000 + Math.floor(Math.random() * 1000);
const server = spawn(process.execPath, [path.join(root, 'server.js')], { env: { ...process.env, PORT: String(PORT), START_HP: '14', TURN_SECS: '3' }, stdio: 'ignore' });
const fail = e => { console.error('core online FAILED:', e && e.stack || e); server.kill(); process.exit(1); };
setTimeout(() => fail(new Error('timed out')), 120000).unref();

function player(name, lang) {
  return new Promise((resolve, reject) => {
    const call = engine(lang), ws = new WebSocket(`ws://127.0.0.1:${PORT}/ws`);
    const p = { name, call, ws, turns: 0, result: null, view: null, waiters: [] };
    p.send = m => ws.send(JSON.stringify(m));
    ws.on('open', () => p.send({ t: 'hello', name, lang }));
    ws.on('error', reject);
    ws.on('message', raw => {
      const m = JSON.parse(raw);
      try {
        if (m.t === 'welcome') resolve(p);
        else if (m.t === 'start') { p.view = call('netStart', m); p.plan(); }
        else if (m.t === 'hand') { p.view = call('netHand', m); }
        else if (m.t === 'result') {
          const r = call('netResult', m); p.turns++;
          // the app's view after the turn says what the server's story says
          const last = r.log.length ? r.log[r.log.length - 1].hp : null;
          if (last && (last[0] !== r.view.me.hp || last[1] !== r.view.op.hp)) throw new Error(`${name}: hp ${r.view.me.hp}/${r.view.op.hp} but the story ends at ${last}`);
          if (r.plays.length !== 2) throw new Error('plays');
          if (p.turns === 1 && p.drafted != null && r.plays[0].length !== p.drafted) throw new Error(`${name}: laid ${p.drafted} demons, let time run out, ${r.plays[0].length} were revealed`);
          p.view = r.view;
          if (m.over) { p.result = r.view.result; if (!['win', 'lose', 'draw'].includes(p.result)) throw new Error('result ' + p.result); p.done(); }
          else p.plan();
        } else if (m.t === 'end') { p.result = call('netEnd', m).result; p.done(); }
        else if (m.t === 'error') throw new Error(m.msg);
      } catch (e) { fail(e); }
    });
    // a plain plan: swap once, then lay the demons check() says can be called
    p.plan = () => {
      if (p.turns > 60) throw new Error('match did not end');
      p.send({ t: 'atplan' });
      const h = p.view.me.hand, plan = { slots: [], spAb: 0 };
      for (const c of h.filter(c => c.kind === 'demon')) {
        if (plan.slots.length >= p.view.me.slots) break;
        const slots = plan.slots.concat([{ uid: c.uid, ab: 0, tgt: 0, seal: false }]);
        if (call('check', { ...plan, slots }).slots.every(s => s.cond.every(x => x.ok))) plan.slots = slots;
      }
      const it = h.find(c => c.kind === 'item'); if (it) plan.item = it.uid;
      // first turn, one player only lays the cards (the apps send a draft on every change) and lets time run out
      if (name === 'En' && p.turns === 0) { p.drafted = plan.slots.length; p.send({ t: 'draft', d: call('netDraft', plan) }); return; }
      p.send({ t: 'ready', d: call('netDraft', plan) });
    };
    p.done = () => { p.waiters.forEach(f => f()); };
    p.finished = () => new Promise(r => (p.result ? r() : p.waiters.push(r)));
  });
}

(async () => {
  // the server takes a moment to listen
  for (let i = 0; ; i++) { try { await new Promise((res, rej) => { const w = new WebSocket(`ws://127.0.0.1:${PORT}/ws`); w.on('open', () => { w.close(); res(); }); w.on('error', rej); }); break; } catch (e) { if (i > 50) throw e; await new Promise(r => setTimeout(r, 200)); } }
  const a = await player('Vi', 'vi'), b = await player('En', 'en');
  a.send({ t: 'quick' }); b.send({ t: 'quick' });
  await Promise.all([a.finished(), b.finished()]);
  const pair = a.result + '/' + b.result;
  if (!['win/lose', 'lose/win', 'draw/draw'].includes(pair)) throw new Error('results disagree: ' + pair);
  console.log(`core online ok: ${a.turns} turns, ${pair} (vi/en)`);
  server.kill(); process.exit(0);
})().catch(fail);
