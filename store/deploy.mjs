// Sends the game to Google Play and its texts to App Store Connect. No libraries; Node 20+.
//   node store/deploy.mjs lint                      text and image limits, no network
//   node store/deploy.mjs play check                can the key open the app, and what is on each track (changes nothing)
//   node store/deploy.mjs play upload <track>       the signed AAB and release notes, as a draft (internal | alpha)
//   node store/deploy.mjs play listing              texts and images of the store page
//   node store/deploy.mjs ios check                 the app record and its versions (changes nothing)
//   node store/deploy.mjs ios listing               texts and review notes of the version being prepared
// Keys stay outside this public repository. HOTF_STORE_ENV names a file with PLAY_KEY (service account
// JSON path), ASC_KEY (.p8 path), ASC_KEY_ID and ASC_ISSUER_ID; the default is ../secrets/store.env.
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url)), ROOT = path.join(HERE, '..');
const ID = 'com.huaquocvinh.hoursofthefallen', LANGS = ['vi', 'en-US'];
const AAB = path.join(ROOT, 'native/android/app/build/outputs/bundle/release/app-release.aab');
const read = f => fs.readFileSync(path.join(HERE, f), 'utf8').trim();
const b64 = x => Buffer.from(x).toString('base64url');
const LIMITS = { 'play/*/title': 30, 'play/*/short': 80, 'play/*/full': 4000, 'play/*/notes': 500, 'ios/*/name': 30, 'ios/*/subtitle': 30, 'ios/*/keywords': 100, 'ios/*/promotional': 170, 'ios/*/description': 4000 };

function lint() {
  let bad = 0;
  const line = (f, n, max) => { const ok = n > 0 && n <= max; if (!ok) bad++; console.log(ok ? 'ok ' : 'BAD', `${f}: ${n}/${max}`); };
  for (const [k, max] of Object.entries(LIMITS)) for (const l of LANGS) { const f = k.replace('*', l) + '.txt'; line(f, [...read(f)].length, max); }
  line('ios/review-notes.txt', [...read('ios/review-notes.txt')].length, 4000);
  const size = f => { const b = fs.readFileSync(path.join(HERE, f)); return b.readUInt32BE(16) + 'x' + b.readUInt32BE(20); };
  const want = (f, s) => { const got = size(f); if (got !== s) { bad++; console.log('BAD', f, got, 'wanted', s); } };
  want('play/images/icon-512.png', '512x512');
  for (const l of LANGS) {
    want(`play/images/${l}/feature-graphic.png`, '1024x500');
    if (shots(l).length > 8) { bad++; console.log('BAD', l, 'Google Play takes 8 phone screenshots at most'); }
    for (const f of shots(l)) want(f, f.includes('promo') ? '1080x1920' : '720x1440');
    for (const f of fs.readdirSync(path.join(HERE, 'ios/screenshots', l)).filter(f => f.endsWith('.png'))) want(`ios/screenshots/${l}/${f}`, f.startsWith('ipad') ? '2752x2064' : '2868x1320');
  }
  if (bad) throw new Error(bad + ' problem(s)');
}
const shots = l => fs.readdirSync(path.join(HERE, 'play/images', l)).filter(f => /^\d/.test(f)).sort().map(f => `play/images/${l}/${f}`);

function keys() {
  const file = process.env.HOTF_STORE_ENV || path.join(ROOT, '..', 'secrets', 'store.env'), env = {};
  for (const l of fs.readFileSync(file, 'utf8').split(/\r?\n/)) { const m = /^\s*([A-Z_]+)\s*=\s*(.*?)\s*$/.exec(l); if (m) env[m[1]] = m[2]; }
  return env;
}
async function http(method, url, token, body, type = 'application/json') {
  const r = await fetch(url, { method, headers: { Authorization: 'Bearer ' + token, ...(body ? { 'Content-Type': type } : {}) }, body: body && type === 'application/json' ? JSON.stringify(body) : body });
  const t = await r.text();
  if (!r.ok) throw new Error(`${method} ${new URL(url).pathname} -> ${r.status} ${t.slice(0, 500)}`);
  return t ? JSON.parse(t) : null;
}

async function play(cmd, track) {
  const sa = JSON.parse(fs.readFileSync(keys().PLAY_KEY, 'utf8')), now = Math.floor(Date.now() / 1000);
  const input = b64(JSON.stringify({ alg: 'RS256', typ: 'JWT' })) + '.' + b64(JSON.stringify({ iss: sa.client_email, scope: 'https://www.googleapis.com/auth/androidpublisher', aud: sa.token_uri, iat: now, exp: now + 3600 }));
  const tr = await fetch(sa.token_uri, { method: 'POST', body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: input + '.' + b64(crypto.sign('sha256', Buffer.from(input), sa.private_key)) }) });
  if (!tr.ok) throw new Error('Google refused the key: ' + tr.status);
  const token = (await tr.json()).access_token;
  const host = 'https://androidpublisher.googleapis.com/', app = `androidpublisher/v3/applications/${ID}/edits`;
  const edit = await http('POST', host + app, token, {}), api = `${host}${app}/${edit.id}`, up = `${host}upload/${app}/${edit.id}`;
  let kept = false;
  try {
    if (cmd === 'check') {
      for (const t of (await http('GET', api + '/tracks', token)).tracks ?? []) console.log(t.track, (t.releases ?? []).map(r => `${r.status} ${r.versionCodes ?? ''}`).join(' | ') || '(empty)');
      return;
    }
    if (cmd === 'upload') {
      if (!['internal', 'alpha'].includes(track)) throw new Error('track: internal or alpha. Production is released by hand in Play Console.');
      const b = await http('POST', up + '/bundles?uploadType=media', token, fs.readFileSync(AAB), 'application/octet-stream');
      await http('PUT', `${api}/tracks/${track}`, token, { track, releases: [{ versionCodes: [String(b.versionCode)], status: 'draft', releaseNotes: LANGS.map(language => ({ language, text: read(`play/${language}/notes.txt`) })) }] });
      console.log('bundle', b.versionCode, 'is a draft on', track);
    } else if (cmd === 'listing') {
      for (const l of LANGS) {
        await http('PUT', `${api}/listings/${l}`, token, { language: l, title: read(`play/${l}/title.txt`), shortDescription: read(`play/${l}/short.txt`), fullDescription: read(`play/${l}/full.txt`) });
        for (const [kind, files] of [['icon', ['play/images/icon-512.png']], ['featureGraphic', [`play/images/${l}/feature-graphic.png`]], ['phoneScreenshots', shots(l)]]) {
          await http('DELETE', `${api}/listings/${l}/${kind}`, token);
          for (const f of files) await http('POST', `${up}/listings/${l}/${kind}?uploadType=media`, token, fs.readFileSync(path.join(HERE, f)), 'image/png');
        }
        console.log(l, 'texts and images ready');
      }
    } else throw new Error('play check | upload <track> | listing');
    await http('POST', api + ':commit', token); kept = true;
    console.log('saved in Play Console');
  } finally { if (!kept) await http('DELETE', api, token).catch(() => {}); }
}

async function ios(cmd) {
  if (!['check', 'listing'].includes(cmd)) throw new Error('ios check | listing');
  const env = keys(), now = Math.floor(Date.now() / 1000);
  const input = b64(JSON.stringify({ alg: 'ES256', kid: env.ASC_KEY_ID, typ: 'JWT' })) + '.' + b64(JSON.stringify({ iss: env.ASC_ISSUER_ID, iat: now, exp: now + 1100, aud: 'appstoreconnect-v1' }));
  const token = input + '.' + b64(crypto.sign('sha256', Buffer.from(input), { key: fs.readFileSync(env.ASC_KEY, 'utf8'), dsaEncoding: 'ieee-p1363' }));
  const api = (m, p, body) => http(m, 'https://api.appstoreconnect.apple.com/v1' + p, token, body);
  const app = (await api('GET', `/apps?filter[bundleId]=${ID}`)).data.find(a => a.attributes.bundleId === ID);
  if (!app) throw new Error(`No app with bundle id ${ID} yet. Create it by hand in App Store Connect; Apple has no API for that.`);
  const versions = (await api('GET', `/apps/${app.id}/appStoreVersions?filter[platform]=IOS`)).data;
  console.log(app.id, app.attributes.name, versions.map(v => `${v.attributes.versionString} ${v.attributes.appStoreState}`).join(' | '));
  if (cmd === 'check') return;
  const v = versions.find(x => ['PREPARE_FOR_SUBMISSION', 'DEVELOPER_REJECTED', 'REJECTED', 'METADATA_REJECTED'].includes(x.attributes.appStoreState));
  if (!v) throw new Error('No version can be edited now.');
  // one localization per language: change it when it is there, add it when it is not
  const save = async (type, list, parent, locale, attributes) => {
    const old = list.find(x => x.attributes.locale === locale);
    if (old) await api('PATCH', `/${type}/${old.id}`, { data: { type, id: old.id, attributes } });
    else await api('POST', `/${type}`, { data: { type, attributes: { locale, ...attributes }, relationships: parent } });
  };
  const info = (await api('GET', `/apps/${app.id}/appInfos`)).data.find(i => !['READY_FOR_DISTRIBUTION', 'READY_FOR_SALE', 'REPLACED_WITH_NEW_INFO'].includes(i.attributes.state ?? i.attributes.appStoreState));
  if (!info) throw new Error('No app information can be edited now.');
  const infoLocs = (await api('GET', `/appInfos/${info.id}/appInfoLocalizations`)).data;
  const site = 'https://hours-of-the-fallen.onrender.com';
  for (const l of LANGS) {
    const t = n => read(`ios/${l}/${n}.txt`);
    await save('appInfoLocalizations', infoLocs, { appInfo: { data: { type: 'appInfos', id: info.id } } }, l, { name: t('name'), subtitle: t('subtitle'), privacyPolicyUrl: site + '/privacy.html' });
  }
  // read only now: Apple adds a language to the version by itself when the app information gets it
  const verLocs = (await api('GET', `/appStoreVersions/${v.id}/appStoreVersionLocalizations`)).data;
  for (const l of LANGS) {
    const t = n => read(`ios/${l}/${n}.txt`);
    await save('appStoreVersionLocalizations', verLocs, { appStoreVersion: { data: { type: 'appStoreVersions', id: v.id } } }, l, { description: t('description'), keywords: t('keywords'), promotionalText: t('promotional'), supportUrl: 'https://alexandervandorthetoilet.itch.io/hours-of-the-fallen' });
    console.log(l, 'texts saved');
  }
  const review = (await api('GET', `/appStoreVersions/${v.id}/appStoreReviewDetail`).catch(() => null))?.data, notes = { notes: read('ios/review-notes.txt'), demoAccountRequired: false };
  if (review) await api('PATCH', `/appStoreReviewDetails/${review.id}`, { data: { type: 'appStoreReviewDetails', id: review.id, attributes: notes } });
  else await api('POST', '/appStoreReviewDetails', { data: { type: 'appStoreReviewDetails', attributes: notes, relationships: { appStoreVersion: { data: { type: 'appStoreVersions', id: v.id } } } } });
  console.log('review notes saved. Screenshots, privacy, age rating and Submit are done by hand.');
}

const [what, cmd, arg] = process.argv.slice(2);
try {
  if (what === 'lint') lint();
  else if (what === 'play') { if (cmd !== 'check') lint(); await play(cmd, arg); }
  else if (what === 'ios') { if (cmd !== 'check') lint(); await ios(cmd); }
  else { console.log('lint | play check|upload|listing | ios check|listing'); process.exitCode = 1; }
} catch (e) { console.error(e.message); process.exitCode = 1; }
