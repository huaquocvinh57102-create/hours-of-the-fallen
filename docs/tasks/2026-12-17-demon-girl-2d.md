# Task: 2D design of the demon girl (story opponent for vs-computer mode)

Assigned by: Claude (lead) · Implementer: Codex (GPT-6.3 Astra, High) · Owner approval: Quốc Vinh
Area: art and look. **Design trial only**: work on branch `art/demon-girl-2d`, never touch `main`, never merge.
No change to `public/index.html`, rules, numbers or AI.

## Who she is (from the approved story)
A man dreams he is in a low stone room lit by candles, playing cards at a scratched dark-wood table with a
young demon woman. A clock with a cracked face and no hands hangs on the wall behind her. She is held by
four chains: one wound from her **wrist** up to the shoulder, one round her **waist**, one tight round her
**neck**, and one from her **chest** straight up to the clock. Each floor he wins, one chain breaks and her
hair turns a little more pink. In floors 1–2 she never speaks; she only deals. At the very end she stands up,
free, and they smile at each other. In the epilogue his wife (same face, silver ash hair tied up loosely, the same
mole) makes coffee in a sunny kitchen.

Fixed traits (must appear in every version):
- Young woman, slim, very pale skin (faint blue veins at the wrist when chained).
- **Red eyes**, warm like embers under ash, never glowing-evil.
- **Small horns curving backwards** out of the hair.
- **A small mole under her LEFT eye** (the key clue of the ending: keep it visible at any size).
- Hair long, past the shoulders. Colour by stage (see below).

## Make it ours, not a copy
The owner got the idea from a trending drinking-duel game with a pink-haired demon girl. Our character must
not look like that one. Avoid: X or cross-shaped pupils, drool or vomit gags, a drink glass, ram-style
grey curled horns, neon purple club lighting, stitched/torn-shirt punk outfit, cross patterns.
Ideas that belong to our game instead: horns slim and dark like **old clock hands** (one a little shorter, like
an hour hand next to a minute hand); a dress in faded sepia/oxblood cloth like the card backs; a small brass
clock key or broken clock hand as a hair pin; the chains in old dark iron with tiny engraved hour numerals.

## Style (owner, 2026-12-17: changed)
**Proper anime style**, like a hand-drawn anime character designer's model sheet. NOT the game's sepia
engraving, and nothing that looks like generic AI art: no airbrushed glossy rendering, no painterly mush,
no over-detailed noise, no extra fingers, no melted chain links, no random text. Clean confident line art,
cel shading (one or two shadow tones), flat readable colours, consistent proportions between views.

These drawings are also the **reference for a 3D model later**, so they must work as a model sheet:
- Orthographic turnaround (front, side, back, three-quarter), same scale, aligned on horizontal guide
  lines (top of head, eyes, chin, shoulders, waist, knees, feet). Neutral **A-pose**, no perspective.
- Plain light background, no scene, no cropped limbs.
- Separate close-ups: head front + side (hair volume, horn shape and where the horns grow out of the
  head), hands, shoes, the hair pin, one chain link and its cuffs (wrist, waist, neck, chest).
- A colour palette strip with hex codes for skin, eyes, every hair stage, dress, chains, horns.
Chained = cold, low saturation; freed = warm, rosy. Colour lives mostly in the hair and eyes.

## Deliver (all under `public/assets/character/demon-girl/` + a preview page)
1. **Model sheet / turnaround** (most important): freed version AND chained version, front, three-quarter,
   side, back, A-pose, with guide lines, plus the close-ups and colour strip above.
2. **Two key looks**, full body, 1024×1536 PNG:
   - `chained.png`: seated behind the table, all four chains, gloomy, silver ash hair, head slightly bowed.
   - `freed.png`: standing, no chains, silver ash hair, warm light, warm smile.
3. **Hair stages**, bust shots 768×768 PNG, same pose, `stage-0.png` … `stage-4.png`:
   Owner 2026-12-17: hair is **silver with a light ash-grey tint in every stage**, freed and epilogue included
   (not pure white, not pink). Stages differ by chains, expression, light and warmth, not hair colour.
   Chains present per stage: 0 all four · 1 no wrist chain · 2 no waist · 3 no neck · 4 none.
4. **Expressions**, bust, 512×512 each: `neutral`, `glance` (looks up for a moment), `pained` (chain tightens),
   `tiny-smile` (corner of the mouth, gone fast), `encourage` (soft, for when he loses), `smile` (freed).
5. **Epilogue wife** bust 768×768 `wife.png`: same face and mole, silver ash hair tied up loosely, everyday clothes,
   morning light. Horns are **not** shown, or only hinted by the hair shape (the ending stays open).
6. **Layered version for animation later**: for `chained` and `freed`, also export separate transparent PNG
   layers (back hair, body, face, eyes open/closed, mouth shapes, front hair, horns, each chain) so we can
   animate blinking, breathing and chains breaking in canvas without redrawing.
7. A preview page `public/character-preview.html` that shows everything above, with buttons to
   step through stages 0→4 (no script errors on desktop 1280×720 and phone 852×393). Bilingual labels:
   `tr`-style text not needed here; just write each label as "Tiếng Việt / English".
8. One `provenance.yaml` entry per file (tool, prompt, date, `ships: false` because this is a trial).
9. Screenshots of the preview page on desktop and phone in `docs/review/demon-girl/`.

## Checks before you finish
- `node tests/engine-check.js` and `node tests/sim.js 30 1` still pass (they should: no game code changes).
- The mole is under the LEFT eye in every image (her left = viewer's right in a front view).
- Write a 2–3 line plain-Vietnamese summary at the top of the pull request, and list anything you could
  not make.
