// Renders every card face the way the web game draws it (drawCard in public/index.html) into
// native/cards/, so the native apps show the same cards: frame, rank pip, sigil or painting.
// Run after changing how cards look, a card's art, or adding a card:
//   node native/render-cards.js
// Needs Playwright with Chromium. Demons are drawn with their names (the same in both languages);
// items without a name (the app writes it underneath, in the player's language); familiars once per language.
'use strict';
const { chromium } = require('playwright');
const http = require('http');
const fs = require('fs');
const path = require('path');

const root = path.join(__dirname, '..');
const pub = path.join(root, 'public');
const out = path.join(__dirname, 'cards');
const W = 240;

const types = { '.html': 'text/html', '.js': 'text/javascript', '.jpg': 'image/jpeg', '.png': 'image/png', '.woff2': 'font/woff2', '.mp3': 'audio/mpeg', '.json': 'application/json', '.svg': 'image/svg+xml' };
const server = http.createServer((req, res) => {
  const f = path.join(pub, decodeURIComponent(req.url.split('?')[0]));
  if (!f.startsWith(pub) || !fs.existsSync(f) || fs.statSync(f).isDirectory()) { res.writeHead(404); res.end(); return; }
  res.writeHead(200, { 'content-type': types[path.extname(f)] || 'application/octet-stream' });
  fs.createReadStream(f).pipe(res);
});

(async () => {
  await new Promise(r => server.listen(0, '127.0.0.1', r));
  const base = `http://127.0.0.1:${server.address().port}`;
  const browser = await chromium.launch();
  fs.mkdirSync(out, { recursive: true });
  for (const f of fs.readdirSync(out)) if (f.endsWith('.jpg')) fs.unlinkSync(path.join(out, f));
  let n = 0;
  for (const lang of ['vi', 'en']) {
    const page = await browser.newPage();
    await page.goto(`${base}/index.html?lang=${lang}`);
    // the paintings load on their own; wait for them and for the fonts
    await page.waitForFunction(() => typeof ART !== 'undefined' && Object.keys(ART).length === ART_IDS.length, null, { timeout: 30000 });
    await page.evaluate(() => document.fonts.ready);
    const shots = await page.evaluate(({ W, lang }) => {
      const H = Math.round(W * 1.4), list = [];
      if (lang === 'vi') {
        for (const id of DEMON_IDS) list.push({ name: id, card: { uid: 1, id }, o: {} });
        for (const id of ITEM_IDS) list.push({ name: id, card: { uid: 1, id }, o: { mini: true } });
        list.push({ name: 'back', card: { uid: 1, id: 'bael' }, o: { faceDown: true } });
      }
      for (const id of SPIRIT_IDS) list.push({ name: `sp_${id}.${lang}`, card: { uid: 1, id: 'sp_' + id }, o: {} });
      const res = [];
      for (const s of list) {
        // draw on the game's own canvas in one go (the game loop can't run in between), then copy it out
        ctx.save(); ctx.setTransform(1, 0, 0, 1, 0, 0);
        ctx.fillStyle = '#0d0806'; ctx.fillRect(0, 0, W + 8, H + 8);
        drawCard(s.card, 4, 4, W - 8, s.o);
        ctx.restore();
        const c = document.createElement('canvas'); c.width = W; c.height = H;
        c.getContext('2d').drawImage(canvas, 0, 0, W, H, 0, 0, W, H);
        res.push({ name: s.name, data: c.toDataURL('image/jpeg', 0.86) });
      }
      return res;
    }, { W, lang });
    for (const s of shots) { fs.writeFileSync(path.join(out, s.name + '.jpg'), Buffer.from(s.data.split(',')[1], 'base64')); n++; }
    await page.close();
  }
  await browser.close(); server.close();
  console.log(`rendered ${n} cards into native/cards/`);
})().catch(e => { console.error(e); process.exit(1); });
