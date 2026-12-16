// Hours of the Fallen: the rules core for the native apps (iOS JavaScriptCore, Android JS sandbox).
// This file goes first in hotf-core.js. The game's script expects a browser page; here there is none,
// so we give it a quiet stand-in page (the same one engine.js gives the online server), and the few
// web helpers that a bare JavaScript engine does not have. Nothing here changes a rule.
// The host may set globalThis.HOTF_LANG = 'vi' | 'en' before this file runs.
'use strict';
(function (g) {
  const noop = function () {};
  const ctx2d = new Proxy({}, { get: (t, k) => (k === 'measureText' ? () => ({ width: 10 }) : (k === 'createLinearGradient' || k === 'createRadialGradient' || k === 'createPattern') ? () => ({ addColorStop: noop }) : noop), set: () => true });
  const el = () => ({ getContext: () => ctx2d, style: {}, addEventListener: noop, setAttribute: noop, getBoundingClientRect: () => ({ left: 0, top: 0, width: 1280, height: 720 }), appendChild: noop, remove: noop, play: () => Promise.resolve(), pause: noop });
  const def = (k, v) => { if (typeof g[k] === 'undefined') g[k] = v; };
  def('window', g);
  def('console', { log: noop, warn: noop, error: noop, info: noop });
  def('location', { search: '', protocol: 'app:', hostname: 'app', host: 'app' });
  def('addEventListener', noop); def('removeEventListener', noop);
  def('innerWidth', 1280); def('innerHeight', 720); def('devicePixelRatio', 1);
  def('document', { getElementById: el, createElement: el, querySelector: () => null, documentElement: null, body: { appendChild: noop, style: {} }, visibilityState: 'hidden', fonts: { load: () => Promise.resolve() }, fullscreenElement: null });
  def('localStorage', { getItem: () => null, setItem: noop });
  def('navigator', {});
  def('requestAnimationFrame', noop); def('setInterval', noop); def('setTimeout', noop); def('clearTimeout', noop);
  def('performance', { now: () => 0 });
  def('Audio', function () { return { addEventListener: noop, play: () => Promise.resolve(), pause: noop, cloneNode() { return this; } }; });
  def('fetch', () => Promise.reject(new Error('no network')));
  def('WebSocket', function () { throw new Error('no network'); });
  def('URLSearchParams', function () { return { get: () => null, has: () => false }; });
  // structuredClone keeps shared references (both players hold the same deck array), so this does too.
  def('structuredClone', function clone(v) {
    const seen = new Map();
    const go = x => {
      if (x === null || typeof x !== 'object') return x;
      if (seen.has(x)) return seen.get(x);
      if (Array.isArray(x)) { const a = []; seen.set(x, a); for (let i = 0; i < x.length; i++) a[i] = go(x[i]); return a; }
      if (x instanceof Set) { const s = new Set(); seen.set(x, s); x.forEach(y => s.add(go(y))); return s; }
      if (x instanceof Map) { const m = new Map(); seen.set(x, m); x.forEach((y, k) => m.set(go(k), go(y))); return m; }
      const o = {}; seen.set(x, o); for (const k of Object.keys(x)) o[k] = go(x[k]); return o;
    };
    return go(v);
  });
})(typeof globalThis !== 'undefined' ? globalThis : this);
