// The online server runs the game's rules from public/index.html inside a Node sandbox (engine.js).
// Anything browser-only that runs at load time breaks online play: this checks both languages still load.
const path = require('path');
const { makeEngine } = require('../engine.js');
for (const lang of ['vi', 'en']) {
  const g = makeEngine(path.join(__dirname, '..', 'public'), lang);
  if (!g || typeof g !== 'object') throw new Error('engine did not load for ' + lang);
  console.log('engine ' + lang + ' ok:', Object.keys(g).slice(0, 6).join(', '));
}
