// Loads the game's own script (public/index.html + public/config.js) into Node with a stub canvas and page,
// so rules and the AI can run headless. extra: code evaluated after the game, in the same scope.
const fs = require('fs'), path = require('path');
module.exports = function load(extra = '', opts = {}) {
  const root = path.join(__dirname, '..', '..', 'public');
  const html = fs.readFileSync(opts.html || path.join(root, 'index.html'), 'utf8');
  const cfg = fs.readFileSync(opts.cfg || path.join(root, 'config.js'), 'utf8');
  const js = html.split('<script>')[1].split('</script>')[0];
  const ctx = new Proxy({}, { get: (t, k) => k === 'measureText' ? (() => ({ width: 10 })) : (k === 'createLinearGradient' || k === 'createRadialGradient' || k === 'createPattern') ? (() => ({ addColorStop() {} })) : (() => {}), set: () => true });
  const el = () => ({ getContext: () => ctx, style: {}, addEventListener() {}, setAttribute() {}, appendChild() {}, getBoundingClientRect: () => ({ left: 0, top: 0, width: 1280, height: 720 }) });
  Object.assign(global, {
    window: global, location: { search: opts.search || '', protocol: 'http:' }, addEventListener: () => {}, innerWidth: 1280, innerHeight: 720, devicePixelRatio: 1,
    document: { getElementById: el, createElement: el, body: { appendChild() {}, style: {} }, visibilityState: 'hidden', fonts: { load: () => Promise.resolve() } },
    localStorage: { getItem: () => null, setItem() {} }, requestAnimationFrame: () => {}, setInterval: () => {}, performance: { now: () => 0 },
    Audio: function () { return { addEventListener() {}, play() { return Promise.resolve(); }, pause() {} }; },
  });
  (0, eval)(cfg + '\n' + js + '\n' + extra);
};
