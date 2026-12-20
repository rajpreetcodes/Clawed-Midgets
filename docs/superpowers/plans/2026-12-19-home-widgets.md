# Home Screen widgets implementation plan

### Goal
Build an installable editor and native interactive Home Screen widgets for Android and Apple devices.

### Architecture
Both apps consume the [same portable format](../../../shared/widget.schema.json). User-owned AI settings and feed grants live outside it. Each app validates edits before the user saves them and renders native controls from saved data.

### Stack
Android 12+, Java 17 and RemoteViews. iOS 17+, SwiftUI and WidgetKit. Use platform networking and protected credential stores.

### Design
[Home widgets](../specs/2026-12-19-home-widgets-design.md)

## Contract

Version 1 uses a UTF-8 JSON object up to 16 KiB. It contains exactly `version:1`, a nonblank `title` (1–48 characters), `theme` (paper, midnight, lilac, mint or peach) and an ordered `blocks` array of 1–8 objects. Each block requires a `type` and nonblank `label` (1–64 characters). The only extra fields allowed are below. Count Unicode code points.

| Type | Additional required fields |
| --- | --- |
| text | text, a nonblank string of at most 240 characters |
| counter | value (integer 0–999999) and goal (integer 1–999999) |
| check | checked (boolean) |
| countdown | date (valid Gregorian YYYY-MM-DD, years 0001–9999) |
| chart | values (2–24 integers in 0–999999) |
| feed | none. At most one feed block per document. |

A feed is a user-approved HTTPS GET returning an object with a nonblank `text` string up to 240 characters. Never import a URL or a grant. Keep the last good value separately.

## Work and checks

- [x] Add shared examples in `shared/` and rejection cases in `tools/test_widget.py`. Check them against a JSON Schema with valid dates enforced. Provide a portable instruction file and verify a CLI round trip using a stub server.
- [x] Build the native editor, library and launcher provider in `android/`. Exercise JSON parsing, edits, counters and toggles. Run `./gradlew testDebugUnitTest assembleDebug` and check the APK's manifest and signature.
- [x] Build the SwiftUI editor, shared App Group and interactive WidgetKit extension in `ios/`. Generate the project with XcodeGen. Compile for an unsigned iOS simulator and exercise the document model on macOS.
- [x] On both platforms support direct OpenAI-compatible Chat Completions posting, optional API key and full user-configurable HTTPS endpoint and model. Offer presets. Allow keyless manual exchange with other assistants via copy prompt and paste response. Keep keys out of exported JSON. Test malformed responses and provider failures with fixtures.
- [x] Add build automation, usage instructions, license and limitations. Check the public tree for credentials, publish the repository, then inspect both remote build results. Distinguish compilation from the [device tests](../../verification.md).
