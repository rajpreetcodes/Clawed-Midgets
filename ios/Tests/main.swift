import Foundation

func expectInvalid(_ raw: String) {
    do {
        _ = try Document.parse(raw)
        fatalError("Accepted invalid document: \(raw.prefix(150))")
    } catch {}
}

for name in ["water", "scoreboard", "checklist", "countdown", "overview"] {
    let raw = try String(contentsOfFile: "../shared/examples/\(name).json", encoding: .utf8)
    let document = try Document.parse(raw)
    let roundTrip = try Document.parse(document.json())
    precondition(roundTrip == document)
}

let sample = #"{"version":1,"title":"Hi","theme":"paper","blocks":[{"type":"counter","label":"C","value":1,"goal":2},{"type":"check","label":"T","checked":false}]}"#
for (old, new) in [("paper", "green"), ("Hi", " "), ("Hi", String(repeating: "x", count: 49)),
                   ("\"value\":1", "\"value\":true"), ("\"value\":1", "\"value\":-1"),
                   ("\"goal\":2", "\"goal\":0"), ("\"goal\":2", "\"goal\":2,\"extra\":null"),
                   ("false", "0"), ("\"version\":1", "\"version\":2"), ("\"version\":1", "\"version\":1,\"url\":\"bad\"")] {
    expectInvalid(sample.replacingOccurrences(of: old, with: new))
}
expectInvalid(sample + String(repeating: " ", count: 16_384))
let counter = #"{"type":"counter","label":"C","value":1,"goal":2}"#
for bad in [#"{"type":"feed","label":"A"},{"type":"feed","label":"B"}"#,
            #"{"type":"chart","label":"A","values":[0]}"#,
            #"{"type":"countdown","label":"A","date":"2025-02-29"}"#] {
    expectInvalid(sample.replacingOccurrences(of: counter, with: bad))
}
var draft = try Document.parse(sample)
draft.tap(0, by: -1)
draft.tap(0, by: -1)
draft.tap(1, by: 1)
precondition(draft.blocks[0].value == 0 && draft.blocks[1].checked == true)
precondition(Day.parse("2024-02-29") != nil && Day.parse("2024-02-30") == nil)
precondition(Day.parse("0000-01-01") == nil && Day.parse("2100-02-29") == nil)
precondition(Day.parse("2026-01-1") == nil)
for starter in Document.starters {
    let loaded = try Document.parse(starter.json())
    precondition(loaded == starter)
}
print("Shared examples, validation, counter bounds, toggles and calendar checks passed.")
