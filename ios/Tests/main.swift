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
var water = Document.starters[0]
for _ in 0..<7 { water.tap(0, by: 1) }
precondition(water.completion == nil)
water.tap(0, by: 1)
precondition(water.completion == "Goal reached")
water.tap(0, by: 1)
precondition(water.completion == "Goal reached")
water.celebrate = false
let quietWater = try Document.parse(water.json())
var travel = quietWater
travel.title = "Water 💧 पानी"
let payload = Data(try travel.json().utf8).base64EncodedString()
let received = try Document.fromQR("CM1:" + payload)
precondition(received == travel)
for invalid in ["https://example.org", "CM2:" + payload, "CM1:!", "CM1:e30=", "CM1:/w==", "CM1:" + String(repeating: "a", count: 1444)] {
    precondition((try? Document.fromQR(invalid)) == nil)
}
precondition(quietWater.celebrate == false && quietWater.completion == nil)
for invalid in ["null", "1", "\"false\""] {
    expectInvalid(try water.json().replacingOccurrences(of: "false", with: invalid))
}
draft.tap(0, by: -1)
draft.tap(0, by: -1)
draft.tap(1, by: 1)
precondition(draft.blocks[0].value == 0 && draft.blocks[1].checked == true)
precondition(draft.completion == "List done")
draft.tap(1, by: 1)
precondition(draft.completion == nil)
precondition(Day.parse("2024-02-29") != nil && Day.parse("2024-02-30") == nil)
precondition(Day.parse("0000-01-01") == nil && Day.parse("2100-02-29") == nil)
precondition(Day.parse("2026-01-1") == nil)
for starter in Document.starters {
    let loaded = try Document.parse(starter.json())
    precondition(loaded == starter)
}
print("Shared examples, validation, counter bounds, toggles and calendar checks passed.")
