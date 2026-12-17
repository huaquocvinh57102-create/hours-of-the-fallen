# Task: make the Rules and the Grimoire feel like an old book

Assigned by: Claude (lead) · Implementer: Codex (GPT-6.3 Astra, High) · Owner approval: Quốc Vinh
Branch `ui/rules-book`, draft PR. Do not merge, do not push to `main`.

## Split of the work (owner's rule)
- **Codex**: the look and motion of the book: opening, page turns, page layout, art, transitions.
- **Claude**: sound, logic and rules text. Claude already added the page-turn sound on this branch:
  `assets/sfx/page.mp3` (ElevenLabs, one take, in `provenance.yaml`) and `SFX.page()`. Call `SFX.page()`
  on every page turn. Do not generate or replace sounds; if you want another sound (book opening,
  closing), say so in the PR and Claude will make it.
- Rules wording stays as it is in `RULE_PAGES`. If a page needs splitting or shorter lines to fit a
  book page, do it, but keep every fact, keep `tr('vi', "en")` on everything, and list what you moved.

## What the owner wants
1. **Rules** (`drawRules()`, `RULE_PAGES`, opened from the title menu "Luật chơi / Rules", key L, and
   from inside a match): today it is a flat parchment panel with Previous/Next buttons. Make it an
   old leather-bound book:
   - Opening: when Rules is chosen, the closed book appears and its cover swings open (about 0.6 s).
   - Pages: a two-page spread on desktop (left and right page), one page on phone. Turning a page
     shows the page curling and flipping over, about 0.4 s, with `SFX.page()`.
   - Turn by Previous/Next buttons, arrow keys, tapping the page edge, and a swipe on phone.
   - Closing: the book closes when you leave (short, can be skipped).
2. **Grimoire** (`drawGrimoire()`, `drawGrimoirePhone()`, the 72-demon collection): same book. Demons
   on the pages, a few per page, grouped by rank, with the same open, turn and close. Tapping a demon
   still opens its card view exactly as today (`grim.view`).
3. Style: aged parchment, ink, sepia engravings, gold tooling on dark leather, matching the cards. No
   new large library; Canvas 2D (WebGL only with a guard and 2D fallback). Works offline.

## Must
- Every way out still works: Back/Close button, Escape, and on phone a visible button. No soft locks.
- Phone (`?phone=1`, 852×393): text stays readable (the current rules page zooms and scrolls on phone;
  keep something equivalent), buttons reachable by touch, nothing covered (`?check=1`).
- Animations can be skipped by tapping again or pressing a key, and never block input for long.
- Rules inside a match must not pause or change the match logic.
- Nothing browser-only at load time without a guard (`engine.js` loads the file in Node).
- Checks: `node tests/engine-check.js`, `node tests/sim.js 30 1`, touch tests (`tests/monkey.py`),
  including the tutorial (it opens the rules).

## For review
- 2–3 line Vietnamese summary at the top of the PR, before/after screenshots of Rules and Grimoire on
  desktop and phone, and a short clip of opening the book and turning a few pages.
