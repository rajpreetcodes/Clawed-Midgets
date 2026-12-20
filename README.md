<p align="center">
  <img src="docs/assets/Clawed-Midgets.png" width="148" alt="Three tiny clawed friends in lilac, peach and mint">
</p>

<h1 align="center">Clawed Midgets</h1>
<p align="center">Describe a Home Screen widget, preview it, and pin it on Android or iOS.</p>

<p align="center">
  <a href="https://github.com/rajpreetcodes/Clawed-Midgets/actions/workflows/build.yml"><img src="https://github.com/rajpreetcodes/Clawed-Midgets/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-5e43ac" alt="MIT license"></a>
</p>

Start with a tracker, checklist, scoreboard or countdown offline. Connect your own AI provider for custom designs, or exchange JSON with ChatGPT, OpenCode or another assistant. The saved widgets run in Android RemoteViews and Apple WidgetKit.

> Make a mint study widget. Put a four-session counter first, then a checkbox for flashcards and a chart of my minutes this week: 20, 45, 30, 75, 50, 15, 35.

Try the [study desk example](shared/examples/overview.json). You can change its theme, rearrange the blocks and update the counter from the Home Screen.

## First widget

1. Open the app and pick the water tracker. Change the title or daily goal.
2. Preview the result, then save it.
3. **Android 12+** • Pin from the app or long-press your Home Screen, open Widgets, and select Clawed Midgets.
4. **iOS or iPadOS 17+** • Add Clawed Midgets through the widget gallery. Hold the new widget and choose Edit Widget to pick your design.
5. Tap a control to update the saved value. Copies of the same design share progress.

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

The CLI uses your configured OpenCode model. Review the output before importing it. You can also print a self-contained prompt, paste it into a chat app, then validate the reply.

```sh
python tools/widget.py prompt "Change the target to 10" --edit shared/examples/water.json
python tools/widget.py check shared/examples/water.json
python tools/test_widget.py
```

[Widget schema](shared/widget.schema.json) · [Examples](shared/examples) · [Instructions for AI assistants](shared/prompt.txt)

## Build from source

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

This independent project recreates the core workflow of [Claude Home Screen widgets](https://claude.com/resources/articles/make-widgets). It does not run arbitrary scripts, import Claude's JavaScript exports, connect to private Claude services, or sync across accounts. It has no affiliation with Anthropic.

[REA research notes](docs/research.md) · [Device checks](docs/verification.md) · [MIT license](LICENSE)
