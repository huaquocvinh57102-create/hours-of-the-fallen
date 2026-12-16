# Task: 3D entrance for King Bael ("the demon climbs out of the card")

Assigned by: Claude (lead) · Implementer: Codex · Owner approval: Quốc Vinh
Area: look and effects (Codex). Rules and numbers must not change.

## The effect (about 3–4 seconds)
- Bael's card turns face up in the middle of the screen; the sigil on it burns with a red-gold edge.
- The face of the card cracks open like a gate; black smoke and embers roll out; Bael (the existing
  engraving `public/assets/art/bael.jpg`) rises out of the card with real depth: split the picture into
  layers or use a depth map for parallax, the camera tilts slightly and pulls back as he rises.
- Light rays through the smoke, drifting embers, a light screen shake when he is fully out; it ends on the
  existing title "VUA BAEL GIÁNG LÂM / KING BAEL ARRIVES".
- Keep the game's palette: sepia, dark red, old gold. No gore.

## Must
- WebGL (hand-written or three.js). Any library goes in `public/vendor/` with a `provenance.yaml` entry;
  the game must work offline.
- Hook into the existing King entrance: `drawKingIntros()` and the `state.fx` entries with `k === 'king'`
  in `public/index.html`. Replace only Bael's picture; other Kings unchanged.
- Behind a URL switch for now: `?fx3d=1`. Without WebGL, fall back to the current 2D entrance.
- Tapping or any key still skips it, as today.
- Smooth (~60 fps) on iPhone (`?phone=1`, 852×393) and desktop 1280×720; free WebGL resources when done.
- Nothing browser-only at load time without a guard: `engine.js` runs this file in Node
  (`node tests/engine-check.js` must pass). Also `node tests/sim.js 30 1` and the touch tests.

## Deliver
Commits on this branch / pull request, a 2–3 line Vietnamese summary at the top of the pull request,
and screenshots (or a short clip) of a few moments of the effect on desktop and phone.
How to see it: open `index.html?fx3d=1&manual=1` and call `kingFx('bael')`-style code, or add a small
`?fx3d=bael` preview that plays the entrance on the title screen.
