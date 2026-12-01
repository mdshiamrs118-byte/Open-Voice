# Open Voice

![icon](docs/icon.png)

An open-source, hands-free voice control app for Android, in the spirit of Google's Voice Access.
Say what you want to do; Open Voice taps, scrolls, types and navigates for you using Android's
Accessibility Service API.

## Commands

| Say | Does |
|---|---|
| `show numbers` / `hide numbers` | Number badges on every tappable element |
| `tap 5`, `double tap 5`, `long press 5` | Act on item 5 |
| `click <text>` | Tap the element whose text or description matches |
| `show grid`, then a cell number | Numbered grid: saying a number zooms in, and clicks on the last step. Works in any app |
| `set grid big` / `medium` / `small` | Big 3×5 → 3×3 → 3×3 → click · Medium 9×15 → 3×3 → click · Small 27×45 → click |
| `undo` (while the grid shows) | Go back one grid step |
| `cancel` | Hide numbers and grid |
| `click mode on` / `stop clicking` | While on, just say the text of a button or link (or its number) and it is clicked. No “click” or “tap” needed. Other commands still work when nothing on screen matches |
| `scroll down/up/left/right`, `scroll to top/bottom` | Scroll |
| `swipe left/right/up/down`, `refresh` | Swipe gestures |
| `go back`, `go home`, `recents`, `notifications`, `quick settings` | Navigation |
| `screenshot`, `lock screen`, `power menu`, `split screen` | System actions |
| `open <app name>` | Launch an app |
| `type <text>`, `start dictation` / `stop dictation` | Typing |
| `select all`, `copy`, `paste`, `cut`, `delete`, `delete word`, `clear text`, `new line`, `enter` | Editing |
| `volume up/down`, `volume full/low`, `volume 40 percent`, `ring volume down`, `mute`, `unmute` | Volume (media, ring, alarm, notification, call) |
| `brightness up/down`, `brightness full/low`, `brightness 60 percent`, `brightness auto` | Screen brightness (needs “Modify system settings”) |
| `turn on/off Wi‑Fi`, `Bluetooth`, `hotspot`, `airplane mode`, `location`, `mobile data`, `NFC`, `do not disturb`, `flashlight`, `auto-rotate`, `battery saver`, `dark mode`, `night light`… | System switches. Any Quick Settings tile name works too, and `toggle <name>` flips it |
| `silent mode`, `vibrate mode`, `ring mode` | Sound mode |
| `pause listening` / `resume listening` | Ignore everything except the wake phrase |
| `show commands`, `stop listening` | Help / stop |

## AI mode

*Settings → Assistant mode* switches between **Normal** (exact phrases from the Commands tab) and
**AI**. AI mode uses a tiny on-device text-embedding model, not a chatbot: it only matches what you
say to the closest command, so everyday wording works (“it's too dark”, “I can't hear it”, “take me
back”). It also splits one sentence into several steps and runs them in order:

- “open Chrome **and then** scroll down” · “turn off Wi‑Fi, Bluetooth **and** airplane mode”
- “search for funny cats on YouTube” (opens the app, taps search, types, presses enter)
- Arguments are picked out by rules: app names from your installed apps, button text from the screen,
  numbers for volume and brightness.
- Your custom commands are matched by meaning too (their name and trigger phrases), and `{text}`
  commands still work by pattern.
- *AI sensitivity* (Strict / Balanced / Loose) controls how sure it must be before acting.
- Disabled commands stay disabled, and “stop macro” cancels a running plan.

**Models** (*Settings → Manage AI models*): download, switch and delete small English embedding models
(about 17–35 MB each) from Hugging Face: bge-micro, MiniLM L6 / L12, multi-qa MiniLM, GTE small, BGE
small, E5 small. You can also add any compatible ONNX model by repo id. Everything runs offline once
downloaded; the first start of a model builds a small index and caches it.

## Smarter AI: three engines

*Settings → Assistant mode → AI engine · API keys · Web AI* chooses what understands you. Whatever you
pick, simple exact commands are handled locally first (switchable), and if the chosen engine fails
Open Voice falls back to the local model.

- **Local**: the on-device model described above. Private and offline.
- **API**: any OpenAI-compatible service. Add as many keys as you like (OpenAI, OpenRouter, Groq,
  Gemini, DeepSeek, Mistral, Together, Cerebras, xAI, or your own server). They are tried top to bottom;
  a key that runs out of quota or is rate limited is parked and the **next key takes over**; when
  **every key is exhausted** it switches to the local model. Each key shows its status, can be tested,
  reordered, reset or edited. Keys are encrypted with the Android Keystore.
- **Web AI**: a chat website (ChatGPT, Gemini, DuckDuckGo AI Chat, DeepSeek, Qwen, Claude, Grok,
  Perplexity, Copilot, Le Chat, Kimi, Z.ai, or any URL) running in a hidden browser. The first time you
  choose one, a login page opens; log in, tap Done, and from then on it works in the background.
  **Clear login** wipes one site's session and cache; **Clear ALL** wipes every web AI.

Online engines receive your request plus your list of installed apps (optional) and visible screen text
(optional, off by default). The AI answers with a plan made of the same actions custom commands use
(open app, click text, type, scroll, keys, toggles, waits, intents, app shortcuts, even if/else), so it can
do multi-step tasks. **Let online AI use Shizuku / Root directly** is off by default; when on, the AI may
also run input/shell actions, and obviously destructive commands are always blocked.

**Experimental: floating Web AI window.** *AI engine → Experimental → Show the Web AI window.* Instead of
running parked off-screen, the web AI's browser appears as a small window over your screen so you can watch
it type your request and write the answer. Drag the title bar to move it. Buttons: ⌨ lets you type in it
(for logins or checks; it turns itself off again before every request so it never steals focus from the app
being controlled), ⤢ cycles small / medium / large, — folds it up to just the title bar, ✕ closes it until the
next request. Its position and size are remembered. ⚙ opens the window's settings.

**Look-only when small:** a window narrower than 260 dp can't be touched inside (touches just move the window, so you
can drag it from anywhere). Make it wider to interact with the page again, or switch this off. **Window look** sliders
(live): opacity, title bar text and button size, window width and height. **Inside the website** sliders resize what
the page itself shows: text size, overall page layout, buttons, icons, and other items (images, input boxes,
media). They use CSS zoom, so the page re-flows instead of blurring; results depend on how each site is built. The title bar shows what it is doing (loading, working,
done, failed).

Web AI depends on each site's page layout and may stop working when a site changes, may show checks, and
may be against a site's terms. API is the more reliable route.

## App layout

A bottom bar with three icons:

- **Home**: the orb. Tap to start, turn listening off and on. It breathes and reacts to your voice.
- **Commands**: your custom commands and every built-in command, each with an on/off switch,
  plus search, New / Examples / Export / Import and Gestures.
- **Settings**: permissions, top bar, grid size, animations, Root / Shizuku, how system switches are
  changed, and external triggers.

The listening notification has a **Turn off / Turn on** button (and **Stop**), so you can pause the
microphone without leaving the app.

## System switches

Flashlight and auto-rotate use direct Android APIs. Everything else (Wi‑Fi, Bluetooth, hotspot,
airplane mode, any other tile) works by opening Quick Settings and tapping the tile, because Android
no longer lets apps flip those directly. In *Settings → System controls* you can switch to Root or
Shizuku to use direct commands instead (`svc wifi enable`, `cmd connectivity airplane-mode enable`…)
where they exist. Tile names depend on your phone and language; use the name you see in Quick Settings.

## Overlays

- **Top bar**: two styles. *Only while speaking* (default) shows your live words and the result
  (for example `“scroll down” → done`), then hides. *Always visible* keeps a `● Listening` pill on
  screen and shows the current mode (dictating, grid step, paused).
- **Tap & swipe indicators**: ripples where it taps, a ring for long-press, arrows for swipes.

Both can be switched off in the app.

## Custom commands

Open the app → **Custom commands**.

- **Trigger phrases**: as many as you like. `{text}` can sit anywhere (`search for {text}`,
  `open {text} app`) and captures what you said there.
- **`{text}` and other placeholders work in every field of every action**: app names, URLs,
  tap positions, wait times, intent extras, shell commands… Also available: `{clipboard}`,
  `{time}`, `{hour}`, `{minute}`, `{date}`, `{weekday}`, `{battery}`, `{app}`, `{app_name}`,
  `{random}`, `{error}`, and your own variables. Modifiers: `{text:url}`, `{text:sh}`,
  `{text:upper}`, `{text:lower}`, `{text:trim}`.
- **Flow control**: *If / Else if / Else / End if*, *Repeat N*, *While*, *End loop*, *Break*,
  *Continue*, *Wait until*, *Stop*, *Try / Catch / End try*, *Run another command*.
  Conditions can be combined (AND / OR) and inverted (NOT). Checks: value comparison
  (equals, contains, starts/ends with, regex, empty, numeric <, >, ≤, ≥), foreground app,
  text on screen, app installed, time window, day of week, battery level, charging, internet,
  Wi-Fi, device locked, orientation, random chance.
- **Variables**: *Set variable* (set, add, subtract, multiply, append, clear; this run or saved
  across runs) and *Read into variable* (clipboard, focused field, screen text, foreground app…).
- **Touch & gestures**: tap / double tap / long press / swipe at a position (in %), recorded
  gestures, scroll, click text.
- **Apps, links & shortcuts**: open app, open link, **trigger another app's shortcut** (the ones
  shown when you long-press an icon; pick with *Browse*), **custom intents** (activity,
  broadcast or service with extras), shell command.
- **Keys & text**: system keys, type text, run a built-in command, copy to clipboard.
- **Feedback**: message in the top bar, speak aloud, vibrate.
- **Repeat** the whole sequence up to 99 times; optionally keep going when an action fails.
- **Run with**: *Normal* (accessibility), *Root* (`su`) or *Shizuku*. Root and Shizuku send taps,
  swipes and key presses as shell `input` commands, can start app shortcuts that aren't
  exported, and unlock the **Shell command** action.
- **Shortcut triggering**: pin a home-screen shortcut for any command, or fire one from other apps
  (turn on *Allow other apps to trigger commands*):
  `adb shell am start -a app.openvoice.action.RUN_COMMAND --es name "My command" --es text "hello"`
- `run <name>` runs a command by name; `stop macro` cancels the running one.
- **Export / Import** via the clipboard (commands and the gestures they use).

Notes: reading `{clipboard}` can return nothing on newer Android when Open Voice isn't the focused
app. App shortcuts only cover the *static* shortcuts an app declares.

## Gestures

Open the app → **Gestures** → **Record new gesture**. After a 5 second countdown you draw over
whatever app is on screen (several strokes, several fingers). Recorded gestures are stored as
screen fractions, so they work on any resolution, and can be used as an action.

## Root and Shizuku

- **Root**: tap *Test root access* once and approve the prompt from your root manager.
- **Shizuku**: install and start Shizuku, then tap *Grant Shizuku permission*.

## Build

GitHub Actions builds the APK on every push (`.github/workflows/android.yml`):
open the **Actions** tab, pick the latest run, and download the **open-voice-debug-apk** artifact.
Push a tag like `v0.1.0` to also attach the APK to a GitHub Release.

Locally (JDK 17 + Android SDK, Gradle 8.7+):

```
gradle assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

## Install & set up

1. Install the APK.
2. On Android 13+, sideloaded apps can't enable accessibility services until you allow it:
   **Settings → Apps → Open Voice → ⋮ → Allow restricted settings**.
3. Open Open Voice → **Enable accessibility service** → turn on Open Voice.
4. **Grant microphone**, then **Start listening**.

## How it works

- `OpenVoiceService`: the AccessibilityService. Reads the UI tree, performs clicks, scrolls, text
  input, gestures and global actions.
- `NumberOverlay`: draws numbered badges in an accessibility overlay window.
- `MacroEngine`: runs custom-command actions in Normal / Root / Shizuku mode.
- `GestureRecorder`: overlay that records multi-touch gestures.
- `ListenService`: foreground service running Android's `SpeechRecognizer` in a loop
  (offline preferred when a language pack is installed).
- `CommandParser`: turns recognised phrases into `Command`s.

## Roadmap

- Offline recognition with Vosk and a restricted command grammar
- Fuzzy matching for `click <text>`
- Settings screen, custom commands, language selection
- Wake word / pause-resume

## License

MIT
