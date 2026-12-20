import Foundation

struct Problem: LocalizedError {
    let errorDescription: String?
    init(_ description: String) { errorDescription = description }
}

extension String {
    var clean: String { trimmingCharacters(in: .whitespacesAndNewlines) }
    func fits(_ limit: Int) -> Bool { !clean.isEmpty && unicodeScalars.count <= limit }
}

enum Day {
    static var calendar: Calendar {
        var result = Calendar(identifier: .gregorian)
        result.timeZone = .autoupdatingCurrent
        return result
    }

    static func parse(_ iso: String) -> Date? {
        let parts = iso.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.map(\.count) == [4, 2, 2],
              parts.allSatisfy({ $0.utf8.allSatisfy { (48...57).contains($0) } }),
              let y = Int(parts[0]), let m = Int(parts[1]), let d = Int(parts[2]),
              y > 0, (1...12).contains(m) else { return nil }
        let leap = y % 400 == 0 || (y % 4 == 0 && y % 100 != 0)
        guard (1...[31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][m - 1]).contains(d) else { return nil }
        return calendar.date(from: DateComponents(year: y, month: m, day: d))
    }

    static func iso(_ date: Date) -> String {
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year!, c.month!, c.day!)
    }

    static func distance(to iso: String, from now: Date) -> String {
        guard let target = parse(iso) else { return "—" }
        let n = calendar.dateComponents([.day], from: calendar.startOfDay(for: now), to: target).day ?? 0
        if n == 0 { return "Today" }
        return "\(abs(n)) \(abs(n) == 1 ? "day" : "days")\(n < 0 ? " ago" : " left")"
    }
}

enum Theme: String, CaseIterable, Codable {
    case paper, midnight, lilac, mint, peach
}

struct Block: Codable, Equatable {
    enum Kind: String, Codable, CaseIterable {
        case text, counter, check, countdown, chart, feed
        var fields: Set<String> {
            switch self {
            case .text: return ["text"]
            case .counter: return ["value", "goal"]
            case .check: return ["checked"]
            case .countdown: return ["date"]
            case .chart: return ["values"]
            case .feed: return []
            }
        }
    }

    var type: Kind
    var label: String
    var text: String?
    var value: Int?
    var goal: Int?
    var checked: Bool?
    var date: String?
    var values: [Int]?

    static func starter(_ type: Kind) -> Block {
        switch type {
        case .text: return Block(type: type, label: "Note", text: "Take a break.")
        case .counter: return Block(type: type, label: "Glasses", value: 0, goal: 8)
        case .check: return Block(type: type, label: "Pack a snack", checked: false)
        case .countdown:
            let target = Day.calendar.date(byAdding: .day, value: 14, to: Date()) ?? Date()
            return Block(type: type, label: "Trip", date: Day.iso(target))
        case .chart: return Block(type: type, label: "This week", values: [3, 1, 4, 1, 5, 9, 2])
        case .feed: return Block(type: type, label: "Latest")
        }
    }

    var valid: Bool {
        guard label.fits(64) else { return false }
        switch type {
        case .text: return text?.fits(240) == true
        case .counter: return (0...999999).contains(value ?? -1) && (1...999999).contains(goal ?? 0)
        case .check: return checked != nil
        case .countdown: return date.flatMap(Day.parse) != nil
        case .chart:
            guard let values, (2...24).contains(values.count) else { return false }
            return values.allSatisfy { (0...999999).contains($0) }
        case .feed: return true
        }
    }
}

struct Document: Codable, Equatable {
    var version = 1
    var title: String
    var theme: Theme
    var blocks: [Block]
    var celebrate: Bool? = nil
    var hasFeed: Bool { blocks.contains { $0.type == .feed } }

    var completion: String? {
        guard celebrate != false else { return nil }
        if blocks.contains(where: { $0.type == .counter && ($0.value ?? 0) >= ($0.goal ?? 1) }) {
            return "Goal reached"
        }
        let tasks = blocks.filter { $0.type == .check }
        guard !tasks.isEmpty, tasks.allSatisfy({ $0.checked == true }) else { return nil }
        return blocks.contains(where: { $0.type == .counter }) ? "List done" : "All done"
    }

    static func fromQR(_ code: String) throws -> Document {
        guard code.hasPrefix("CM1:"), code.utf8.count <= 1444,
              let data = Data(base64Encoded: String(code.dropFirst(4))),
              let raw = String(data: data, encoding: .utf8) else {
            throw Problem("Scan the widget QR code shown under Send to phone on your computer.")
        }
        return try parse(raw)
    }

    static func parse(_ raw: String) throws -> Document {
        guard raw.utf8.count <= 16_384 else { throw Problem("Widget JSON exceeds 16 KiB.") }
        let bytes = Data(raw.utf8)
        guard let root = try? JSONSerialization.jsonObject(with: bytes) as? [String: Any],
              Set(root.keys).subtracting(["celebrate"]) == ["version", "title", "theme", "blocks"],
              let rows = root["blocks"] as? [[String: Any]],
              let doc = try? JSONDecoder().decode(Document.self, from: bytes),
              root["celebrate"] == nil || doc.celebrate != nil,
              doc.version == 1, doc.title.fits(48), (1...8).contains(rows.count),
              doc.blocks.filter({ $0.type == .feed }).count <= 1 else {
            throw Problem("Expected v1 JSON with a title (1–48 characters), theme and 1–8 blocks. Use at most one feed.")
        }
        for (i, block) in doc.blocks.enumerated() {
            guard Set(rows[i].keys) == block.type.fields.union(["type", "label"]), block.valid else {
                throw Problem("Check the label and \(block.type.rawValue) fields in block \(i + 1).")
            }
        }
        return doc
    }

    func json() throws -> String {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys, .withoutEscapingSlashes]
        return String(decoding: try encoder.encode(self), as: UTF8.self)
    }

    mutating func tap(_ index: Int, by delta: Int) {
        guard blocks.indices.contains(index), [-1, 1].contains(delta) else { return }
        if let old = blocks[index].value { blocks[index].value = min(999999, max(0, old + delta)) }
        if let old = blocks[index].checked { blocks[index].checked = !old }
    }

    static var starters: [Document] {
        [
            Document(title: "Water tracker", theme: .mint, blocks: [.starter(.counter)]),
            Document(title: "Scoreboard", theme: .peach, blocks: ["Home", "Away"].map {
                Block(type: .counter, label: $0, value: 0, goal: 11)
            }),
            Document(title: "Checklist", theme: .paper, blocks: ["Keys", "Phone", "Wallet"].map {
                Block(type: .check, label: $0, checked: false)
            }),
            Document(title: "Countdown", theme: .lilac, blocks: [.starter(.countdown)]),
            Document(title: "Activity", theme: .midnight, blocks: [.starter(.chart), .starter(.feed)])
        ]
    }
}
