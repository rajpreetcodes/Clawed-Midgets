<p align="center">
  <img src="docs/assets/Clawed-Midgets.png" width="148" alt="Three tiny clawed friends in lilac, peach and mint">
</p>

<h1 align="center">Clawed Midgets</h1>
<p align="center">Design a widget in a desktop chat. Preview it live. Pin it on Android or iOS.</p>

<p align="center">
  <a href="https://github.com/rajpreetcodes/Clawed-Midgets/actions/workflows/build.yml"><img src="https://github.com/rajpreetcodes/Clawed-Midgets/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-5e43ac" alt="MIT license"></a>
</p>

<p align="center">
  <a href="https://github.com/rajpreetcodes/Clawed-Midgets/releases/download/v0.4.0/ClawedMidgets.exe"><strong>Windows desktop</strong></a>
  · <a href="https://github.com/rajpreetcodes/Clawed-Midgets/releases/download/v0.4.0/Clawed-Midgets-0.4.0.apk"><strong>Android APK</strong></a>
  · <a href="#iphone-setup">iPhone setup</a>
  · <a href="shared/examples">Browse examples</a>
</p>

![A Windows chat with saved conversations on the left, widget commands and replies in the middle and an interactive water tracker on the right](docs/assets/desktop.png)

## Windows desktop

Open **ClawedMidgets.exe** on Windows x64 with the [Microsoft Edge WebView2 Runtime](https://developer.microsoft.com/microsoft-edge/webview2/). The portable app includes .NET. No local server, terminal or installer is required. The Windows binary is unsigned.

1. **Left** — Switch between saved chats, search by title or request with Ctrl K, or start a new widget with Ctrl N.
2. **Center** — Try “Set goal to 10” in the starter conversation. Expand the operations log to inspect local edits, requests and OpenCode invocations. Select an older version to restore it.
3. **Right** — Test counters and checkboxes. Switch between Android and iOS, change the size, or edit the JSON directly. The preview approximates native layouts. Your phone's launcher decides the final spacing.

The app starts offline. Choose **Provider settings** for free-form AI chat. OpenCode CLI uses your installed executable and its configured model. OpenCode Console uses an API key. To use ChatGPT without an API key, select **ChatGPT / copy prompt**, send your request, paste the copied prompt into ChatGPT, then use **Import widget** to bring the answer back.

Use **Send to phone** above the preview to [move your widget to Android or iPhone](#send-to-phone).

Chats and drafts are stored in `%LOCALAPPDATA%\ClawedMidgets\workspace.json`. Windows protects the saved connection using DPAPI for the current user. Switching providers replaces the stored connection. Direct AI requests include the current design and up to five preceding turns. Secrets are excluded from exports. Keep sensitive information out of chat messages.

## Send to phone

Use Clawed Midgets 0.4.0 or newer on both devices. No account, API key or shared Wi-Fi is needed for QR transfers.

1. **On Windows**, click **Send to phone** above your widget and choose Android or iPhone.
2. **On your phone**, open Clawed Midgets and tap **Scan QR**. Allow camera access and scan the code on the computer. Review your widget.
3. **On Android**, tap **Save & pin** and confirm. **On iPhone**, tap **Save**, then hold the Home Screen and choose **Edit → Add Widget** (or **+**). Find **Clawed Midgets**, pick a size and tap **Add Widget**. If the wrong design appears, hold the widget and choose **Edit Widget**.

![Send to phone dialog showing a scannable sample water tracker and the Android instructions](docs/assets/transfer.png)

**First time on Android?** Choose **Get Android app** in the dialog. Use your normal camera for that installer code, then open the installed app and use its scanner for the widget code.

**Can't scan?** Choose **Use a file instead → Save file**. Move `widget.json` to Downloads on Android or Files on iPhone. Tap **Import file** in Clawed Midgets, select the file, then follow step 3. Designs over 1,080 UTF-8 bytes automatically use the file route. Files support up to 16 KiB.

The QR code contains a copy of the widget and its current progress. Anyone who scans it can read the contents. It excludes provider settings, API keys, conversation history and feed connections. Keep private codes off public screens. Later edits and taps stay on each device.

## iPhone setup

There is no App Store or TestFlight release yet. Installing the native app on an iPhone or iPad requires a Mac, Xcode and Apple signing with App Groups. Once installed, use [Send to phone](#send-to-phone) for each widget.

1. Download [Clawed-Midgets-iOS.zip](https://github.com/rajpreetcodes/Clawed-Midgets/releases/download/v0.4.0/Clawed-Midgets-iOS.zip) on a Mac. Unzip it, keep the folders together and open `ios/ClawedMidgets.xcodeproj` in Xcode. The project is already generated.
2. In the project's **Build Settings**, change `BUNDLE_PREFIX` to a unique reverse-domain prefix. In **Signing & Capabilities**, select your team for both **ClawedMidgets** and **HomeWidgets**. Both targets must use the same App Group, `group.<your prefix>.clawedmidgets`.
3. Select your connected iPhone or iPad running iOS 17 or later and run the **ClawedMidgets** scheme.

## What the designer adds

Try **“Make a water tracker.”** A fresh tracker starts at zero with an editable eight-glass target. Tap **+** to log a glass and **−** to undo. The eighth tap earns a badge and a short burst of confetti in the Windows preview. The ninth keeps the badge without replaying the animation. Counters keep their values across midnight.

Every AI request uses [shared design instructions](shared/prompt.txt). They ask the model to respect explicit choices, preserve progress and add one or two useful details. Direct API connections send the instructions separately from the request. OpenCode CLI and copied prompts include both in one message. Responses still have to pass widget validation. Review the preview before saving.

The offline Windows editor handles simple requests too. Try **“Scoreboard, first to 21”** for matching targets or **“Checklist: keys, wallet, tickets”** for tappable items. For **“Countdown to finals”**, it asks for the missing date.

Mobile widgets show a star on completion. Phone launchers control the animation. Ask for **“No animations”** or switch off celebrations in the mobile editor for a quiet design. The optional `"celebrate": false` field requires version 0.3.0 or newer. The preview respects reduced motion and keeps the badge visible.

## Mobile apps

Start with a tracker, checklist, scoreboard or countdown offline. Connect your own AI provider for custom designs, or exchange JSON with ChatGPT, OpenCode or another assistant. The saved widgets run in Android RemoteViews and Apple WidgetKit.

<p align="center">
  <img src="docs/assets/library.png" width="28%" alt="Open Clawed Midgets and choose Scan QR or Import file">
  &nbsp;
  <img src="docs/assets/editor.png" width="28%" alt="Review the imported widget and tap Save and pin">
  &nbsp;
  <img src="docs/assets/home.png" width="28%" alt="A pinned water tracker after incrementing the counter on Android 15">
</p>

> Make a mint study widget. Put a four-session counter first, then a checkbox for flashcards and a chart of my minutes this week: 20, 45, 30, 75, 50, 15, 35.

Try the [study desk example](shared/examples/overview.json). Copy its JSON into the editor, change the theme and save. You can update the counter from the Home Screen.

## First widget

Choose the water tracker. Change the title or goal, preview the result, then save it.

- **Android 12+** • Tap **Pin saved**, or long-press your Home Screen, open Widgets, and select Clawed Midgets.
- **iOS or iPadOS 17+** • Add Clawed Midgets through the widget gallery. Hold the new widget and choose Edit Widget to pick your design.

Tap a control to update the saved value. Copies of the same design share progress. Counters keep their value until you change it, including across midnight.

## Choose your AI

| Route | How to use it |
| --- | --- |
| No account | Start from a template or build a widget block by block. |
| Your own API key | Select OpenAI, Anthropic, OpenRouter, Gemini or OpenCode in provider settings. Confirm the model and HTTPS endpoint, then enter your own key. |
| Custom provider | Enter the complete HTTPS Chat Completions endpoint, model and optional bearer key. The response must include `choices[0].message.content`. |
| ChatGPT or another chat app | In the editor, describe your idea, choose **Copy prompt**, send it to the assistant, then paste the returned JSON into the editor. No API setup required. |
| OpenCode CLI | Use the command below with your existing OpenCode configuration. |

A ChatGPT subscription and OpenAI API billing are separate. Direct generation sends the request and current widget to your selected provider. Review the endpoint before saving a key. The mobile apps keep credentials outside the portable document. Never include a key in prompts, JSON, screenshots or bug reports.

### OpenCode and the portable format

With Python 3.10+ and [OpenCode](https://opencode.ai/docs/cli/) installed, run these commands from the repo root.

```sh
python -m pip install -r tools/requirements.txt
python tools/widget.py opencode "Make a peach scoreboard for two players, first to 11" > game.json
python tools/widget.py check game.json
```

The CLI uses your configured OpenCode model with external plugins disabled (`--pure`, tested on OpenCode 1.18.34). Review the output before importing it. You can also print a self-contained prompt, paste it into a chat app, then validate the reply.

```sh
python tools/widget.py prompt "Change the target to 10" --edit shared/examples/water.json
python tools/widget.py check shared/examples/water.json
python tools/test_widget.py
```

[Widget schema](shared/widget.schema.json) · [Examples](shared/examples) · [Instructions for AI assistants](shared/prompt.txt)

## Build from source

**Windows x64** requires the .NET 10 SDK and WebView2. Python 3.10+ is only needed to run the desktop integration test. It launches an isolated debug window and serves replies on loopback with no API account.

```powershell
dotnet build desktop -c Debug
python desktop/tests/desktop_test.py
dotnet publish desktop -c Release -r win-x64 --self-contained true -o dist/Windows
```

**Android** requires JDK 17, Android SDK platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK folder. Run `gradlew.bat` on Windows in place of `./gradlew`.

```sh
cd android
./gradlew testDebugUnitTest assembleDebug
```

The development APK is at `app/build/outputs/apk/debug/app-debug.apk`.

**iOS** requires macOS, Xcode 16+ and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```sh
cd ios
brew install xcodegen
xcodegen generate
open ClawedMidgets.xcodeproj
```

To install on a device, set a unique `BUNDLE_PREFIX` in `ios/project.yml` before generating. Select your signing team for both targets and provision their matching App Group, `group.<BUNDLE_PREFIX>.clawedmidgets`. Run the ClawedMidgets scheme. Simulator builds in CI do not produce a signed iPhone install.

## What runs on your phone

A v1 widget has up to eight ordered blocks. Text, counters, checkboxes, countdowns, bar charts and one optional feed can be combined. Small widgets prioritize the first blocks. A feed reads a [simple JSON response](shared/feed.json) from an HTTPS URL you approve separately. Refresh timing depends on the operating system. The feed request does not include your AI key.

To try a feed, add a feed block and use the sample URL below. On Android, save the widget first and open **Feed settings**. On iOS, enable background reads and save. Replace the sample with your own endpoint returning a JSON object containing a `text` field of 1–240 characters.

```text
https://raw.githubusercontent.com/rajpreetcodes/Clawed-Midgets/main/shared/feed.json
```

This independent project recreates the core workflow of [Claude Home Screen widgets](https://claude.com/resources/articles/make-widgets). It does not run arbitrary scripts, import Claude's JavaScript exports, connect to private Claude services, or sync across accounts. It has no affiliation with Anthropic.

[REA research notes](docs/research.md) · [Device checks](docs/verification.md) · [MIT license](LICENSE)
