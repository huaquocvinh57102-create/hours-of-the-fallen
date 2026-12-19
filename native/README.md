# Native apps / App native

Hai app native cho Hours of the Fallen: **iOS viết bằng Swift (SwiftUI)**, **Android viết bằng Java**.
Luật chơi và máy đối thủ không viết lại: cả hai app chạy chính đoạn script trong `public/index.html`
(gói thành `hotf-core.js`), nên web, server online và app luôn cùng một luật.

| Path | What it is |
|---|---|
| `build-core.js` | Builds `core/build/hotf-core.js` = `core/preamble.js` + `public/config.js` + the game's script + `core/api.js`. |
| `core/preamble.js` | A quiet stand-in page for a bare JS engine (no window, no canvas, no web helpers). Changes no rule. |
| `core/api.js` | `HOTF.call(name, argsJson) → json`: `newMatch`, `view`, `swap`, `check`, `reveal`, `card`, `catalog`, `tutorialGive`, and for online play `netStart`, `netHand`, `netResult`, `netEnd`, `netDraft`. Follows the web game's turn step by step. |
| (both apps) | Title, guided first match, play the computer (4 levels), online play through the game's server (`server.js`: quick match, private room, rematch, reconnect), rules book, Grimoire, music and sounds from `public/assets`, reveal told line by line. |
| `render-cards.js`, `cards/` | Every card face drawn by the web game's own `drawCard` (headless Chromium), saved as JPEG for both apps. Run `node native/render-cards.js` after changing how cards look or adding art; `tests/core-check.js` fails if a face is missing. |
| `android/` | Java app, runs the bundle in QuickJS (`wang.harlon.quickjs:wrapper-android`). Gradle builds the bundle first. |
| `ios/` | Swift app, runs the bundle in JavaScriptCore. `project.yml` for XcodeGen; a build phase writes the bundle into the app. |

## Build

```bash
node tests/core-check.js                      # the bundle plays whole matches in an empty JS context
node tests/core-online-check.js               # two bundles play each other through server.js
gradle -p native/android assembleDebug        # Android APK (needs the Android SDK, JDK 17, Node)
cd native/ios && xcodegen && open HoursOfTheFallen.xcodeproj   # iOS (Mac, Xcode, Node)
```

Store release (signing, texts, images, upload): see [`store/README.md`](../store/README.md).

CI: `.github/workflows/native.yml` builds both on every pull request and keeps the Android APK as a
download. Nothing is signed or uploaded to a store from there.

## Rules for changes

- Never change a rule in Swift or Java. Rules change in `public/index.html`; the apps pick it up.
- If the web game's turn flow changes (`startPlan`, `doReveal`, `nextEffect`, `finishTurn`), update
  `core/api.js` to match, and keep `tests/core-check.js` green.
- Every visible string in the apps is bilingual: `tr("tiếng Việt", "English")` in both Swift and Java.
- The iOS native app uses the bundle id `com.huaquocvinh.hoursofthefallen.native` for now, so it does not
  clash with the Capacitor app in `app/` that TestFlight builds. Switch when the native app replaces it.
