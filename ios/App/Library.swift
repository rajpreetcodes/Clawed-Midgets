import SwiftUI
import UniformTypeIdentifiers

@main
struct ClawedMidgets: App {
    var body: some Scene {
        WindowGroup { Library().tint(.violet).preferredColorScheme(.light) }
    }
}

struct Route: Identifiable {
    let id = UUID()
    let original: Saved?
    let document: Document
    init(_ draft: Document, original: Saved? = nil) {
        self.document = draft
        self.original = original
    }
}

struct Library: View {
    @Environment(\.scenePhase) private var phase
    @State private var items: [Saved] = []
    @State private var route: Route?
    @State private var settings = false
    @State private var importing = false
    @State private var issue = ""
    @State private var help = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    HStack(spacing: 12) {
                        Image("Friends").resizable().scaledToFit().frame(width: 84)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Clawed\nMidgets").font(.system(.largeTitle, design: .rounded).weight(.black))
                            Text("Your Home Screen studio").font(.caption.bold())
                        }
                    }
                    Button {
                        route = Route(Document(title: "", theme: .lilac, blocks: []))
                    } label: {
                        Label("Make a widget", systemImage: "plus")
                            .font(.headline.bold()).frame(maxWidth: .infinity).padding(14).plate(.lemon)
                    }
                    if !issue.isEmpty { Text(issue).foregroundStyle(.red) }
                    if !items.isEmpty {
                        Text("My widgets").font(.title2.bold())
                        ForEach(items) { item in
                            Button {
                                open(item.id)
                            } label: {
                                Card(document: item.document, feed: item.feed, limit: 3)
                                    .padding(16).plate(item.document.theme.background)
                            }.accessibilityHint("Edit this widget")
                        }
                    }
                    Text("Try a starter").font(.title2.bold())
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 140), spacing: 12)], spacing: 12) {
                        ForEach(Document.starters, id: \.title) { starter in
                            Button {
                                route = Route(starter)
                            } label: {
                                VStack(alignment: .leading, spacing: 8) {
                                    Image(systemName: symbol(starter.blocks[0].type)).font(.title2.bold())
                                    Text(starter.title).font(.callout.bold())
                                }
                                .frame(maxWidth: .infinity, minHeight: 70, alignment: .leading)
                                .padding(12)
                                .foregroundStyle(starter.theme.foreground)
                                .plate(starter.theme.background)
                            }
                        }
                    }
                    Button { importing = true } label: {
                        Label("Import JSON file", systemImage: "doc.badge.plus")
                    }
                    DisclosureGroup("Add to Home Screen", isExpanded: $help) {
                        Text("Save a widget. Touch and hold the Home Screen, tap Edit, then Add Widget. Search for Clawed Midgets and choose a size. Hold the new widget and tap Edit Widget to select the saved design.")
                            .frame(maxWidth: .infinity, alignment: .leading).padding(.top, 8)
                            .font(.callout)
                    }
                }
                .foregroundStyle(Color.ink)
                .buttonStyle(.plain)
                .padding(.horizontal, 20)
                .padding(.bottom, 32)
                .frame(maxWidth: 680)
                .frame(maxWidth: .infinity)
            }
            .background(Theme.paper.background.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("How to pin", systemImage: "questionmark.circle") { help = true; showPinSteps() }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("AI provider", systemImage: "slider.horizontal.3") { settings = true }
                }
            }
            .sheet(isPresented: $settings) { SettingsView() }
            .sheet(item: $route, onDismiss: { load() }) { Editor(route: $0) }
            .onAppear { load() }
            .onChange(of: phase) { _, next in if next == .active { load() } }
            .onOpenURL { url in
                guard url.scheme == "clawedmidgets", url.host == "edit",
                      let id = UUID(uuidString: url.lastPathComponent) else { return }
                if route == nil { open(id) }
            }
            .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .plainText]) { result in
                do {
                    let url = try result.get()
                    let granted = url.startAccessingSecurityScopedResource()
                    defer { if granted { url.stopAccessingSecurityScopedResource() } }
                    let file = try FileHandle(forReadingFrom: url)
                    defer { try? file.close() }
                    guard let data = try file.read(upToCount: 16_385), data.count <= 16_384,
                          let json = String(data: data, encoding: .utf8) else {
                        throw Problem("Select a UTF-8 JSON file of at most 16 KiB.")
                    }
                    route = Route(try Document.parse(json))
                } catch { issue = error.localizedDescription }
            }
        }
    }

    private func load() {
        do { items = try Storage.list(); issue = "" }
        catch { issue = error.localizedDescription }
    }

    private func open(_ id: UUID) {
        load()
        if let current = items.first(where: { $0.id == id }) {
            route = Route(current.document, original: current)
        } else { issue = "This widget is no longer saved. Choose another from your library." }
    }

    private func showPinSteps() {
        issue = "Save a design. Hold the Home Screen, choose Edit → Add Widget → Clawed Midgets. Hold your widget and tap Edit Widget to select a design."
    }

    private func symbol(_ kind: Block.Kind) -> String {
        switch kind {
        case .counter: return "plusminus.circle"
        case .check: return "checklist"
        case .countdown: return "calendar"
        case .chart: return "chart.bar"
        case .text: return "text.alignleft"
        case .feed: return "antenna.radiowaves.left.and.right"
        }
    }
}

extension View {
    func plate(_ color: Color) -> some View {
        let shape = RoundedRectangle(cornerRadius: 16, style: .continuous)
        return background(shape.fill(color).shadow(color: .ink, radius: 0, x: 2, y: 3))
            .overlay(shape.stroke(Color.ink, lineWidth: 2))
    }
}
