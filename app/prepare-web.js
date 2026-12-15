// Copies the game (../public) into www/ for the app and points online play at the public server.
const fs = require('fs'), path = require('path');
const src = path.join(__dirname, '..', 'public'), out = path.join(__dirname, 'www');
const SERVER = process.env.HOTF_SERVER || 'https://hours-of-the-fallen.onrender.com';
fs.rmSync(out, { recursive: true, force: true });
fs.cpSync(src, out, { recursive: true });
const file = path.join(out, 'index.html');
let html = fs.readFileSync(file, 'utf8');
const tag = '<script src="config.js"></script>';
if (!html.includes(tag)) throw new Error('config.js tag not found in index.html');
html = html.replace(tag, `<script>window.HOTF_SERVER = ${JSON.stringify(SERVER)}; window.HOTF_APP = "ios";</script>\n${tag}`);
fs.writeFileSync(file, html);
console.log('www ready, online server:', SERVER);
