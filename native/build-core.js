// Builds native/core/build/hotf-core.js: the game's rules and AI for the native apps, from the same
// public/index.html and public/config.js the web game and the online server use. One source of rules.
// Usage: node native/build-core.js [extra output paths...]
// The iOS and Android builds run this first and copy the file into their bundles.
'use strict';
const fs = require('fs');
const path = require('path');

const root = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'public', 'index.html'), 'utf8');
const game = html.split('<script>')[1].split('</script>')[0].replace(/^\s*'use strict';/, '');
const config = fs.readFileSync(path.join(root, 'public', 'config.js'), 'utf8');
const preamble = fs.readFileSync(path.join(__dirname, 'core', 'preamble.js'), 'utf8');
const api = fs.readFileSync(path.join(__dirname, 'core', 'api.js'), 'utf8');

// One script, one scope: the API sees the game's top-level functions and constants.
const out = [preamble, '// ---- public/config.js', config, '// ---- public/index.html <script>', game, '// ---- native/core/api.js', api].join('\n');
const targets = [path.join(__dirname, 'core', 'build', 'hotf-core.js'), ...process.argv.slice(2).map(p => path.resolve(p))];
for (const t of targets) { fs.mkdirSync(path.dirname(t), { recursive: true }); fs.writeFileSync(t, out); console.log('wrote', path.relative(process.cwd(), t), (out.length / 1024).toFixed(0) + ' KB'); }
