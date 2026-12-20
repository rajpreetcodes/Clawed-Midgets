import AppIntents
import SwiftUI
import WidgetKit

struct Choice: AppEntity {
    static var typeDisplayRepresentation: TypeDisplayRepresentation = "Saved widget"
    static var defaultQuery = Choices()
    let id: String
    let title: String
    var displayRepresentation: DisplayRepresentation { DisplayRepresentation(title: "\(title)") }

    init(_ item: Saved) {
        id = item.id.uuidString
        title = item.document.title
    }
}

struct Choices: EntityQuery {
    func entities(for identifiers: [String]) async throws -> [Choice] {
        try Storage.list().map(Choice.init).filter { identifiers.contains($0.id) }
    }
    func suggestedEntities() async throws -> [Choice] { try Storage.list().map(Choice.init) }
    func defaultResult() async -> Choice? { try? await suggestedEntities().first }
}

struct ChooseWidget: WidgetConfigurationIntent {
    static var title: LocalizedStringResource = "Choose a widget"
    @Parameter(title: "Saved widget") var widget: Choice?
}

struct TapBlock: AppIntent {
    static var title: LocalizedStringResource = "Update a widget"
    static var isDiscoverable: Bool = false
    @Parameter(title: "Widget ID") var identifier: String
    @Parameter(title: "Edition") var edition: String
    @Parameter(title: "Block index") var index: Int
    @Parameter(title: "Change") var delta: Int

    init() {}
    init(_ item: Saved, _ index: Int, _ delta: Int) {
        identifier = item.id.uuidString
        edition = item.edition.uuidString
        self.index = index
        self.delta = delta
    }
    func perform() async throws -> some IntentResult {
        if let uuid = UUID(uuidString: identifier), let revision = UUID(uuidString: edition) {
            try Storage.perform(id: uuid, edition: revision, index: index, delta: delta)
        }
        return .result()
    }
}

struct Entry: TimelineEntry {
    var date = Date()
    let item: Saved?
}

struct Provider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> Entry { Entry(item: Saved(document: Document.starters[0])) }

    private func selection(_ intent: ChooseWidget) -> Saved? {
        guard let identifier = intent.widget?.id else { return nil }
        return try? Storage.list().first { $0.id.uuidString == identifier }
    }

    func snapshot(for configuration: ChooseWidget, in context: Context) async -> Entry {
        let selected = selection(configuration)
        if selected == nil && context.isPreview { return placeholder(in: context) }
        return Entry(item: selected)
    }

    func timeline(for configuration: ChooseWidget, in context: Context) async -> Timeline<Entry> {
        var item = selection(configuration)
        if let current = item, current.feed != nil {
            do { item = try await Storage.refresh(current) } catch { item = current }
        }
        let now = Date()
        let tomorrow = Day.calendar.date(byAdding: .day, value: 1, to: Day.calendar.startOfDay(for: now))
        let next = min(tomorrow ?? .distantFuture, now.addingTimeInterval(item?.feed == nil ? 21600 : 1800))
        return Timeline(entries: [Entry(date: now, item: item)], policy: .after(next))
    }
}

struct Face: View {
    @Environment(\.widgetFamily) var size
    let entry: Entry

    var body: some View {
        Group {
            if let item = entry.item {
                let small = size == .systemSmall
                let rows = small ? 1 : size == .systemMedium ? 2 : size == .systemLarge ? 4 : 5
                Card(document: item.document, feed: item.feed, now: entry.date, limit: rows,
                     compact: small, target: item)
                    .widgetURL(URL(string: "clawedmidgets://edit/\(item.id.uuidString)"))
            } else {
                Text("Save a widget in Clawed Midgets, then hold here and choose Edit Widget.")
                    .font(.subheadline.bold()).foregroundStyle(Color.ink)
            }
        }
        .containerBackground(for: .widget) {
            (entry.item?.document.theme ?? .paper).background
        }
    }
}

@main
struct HomeWidgets: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: Storage.kind, intent: ChooseWidget.self, provider: Provider()) { Face(entry: $0) }
            .configurationDisplayName("Clawed Midgets")
            .description("Pick a design from your library. Tap to change a counter or check items off.")
            .supportedFamilies([.systemSmall, .systemMedium, .systemLarge, .systemExtraLarge])
    }
}
