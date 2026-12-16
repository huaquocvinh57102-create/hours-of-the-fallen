# Task: refresh the in-game effects and the buff/debuff icons

Assigned by: Claude (lead) · Implementer: Codex (GPT-6.3 Astra) · Owner approval: Quốc Vinh
Area: look and effects (Codex). Rules, numbers and AI must not change.
Status: trial on branch `fx/vfx-refresh`. Do not merge, do not push to `main`.

## Why
The current effects were written quickly in plain canvas code as placeholders. They work, but they look
thin and generic next to the card art (sepia copperplate engravings). The owner wants them redone so
they feel like part of the same old grimoire.

## What to redo
1. Combat and ability effects drawn in `drawFx()` in `public/index.html`: bolt, zap, ring, shock, hex
   (shield), eye (foresee / peek), runes (immune / warded), ghost (invisible), spikes (punish), cloud,
   chain (held), swirl (discord / flip / bounce), glow (buff), crosses (heal / cleanse), arrow, pop,
   crack + shard (breaking), implode, rays, sealfx (Seal of Solomon), quake, and the card glide.
2. Familiar element bursts in `elemBurst()` and the casts after it: fire, water, earth, wind, thunder,
   light, dark, void. Each element should be recognisable at a glance.
3. Buff/debuff icons in `drawStatus()`: courage, fear, wound, sick (and a matching look for the
   combined sickfear and for unbuff/cleanse). They appear tiny on the HP panel (r = 8), in the rules
   and legend (r = 10), and large in the card viewer (r = 50 to 110), so they must read at all sizes.
   Also the status glow `drawStatusAura()` and colours in `ST_COL`.

You may add effects where a moment feels empty, and remove or merge ones that add nothing.
List every effect you added, removed or merged, with one line on why, in the pull request.

Out of scope for now: King entrances (`drawKingIntros()`), the Bael 3D work (paused), menus, card art.

## Look
- Same world as the cards: engraved line work, hatching, ink, embers, old gold, dark red, sepia.
  Glow is fine, neon is not. No gore.
- Each status needs a clear shape, not only a colour (some players are colour-blind):
  courage = something like a shield or banner, fear = eye or shaking mark, wound = blood drop or cut,
  sick = a poison mark or skull-like sigil. Your call on the exact designs, keep them one family.
- Effects should feel heavier and more readable: a short anticipation, a strong hit, a clean fade.
  Keep each one about as long as today so the pace of a turn does not change.

## Must
- Do not change when things happen. Some fx entries (`k: 'wait'` and anything with `then:`) drive
  the order of the game. Keep their timing and callbacks exactly.
- Canvas 2D is preferred. If you use WebGL anywhere, guard it and fall back to 2D.
- Icons may be drawn in code or be small image files in `public/assets/icons/` (SVG or PNG), each
  with an entry in `provenance.yaml`. No new large libraries. The game must work offline.
- Smooth (~60 fps) on phone (`?phone=1`, 852×393) and desktop 1280×720. Cap particle counts.
- Any visible text through `tr('vi', "en")`, written naturally (no AI style).
- Nothing browser-only at load time without a guard: `engine.js` loads this file in Node.
- Checks that must pass: `node tests/engine-check.js`, `node tests/sim.js 30 1`, the touch tests
  (`tests/monkey.py`).

## For review
- Add a preview page behind `?vfx=gallery`: it plays every effect and element burst in turn on a
  sample table, with labels, and shows all status icons at small and large size. Tap to replay.
- Keep the old versions reachable with `?vfx=old` so the owner can compare side by side.
- In the pull request: a 2–3 line Vietnamese summary at the top, before/after screenshots of the
  icons and of several effects on desktop and phone, and a short clip of the gallery if you can.
