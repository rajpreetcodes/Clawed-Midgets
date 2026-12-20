# Clawed Midgets design

Build an independent, MIT-licensed way to describe a Home Screen widget in a chat, revise its appearance or behavior, preview it, and use it on an Android phone, iPhone or iPad. The test of success is a useful, persistent widget on a real launcher. A web demo alone would miss that goal.

## Approaches

The owner chose two native apps with a shared format. Android alone would be faster to verify but leave out Apple devices. Two unrelated widget languages would make examples and model prompts drift. Use Android RemoteViews and Apple WidgetKit with a single versioned JSON document. This trades arbitrary scripting for predictable rendering and actions on both platforms.

## First run

Open a gallery or start a new chat. Try a water tracker, scoreboard, checklist or countdown without a key. With a user-configured OpenAI-compatible chat completions endpoint and model, describe custom combinations and revise the current document. Preview before saving. Edit or delete saved widgets, import and export JSON, and choose which saved widget each Home Screen instance displays. Pin through the launcher on Android or the WidgetKit gallery on Apple devices. Tapping controls updates durable state. Multiple copies of the same widget share progress.

The editor uses clear outlined controls, a light paper background, dark ink and violet highlights. The project avatar shows three tiny clawed creatures in lilac, peach and mint. Widgets have their own theme, readable labels, a useful compact layout, and additional rows when expanded. A saved widget survives a failed edit, offline launch or failed refresh.

## Runtime

A widget contains a title, theme and ordered blocks for text, counters with goals, checkable items, day countdowns and numeric charts. Local actions mutate only the chosen block. Dates follow the device calendar. The apps validate generated and imported documents, limit their size and complexity, and never evaluate generated code. A separately approved HTTPS JSON feed can update content in the background. Revoke access, retain the last good snapshot on failure, and respect operating system scheduling. No background model calls. A model request includes the prompt and current widget content only after the user enables the provider. Keep credentials in platform-protected storage and outside exports, extension data and source control.

Offline creation offers named starters and simple edits. Free-form requests use the configured model. Edits start with the latest saved values. The user reviews the whole replacement before saving and must reload if the original changed in the meantime. A refresh can update only a dedicated read-only text block. Each feed URL is entered explicitly in the app, never through a model response or an import.

## Scope and verification

Use REA on public, independently published Claude Home Screen widget examples and record the evidence and limitations. No Claude client code, private APIs, account access, paid-plan bypass, or promise of proprietary connector compatibility. This targets the user-facing workflow. Arbitrary generated JavaScript, account sync and Claude's hosted automations are outside the first release.

Ship source, shared examples, a format contract, build instructions, tests and a feature comparison. Use the three-character avatar for the app and README. Public GitHub Actions verify the Apple simulator build on macOS. Record any unverified device behavior separately.

## AI integrations

Users can supply a provider endpoint, model and optional API key or exchange a prompt and JSON with another assistant. Support OpenCode via its API and CLI, and ChatGPT via manual exchange. The OpenAI API uses separate credentials and billing. The shared format keeps saved widgets independent of the provider.
