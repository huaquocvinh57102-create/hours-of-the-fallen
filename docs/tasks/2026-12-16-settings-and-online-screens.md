# Task: redo the Settings panel and the online-play screens

Assigned by: Claude (lead) · Implementer: Codex (GPT-6.3 Astra, High) · Owner approval: Quốc Vinh
Branch `ui/settings-online`, draft PR. Do not merge, do not push to `main`.

## Split of the work (owner's rule)
- **Codex**: look, layout and motion of these screens.
- **Claude**: logic, the online server/protocol, sound, tests and review. Do not change `server.js`,
  `engine.js`, the messages sent with `netSend()` or what `NET.*` means. If a screen needs new data
  from the server, say so in the PR and Claude will add it.
- The speaker (mute) icon top-right is being fixed separately in PR #13 by Claude; leave it alone.

## Scope
1. **Settings** (`drawSettings()`, opened from the title menu and in a match): today a plain panel with
   music and effects sliders, language and so on. Make it match the rest of the game (old book /
   engraved brass and parchment, like the new Rules book and the win/lose screens). Keep every
   setting it has, keep values saved the same way (`SETTINGS_KEY` in localStorage), and keep the
   sliders easy to drag by finger.
2. **Online play** (`drawOnlineScreen()` and its states in `NET.screen`: `menu`, `connecting`, `queue`,
   `wait`, `room`, `error`), plus the in-match online HUD (`drawNetHud()`). Redo them in the same
   style: the name field, quick match, create room, join by code, the room code and copy-link
   button, the waiting and server-waking states (the free server can take up to a minute to wake;
   make that wait feel intentional, not broken), and clear error screens with a way back.
   The name and code fields are real DOM inputs (`domInputs`); keep them working, positioned over
   the canvas, and usable with the phone keyboard.

## Must
- No soft locks: every state has a visible way back (button and Escape).
- Phone (`?phone=1`, 852×393): everything reachable by touch, nothing covered (`?check=1`), inputs not
  hidden by the on-screen keyboard.
- All text through `tr('vi', "en")`, natural wording.
- Nothing browser-only at load time without a guard (`engine.js` loads the file in Node).
- Checks: `node tests/engine-check.js`, `node tests/sim.js 30 1`, touch tests (`tests/monkey.py`).
- Online must still work end to end: run `npm start` and play a match between two browser tabs.

## For review
- The owner tests from a static preview link with no server. Add a preview switch, e.g.
  `?netdemo=menu|connecting|queue|wait|room|error|hud`, that shows each online screen with sample
  data and no network, so every state can be seen without a server.
- 2–3 line Vietnamese summary at the top of the PR, before/after screenshots of Settings and each
  online state on desktop and phone, and a short clip.
