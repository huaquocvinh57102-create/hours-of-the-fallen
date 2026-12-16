# Handoff: where the project stands (2026-12-16)

Read this and `AGENTS.md` at the start of a new chat. Owner: Quốc Vinh (Vietnamese; call him "ngài", the
assistant speaks as "thần", calm and short).

## Live
- Web: https://hours-of-the-fallen.onrender.com (Render, deploys from `main`)
- itch.io: https://alexandervandorthetoilet.itch.io/hours-of-the-fallen (`.github/workflows/itch.yml`)
- iOS: `app/` (Capacitor) + `.github/workflows/ios.yml`. Compiles on every change; uploads to TestFlight
  once the App Store collaborator adds the four Apple secrets (APPLE_TEAM_ID, ASC_KEY_ID, ASC_ISSUER_ID,
  ASC_KEY_P8). Bundle id `com.huaquocvinh.hoursofthefallen`. Privacy page: `/privacy.html`.

## How work flows
- Claude = lead (rules, numbers, AI, online, app, tests). Codex = art and look. Branch → pull request →
  the other reviews (`@codex review` in a PR comment triggers Codex) → merge.
- `main` is not protected yet (GitHub API denies it from Claude's side); the owner can turn it on later.
- Checks on every PR: `tests/engine-check.js`, `tests/sim.js`, `tests/monkey.py` (`.github/workflows/checks.yml`).

## Done recently
- #2/#3 Kings buffed + Royal Authority (lesser demons can't cancel/turn/carry off/pacify a King).
  600 Expert games: King worth per summon 2.46 → 3.90 HP; data in `docs/balance/`.
- #5 engravings for the four item cards (ElevenLabs gpt-image-2.5-sunburst, 190 credits each).
- #6 the "side 0 wins more" result was a test-tool artifact; fixed (273 vs 299 wins).
- Tutorial soft lock fixed (guide panel covered "Next turn"); phone mode; iOS wrapper.

## Open
- #7 (draft): Bael 3D entrance, brief in `docs/tasks/2026-12-16-bael-3d-entrance.md`. Codex did not pick
  it up from the PR comment; the owner may paste the brief at chatgpt.com/codex instead.
- Rewrite the 72 demon tales (`TALES` in `public/index.html`, vi + en) with the `humanizer` skill; sample
  for Bael approved style: plain storytelling, no AI tells, same facts.
- Card art for the remaining demons in the same sepia engraving style (Kings + items done).
- TikTok series idea about the 72 demons (marketing, later).
