// Runs the game's own rules (the <script> of public/index.html) inside a sandbox with no screen,
// so the server judges every turn with exactly the code the players have. One sandbox serves all
// matches: before touching a match we load its random seed and card counter, after we save them.
'use strict';
const fs = require('fs');
const path = require('path');
const vm = require('vm');

function makeEngine(publicDir, lang = 'vi') {
  const html = fs.readFileSync(path.join(publicDir, 'index.html'), 'utf8');
  const script = html.split('<script>')[1].split('</script>')[0];
  const config = fs.readFileSync(path.join(publicDir, 'config.js'), 'utf8');
  const ctx2d = new Proxy({}, { get: (t, k) => (k === 'measureText' ? () => ({ width: 10 }) : (k === 'createLinearGradient' || k === 'createRadialGradient' || k === 'createPattern') ? () => ({ addColorStop() {} }) : () => {}), set: () => true });
  const el = () => ({ getContext: () => ctx2d, style: {}, addEventListener() {}, getBoundingClientRect: () => ({ left: 0, top: 0, width: 1280, height: 720 }), appendChild() {}, remove() {} });
  const sandbox = {
    console, Math, JSON, Date, Set, Map, Array, Object, Number, String, Boolean, Proxy, Promise, Error, structuredClone, URLSearchParams,
    location: { search: '', protocol: 'http:', hostname: 'server', host: 'server' },
    addEventListener() {}, removeEventListener() {}, innerWidth: 1280, innerHeight: 720, devicePixelRatio: 1,
    document: { getElementById: el, createElement: el, body: { appendChild() {} }, visibilityState: 'hidden', fonts: { load: () => Promise.resolve() }, fullscreenElement: null },
    localStorage: { getItem: () => null, setItem() {} }, navigator: {},
    requestAnimationFrame() {}, setInterval() {}, setTimeout() {}, clearTimeout() {}, performance: { now: () => 0 },
    Audio: function () { return { addEventListener() {}, play() { return Promise.resolve(); }, pause() {}, cloneNode() { return this; } }; },
    fetch: () => Promise.reject(new Error('no network')), WebSocket: function () { throw new Error('no ws'); },
  };
  sandbox.window = sandbox;
  sandbox.HOTF_LANG = lang; // the game's texts (logs of what happened) are built in this language
  vm.createContext(sandbox);
  vm.runInContext(config, sandbox, { filename: 'config.js' });
  if (process.env.START_HP) vm.runInContext(`CONFIG.startHp.value = ${Number(process.env.START_HP)};`, sandbox); // shorter matches for testing
  vm.runInContext(script, sandbox, { filename: 'game.js' });
  // the game's top-level const/let are shared by later scripts in the same sandbox
  const api = vm.runInContext(`({
    newGame, resolveTurn, endTurn, placeSpirit, placeItem, intoDeck, drawCards, slotsOf, spiritOn, cardKind,
    isSpiritCard, spOf, D, SPIRITS, TARGETED, hasTimeCond, tune, rng,
    getSeed: () => seed, setSeed: v => { seed = v; }, getUid: () => uidN, setUid: v => { uidN = v; },
  })`, sandbox);
  return api;
}
module.exports = { makeEngine };
