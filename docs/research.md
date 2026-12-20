# How Claude Home Screen widgets behave

Anthropic's [launch post](https://claude.com/resources/articles/make-widgets) and its [Android](https://support.claude.com/en/articles/18999073) and [iOS](https://support.claude.com/en/articles/18999074) instructions describe a loop. Ask for a widget, review a version, grant any needed access, pin it, then return to the conversation to change it. The launcher owns placement and sizing. Controls can change the display without starting a new chat. Background updates depend on the phone, the data source and the user's permissions.

## Static analysis with REA

On 19 December 2026 we used [morluto/rea](https://github.com/morluto/rea) 7.2.0 to analyze the **public output** of this feature. [Algolab's example](https://github.com/algolabx/algolab-widget/tree/13832a1c54e30f60b3ea3835d2a2785da6dda7ca) publishes the same use case for two platforms. It exposes the decisions a widget author can make. We did not run the example, connect to its services, inspect a private account, or extract the Claude app. No example code or screenshots are redistributed here.

Run these commands in a fresh working directory with Node 24.22.1 and Git. The pinned revision and Windows line endings reproduce our source bytes.

```sh
git clone -c core.autocrlf=true https://github.com/algolabx/algolab-widget.git sample
git -C sample checkout --detach 13832a1c54e30f60b3ea3835d2a2785da6dda7ca
npx --yes --package=rea-agents@7.2.0 rea analyze-javascript-application sample/android --source-path widget.js --json > android-rea.json
npx --yes --package=rea-agents@7.2.0 rea analyze-javascript-application sample/ios --source-path widget.js --json > ios-rea.json
```

The summary is at `summary.normalized_result.summary.statistics`. The full local graph is in the file named by `evidence_bundle.path`. Search its first record's `normalized_result.semantic_graph.nodes` by label. Each platform parsed one JavaScript file with zero parse failures.

| Observation | Android | iOS |
| --- | ---: | ---: |
| Source bytes | 35,440 | 62,963 |
| Syntax tree nodes visited | 8,820 | 24,761 |
| Static function fingerprints | 166 | 550 |
| Nodes labelled `read:/state` | 14 | 43 |
| Layout labels | `Row`, `Column`, `Modifier` | `HStack`, `VStack`, `ZStack` |
| Update and action labels | `loadAll`, `draw`, `action`, `tap` | `load`, `read:/actions`, `isTap` |

### Interpretation

1. Separate layout from data. The graph shows different layout vocabularies for the two exports. Use native renderers with a portable description of what should appear.
2. Separate local actions from refreshes. Reads and writes to state appear alongside tap and loading paths. Keep user progress local and restrict feed updates to a separate display value.
3. Separate the widget from its permissions. We read the two adjacent `widget.json` manifests separately. Both name a prompt, appearance, connector, hosts and update policy. The Android example also declares input. In Clawed Midgets, importing a document grants no network access.
4. Treat refresh intervals as requests. The example asks for five-minute polling. A static file cannot establish whether a phone honors that request. Anthropic describes typical updates every 15–60 minutes. [Android](https://developer.android.com/develop/ui/views/appwidgets/advanced) and [WidgetKit](https://developer.apple.com/documentation/widgetkit/keeping-a-widget-up-to-date) decide when work actually runs.

REA reports incomplete graph coverage. Static labels and fingerprints are evidence of structure, not call counts or a specification of a proprietary runtime. The native apps use an independent format. The example's JavaScript cannot be imported directly.

### Offline cross-check

The first pair uses a connected service. To check whether the layout and state pattern was specific to that service, we ran the same command on the `claude-widget` directory of [a separate, offline tally widget](https://github.com/0xhatter/last-one/tree/93f966d7a67e6ee459a7ff6f300eb5abcdc35b00/claude-widget). REA parsed 16,574 bytes and visited 3,294 syntax nodes without a parse failure. Its graph also contains stack layouts, buttons and local state reads and writes. This supports offering an offline path for counters and similar interactions. It does not imply that Claude's generation step works offline.

### Input checksums

| File | SHA-256 |
| --- | --- |
| `android/widget.js` | `de669e8cd9294f059da8b06f54861e2ba9e3ff912a8b6ee50b1a15bc20c7c3a0` |
| `ios/widget.js` | `4398c4a2523877253fb9a2a3fe42202c42807989a3b6d0d48e550bb2f0d6d272` |
