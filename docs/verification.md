# Release checks

## v0.4.0 results

The [release build](https://github.com/rajpreetcodes/Clawed-Midgets/actions/runs/50621051232) compiled the Windows and Android apps, tested the shared format, built the iOS simulator app and extension, then unzipped and compiled the iPhone project for an unsigned device build. The Windows transfer screenshot was decoded locally with the same ZXing library and document parser used by Android. The water tracker retained its title, 8/8 progress and completion state.

The [Android 15 emulator run](https://github.com/rajpreetcodes/Clawed-Midgets/actions/runs/50623331425) installed the public APK, selected the sample file in Downloads using keyboard navigation, then saved and pinned the design. It checked increment, decrement, completion, overshoot and undo. The mobile screenshots in the README come from that run. Physical camera scanning and signed iPhone installation remain unverified.

## v0.1.0 results

The [release build](https://github.com/rajpreetcodes/Clawed-Midgets/actions/runs/50590585872) passed Android compilation, unit tests and lint, Swift model checks on macOS, the iOS simulator build including the WidgetKit extension, and the shared format tests. Android lint reported two non-blocking layout warnings about nested weights and asymmetric padding in the single-counter layout.

The [Android 15 emulator run](https://github.com/rajpreetcodes/Clawed-Midgets/actions/runs/50590590616) downloaded the public release, checked its SHA-256 digest, installed it, saved and pinned the water tracker, then incremented and decremented the counter. The observed values were 0, 1 and 0.

The OpenCode bridge passed a local end-to-end test with OpenCode 1.18.34, an isolated profile and a fixture Chat Completions server. The test checked the request and validated the returned scoreboard document. No live paid model was exercised. Apple signing, on-device WidgetKit interaction, long-running refresh behavior and the remaining manual checks below still require device verification.

## First useful result

A first-time user without an account should be able to create a water counter, preview it, pin it, and see its value rise after one tap. Test this path first. Compare the editor, the Home Screen and the data after relaunch. A screenshot of an editor alone cannot establish that any launcher interaction works.

A developer adding a new widget should be able to start with a working example, change one block, and import it on either platform. Keep the format small enough to read. Add a new block only when both native renderers and the shared fixtures can describe it.

## Interaction matrix

| Check | Exercise | Pass condition |
| --- | --- | --- |
| First launch | Disable networking. Create a starter. | No key, registration or request required. |
| Revision | Change the counter goal, title and theme. | Preview changes before accepting. Cancelling preserves the saved version. |
| Placement | Add A twice. Add B once. Change A. | Both copies of A agree. B remains unchanged. |
| Sizing | Resize from compact to large. Try large text and a long title. | Primary value remains legible. More rows appear as space permits. |
| Accessibility | Use TalkBack or VoiceOver for the first action. | Control identifies the item and operation. State is readable without color. |
| Persistence | Kill the app, tap the widget, relaunch. | The saved value agrees with the launcher. |
| Time | Choose tomorrow in local time. Cross midnight. | Countdown advances on the next render, including across daylight-saving transitions. |
| Consent | Import a document with a feed slot. | It makes no request until a URL is explicitly configured. |
| Provider | Use a test endpoint. Revise a saved document. | Only the chosen endpoint receives model input. A bad response cannot replace the saved document. |
| Conflict | Tap a pinned counter while editing the same document. | Saving the stale draft cannot silently erase the tap. |
| Interchange | Export on one platform. Import into the other. | Labels and progress survive. Credentials and feed grants stay on the original device. |
| Removal | Remove a pinned instance. Then delete the saved document. | Removal preserves data. Deletion makes old instances inert. |

## Failure and recovery

| Failure | Impact | Expected response | Regression check |
| --- | --- | --- | --- |
| Malformed or oversized document | Broken layout or memory use | Bound size and validate before storage. | Reject invalid examples and preserve existing documents. |
| Unreachable or slow provider | Editor seems stuck | Show a retryable error and preserve the draft. | Disconnect during generation. |
| Unexpected redirect | Credentials or data reach another host | Refuse redirects on credentialed requests. | A redirect target must see no authorization header. |
| Feed offline or malformed | Stale external data | Keep the last readable value. | Return an error after a successful fetch. |
| Feed revoked during a fetch | Late response overwrites local edits | Check the current grant before applying a result. | Remove the URL before completion. |
| Launcher denies pinning | No widget appears | Retain the saved widget and explain manual placement. | Decline the system sheet. |
| Device restricts background work | Missed refresh | Avoid promises of exact timing. Refresh on the next permitted opportunity. | Use battery saver and reopen the app. |
| Unsupported format version | Lossy round trip | Refuse the document. Do not implicitly migrate. | Increment the version in an exported example. |

## Release decisions

| Area | Decision | Reason |
| --- | --- | --- |
| Product | Start with offline examples and optional model access. | The first widget should work even when the provider is unavailable. |
| Visual design | Reserve the illustrated artwork for the project identity. | A compact launcher widget should give priority to content and actions. |
| Trust | Separate model suggestions, local actions and approved network reads. | Untrusted text must never become executable code or a permission grant. |
| State | Keep a document per saved widget. | Different instances can share progress without overwriting another design. |
| Delivery | Build the mobile targets separately against common fixtures. | One passing platform cannot validate the other. |
| Maintenance | Keep provider secrets and user data off the issue tracker. | Reports need only a minimal redacted example, platform, app version and steps. |

Run the automated checks on every change. Before a device release, record the OS, launcher, exact revision, working paths and failures for this matrix. A successful simulator build verifies compilation only.
