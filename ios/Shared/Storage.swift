import Foundation
import WidgetKit

struct Feed: Codable, Equatable {
    let url: URL
    var grant = UUID()
    var text: String?
    var updated: Date?
    var failure: String?
}

struct Saved: Codable, Identifiable {
    var id = UUID()
    var edition = UUID()
    var revision = UUID()
    var document: Document
    var feed: Feed?
}

enum Storage {
    static let kind = "ClawedMidgets.Widget"
    static let changed = Problem("This widget changed since you opened it. Reload before saving.")

    // One coordinated read/modify/write across the editor, launcher actions and feed refreshes.
    private static func access(edit: ((inout [Saved]) throws -> Void)? = nil) throws -> [Saved] {
        guard let name = Bundle.main.object(forInfoDictionaryKey: "SharedGroup") as? String,
              let directory = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: name)
        else { throw Problem("App Group unavailable. Check that both targets have the same signed App Group.") }
        let url = directory.appendingPathComponent("library-v1.json")
        var result: Result<[Saved], Error> = .failure(Problem("Could not access the library."))
        var issue: NSError?
        NSFileCoordinator().coordinate(writingItemAt: url, options: [], error: &issue) { file in
            result = Result {
                var library: [Saved] = []
                if FileManager.default.fileExists(atPath: file.path) {
                    library = try JSONDecoder().decode([Saved].self, from: Data(contentsOf: file))
                }
                if let edit {
                    try edit(&library)
                    try JSONEncoder().encode(library).write(to: file, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
                }
                return library
            }
        }
        if let issue { throw issue }
        return try result.get()
    }

    static func list() throws -> [Saved] { try access() }

    static func save(_ document: Document, replacing original: Saved?, feedURL: URL?) throws -> Saved {
        let valid = try Document.parse(document.json())
        var saved = Saved(id: original?.id ?? UUID(), document: valid)
        if valid.hasFeed, let url = feedURL {
            saved.feed = Feed(url: url)
        }
        _ = try access { items in
            if let old = original {
                guard let index = items.firstIndex(where: { $0.id == old.id && $0.revision == old.revision }) else {
                    throw changed
                }
                if let current = items[index].feed, current.url == saved.feed?.url { saved.feed = current }
                items.remove(at: index)
            }
            items.insert(saved, at: 0)
        }
        reload()
        return saved
    }

    static func remove(_ saved: Saved) throws {
        _ = try access { items in
            guard let index = items.firstIndex(where: { $0.id == saved.id && $0.revision == saved.revision }) else {
                throw changed
            }
            items.remove(at: index)
        }
        reload()
    }

    static func perform(id: UUID, edition: UUID, index: Int, delta: Int) throws {
        _ = try access { items in
            guard let i = items.firstIndex(where: { $0.id == id && $0.edition == edition }) else { return }
            items[i].document.tap(index, by: delta)
            items[i].revision = UUID()
        }
        reload()
    }

    static func refresh(_ item: Saved, force: Bool = false) async throws -> Saved? {
        guard var feed = item.feed else { return item }
        if !force, let stamp = feed.updated, Date().timeIntervalSince(stamp) < 1800 { return item }
        do {
            feed.text = try await Network.fetchFeed(feed.url)
            feed.updated = Date()
            feed.failure = nil
        } catch {
            feed.failure = error.localizedDescription
        }
        let updated = try access { items in
            guard let i = items.firstIndex(where: { $0.id == item.id }),
                  items[i].feed?.grant == feed.grant, items[i].feed?.updated == item.feed?.updated else { return }
            items[i].feed = feed
        }
        if force { reload() }
        return updated.first { $0.id == item.id }
    }

    static func reload() { WidgetCenter.shared.reloadTimelines(ofKind: kind) }
}
