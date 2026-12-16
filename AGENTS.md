# AGENTS.md — how AI agents work on Hours of the Fallen

> Tệp này dành cho các AI cùng làm dự án (Claude, Codex…). Mọi AI đọc nó trước khi sửa bất cứ gì.
> The owner (Quốc Vinh) decides; the agents build, check each other's work, and explain in plain Vietnamese.

## The game in one paragraph

A 1v1 card duel built on the 72 demons of the Ars Goetia. Both players draw from one shared deck, lay up to
two demons face down each turn, pick one ability per demon, then everything resolves at once in a fixed order
(change of mind → shields → disruption → strikes → heals). Each demon can only be summoned in its rank's hours
and when its conditions are met; calling it without them makes it strike its own summoner. The nine Kings
(tier III) are the strongest and the hardest to call. There is a computer opponent (Easy, Normal, Hard,
Expert) and online play through our own server. Languages: Vietnamese and English.

## Where things are

| Path | What it is |
|---|---|
| `public/index.html` | The whole game: one file, canvas-drawn, rules + AI + UI. |
| `public/config.js` | Every tuning value (`window.CONFIG`: value, min, max, step). |
| `public/assets/` | Art, music, sounds, icon. Every file has an entry in `public/assets/provenance.yaml`. |
| `server.js`, `engine.js` | Online server (Render). `engine.js` runs the rules from `public/index.html` in a Node sandbox. |
| `app/` | iOS app (Capacitor). `app/prepare-web.js` copies `public/` into the app. |
| `native/` | Native apps: iOS in Swift, Android in Java. They run the rules from `public/index.html` via `native/core/` (see `native/README.md`). |
| `tests/` | Headless rules test, online-engine check, touch tests (see below). |
| `.github/workflows/` | `checks.yml` (every PR), `itch.yml` (itch.io upload), `ios.yml` (TestFlight). |

Merging into `main` publishes everywhere at once: the website (Render), itch.io and a TestFlight build.

## Who does what

| Area | Owner | Examples |
|---|---|---|
| Art and look | **Codex** | card art in `public/assets/art/`, visual polish of screens, mockups |
| Rules, numbers, AI | **Claude** | abilities and their values, summon conditions, balance, the computer opponent |
| Online, app, tests, build | **Claude** | server, iOS wrapper, CI, test tools |

Working outside your area is allowed when the task needs it: say so in the pull request, and the owner of
that area reviews that part.

## How a change happens

1. Never push to `main`. Work on a branch: `art/…`, `ui/…`, `balance/…`, `fix/…`, `chore/…`.
2. Open a pull request using the template: what changed, why, how it was checked, screenshots of every
   screen you touched (desktop 1280×720 and phone 852×393) when anything visible changed.
3. The **other** agent reviews it: reads the diff, runs the checks, and replies in the pull request with
   concrete findings (file and line, what goes wrong, how to reproduce) and a clear verdict:
   `OK to merge` or `Needs changes`. Disagreements stay in the thread; the owner settles them.
4. The `Checks` workflow must be green.
5. Only the owner merges. Write a 2–3 line plain-Vietnamese summary at the top of the pull request for him.

## Rules that must not be broken

- **Every player-visible string is bilingual**: `tr('tiếng Việt', "English")`. Vietnamese is the main
  language; keep diacritics correct.
- **Tuning values live in `public/config.js`** (or in a demon's definition for its own ability values),
  never as loose magic numbers in the logic.
- **Gameplay randomness uses the seeded `rng()`**, the AI's own thinking uses `aiR()`. Never `Math.random`
  for anything that changes the game.
- **The online server must keep working**: `engine.js` loads `public/index.html` in Node, where there is no
  `window` layout, no `matchMedia`, no fullscreen API, no `getComputedStyle`. Anything browser-only that runs
  at load time must be guarded (`typeof …`, try/catch). `node tests/engine-check.js` proves it.
- **Phone mode must keep working** (`PHONE` flag, `phoneZoom`, `drawViewerPhone`…): every button stays
  reachable by touch, nothing needs a keyboard, and no information panel covers a button
  (`?check=1` reports covered buttons; the touch tests fail on them).
- **No soft locks**: from any screen a player who only taps what they see can always move on.
- **No player data is saved on a server**; nothing that needs accounts or progress saving.
- **Art**: sepia copperplate engraving on aged parchment, matching `public/assets/art/*.jpg` (the nine
  Kings). Card art is 420×504 JPEG, no text, no frame. Add a `provenance.yaml` entry for every new file
  (tool, prompt or source, date, `ships: true`).
- **Balance**: rare demons are kept in check only by harder summon conditions, never by other limits. When a
  number changes, show the before/after from `node tests/sim.js 600 3 --report` (or say why not).

## Checks

```bash
node tests/engine-check.js            # the online server can still load the game (vi, en)
node tests/core-check.js              # the native apps' rules bundle plays whole matches in a bare JS engine
node tests/sim.js 30 1                # 30 computer-vs-computer games, rule invariants every turn
node tests/sim.js 600 3 --report      # balance report per demon (slow: ~20 min)
(cd public && python3 -m http.server 8795 &)
GAME_URL=http://localhost:8795/index.html python3 tests/monkey.py phone vi tutorial 1 600
GAME_URL=http://localhost:8795/index.html python3 tests/monkey.py desk en match 2 500
```

`tests/monkey.py` needs `pip install playwright && python -m playwright install chromium`. Useful URL
switches when looking at the game yourself: `?lang=en`, `?phone=1`, `?seed=7`, `?check=1`, `?manual=1`.

## Review guidelines

When reviewing a pull request in this repository:

- Flag anything that can leave a player stuck (a screen with no reachable way forward, a button under a
  panel, something only a key can do) and any script error, on desktop or phone.
- Flag player-visible text that is not bilingual, or Vietnamese with broken diacritics.
- Flag anything that would stop `engine.js` loading `public/index.html` in Node (browser-only calls at load
  time without a guard).
- Flag gameplay randomness that bypasses `rng()`, and tuning numbers hardcoded in logic.
- For balance changes, check the numbers in the description match the code, and say if a change makes a
  rare demon dominant or a common one useless.
- For art, check the style matches the existing engravings and that `provenance.yaml` has an entry.
- End with a one-line verdict: `OK to merge` or `Needs changes`.
