import SwiftUI

struct Editor: View {
    let incoming: Bool
    @State private var savedImport = false
    @Environment(\.dismiss) private var dismiss
    @State private var original: Saved?
    @State private var draft: Document
    @State private var request = ""
    @State private var providerHost = ""
    @State private var showSettings = false
    @State private var showDelete = false
    @State private var showImport = false
    @State private var pasted = ""
    @State private var feedURL = ""
    @State private var approved = false
    @State private var message = ""
    @State private var issue = ""
    @State private var busy = false
    @State private var previous: Document?

    init(route: Route) {
        incoming = route.incoming
        _original = State(initialValue: route.original)
        _draft = State(initialValue: route.document)
        _feedURL = State(initialValue: route.original?.feed?.url.absoluteString ?? "")
        _approved = State(initialValue: route.original?.feed != nil)
    }

    var body: some View {
        NavigationStack {
            Form {
                if !draft.blocks.isEmpty {
                    Section {
                        Card(document: draft, feed: approved ? original?.feed : nil) { i, delta in
                            draft.tap(i, by: delta)
                        }
                        .padding(16).plate(draft.theme.background)
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets(top: 6, leading: 3, bottom: 6, trailing: 5))
                    } header: { Text("Preview") }
                }
                if !message.isEmpty { Text(message).font(.callout) }
                composer
                Section("Appearance") {
                    TextField("Widget title", text: $draft.title)
                    Picker("Theme", selection: $draft.theme) {
                        ForEach(Theme.allCases, id: \.self) { theme in
                            Text(theme.rawValue.capitalized).tag(theme)
                        }
                    }
                    if draft.blocks.contains(where: { $0.type == .counter || $0.type == .check }) {
                        Toggle("Celebrate completed goals and checklists", isOn: Binding(
                            get: { draft.celebrate != false },
                            set: { draft.celebrate = $0 ? nil : false }
                        ))
                    }
                }
                blocks
                if draft.hasFeed { source }
                Section {
                    Button("Copy widget JSON", systemImage: "doc.on.doc") {
                        attempt {
                            let data = try draft.json()
                            _ = try Document.parse(data)
                            UIPasteboard.general.string = data
                            message = "Widget JSON copied."
                        }
                    }
                    if let saved = original {
                        Button("Reload saved version", systemImage: "arrow.clockwise") {
                            attempt {
                                guard let current = try Storage.list().first(where: { $0.id == saved.id }) else {
                                    throw Problem("This widget was deleted.")
                                }
                                original = current
                                draft = current.document
                                feedURL = current.feed?.url.absoluteString ?? ""
                                approved = current.feed != nil
                                previous = nil
                                message = "Loaded the latest saved version."
                            }
                        }
                        Button("Delete widget", role: .destructive) { showDelete = true }
                    }
                }
            }
            .disabled(busy)
            .scrollDismissesKeyboard(.interactively)
            .scrollContentBackground(.hidden)
            .background(Theme.paper.background)
            .navigationTitle(incoming ? "Import widget" : (original == nil ? "New widget" : "Edit widget"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Close") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") { save() }.disabled(busy || draft.blocks.isEmpty)
                }
            }
            .alert("Check your widget", isPresented: Binding(
                get: { !issue.isEmpty }, set: { if !$0 { issue = "" } }
            )) { Button("OK") { issue = "" } } message: { Text(issue) }
            .alert("Saved \(draft.title)", isPresented: $savedImport) {
                Button("Done") { dismiss() }
            } message: {
                Text("Hold your Home Screen. Tap Edit, then Add Widget (or +). Search for Clawed Midgets, pick a size and tap Add Widget. If another design appears, hold it and choose Edit Widget to select \(draft.title).")
            }
            .confirmationDialog("Delete this design and its saved progress?", isPresented: $showDelete,
                                titleVisibility: .visible) {
                Button("Delete", role: .destructive) {
                    attempt {
                        if let original { try Storage.remove(original) }
                        dismiss()
                    }
                }
            }
            .sheet(isPresented: $showSettings, onDismiss: loadProvider) { SettingsView() }
            .onAppear(perform: loadProvider)
        }
    }

    private var composer: some View {
        Section {
            TextField("Make a mint water tracker for eight glasses", text: $request, axis: .vertical)
                .lineLimit(2...6)
            if busy {
                ProgressView("Preparing preview")
            } else {
                Button(providerHost.isEmpty ? "Set up AI" : "Generate", systemImage: "sparkles") {
                    if providerHost.isEmpty { showSettings = true } else { generate() }
                }
            }
            Button("Copy prompt", systemImage: "doc.on.clipboard") {
                attempt {
                    UIPasteboard.general.string = try Exchange.instructions() + "\n" + prompt()
                    message = "Paste this prompt into your assistant, then bring its JSON reply back here."
                }
            }
            DisclosureGroup("Paste JSON", isExpanded: $showImport) {
                TextEditor(text: $pasted).frame(minHeight: 90).font(.system(.caption, design: .monospaced))
                    .textInputAutocapitalization(.never).autocorrectionDisabled()
                    .accessibilityLabel("Widget JSON")
                Button("Preview JSON") {
                    attempt {
                        replace(try Exchange.parseResponse(pasted))
                        pasted = ""
                        showImport = false
                    }
                }
            }
            if let previous {
                Button("Undo replacement") {
                    draft = previous
                    self.previous = nil
                    message = ""
                }
            }
        } header: {
            Text(draft.blocks.isEmpty ? "Describe your widget" : "What would you change?")
        } footer: {
            Text(providerHost.isEmpty
                ? "Start with a block below, connect an AI provider or copy a prompt to ChatGPT."
                : "Generate sends the request and current design to \(providerHost). Review the preview before saving.")
        }
    }

    private var blocks: some View {
        Section {
            ForEach(draft.blocks.indices, id: \.self) { i in
                // Index-based rows can disappear while a field still has focus.
                let item = draft.blocks[i]
                BlockFields(block: Binding(
                    get: { draft.blocks.indices.contains(i) ? draft.blocks[i] : item },
                    set: { if draft.blocks.indices.contains(i) { draft.blocks[i] = $0 } }
                ))
            }
            .onDelete { offsets in
                draft.blocks.remove(atOffsets: offsets)
                if !draft.hasFeed { approved = false; feedURL = "" }
            }
            .onMove { offsets, destination in
                draft.blocks.move(fromOffsets: offsets, toOffset: destination)
            }
            Menu("Add block", systemImage: "plus.circle") {
                ForEach(Block.Kind.allCases, id: \.self) { kind in
                    Button(kind.rawValue.capitalized) { draft.blocks.append(.starter(kind)) }
                        .disabled(kind == .feed && draft.hasFeed)
                }
            }.disabled(draft.blocks.count >= 8)
        } header: {
            HStack { Text("Blocks"); Spacer(); EditButton() }
        } footer: { Text("Open a block to edit it. Place important blocks first for smaller widgets.") }
    }

    private var source: some View {
        Section {
            TextField("https://example.org/update.json", text: Binding(
                get: { feedURL }, set: { feedURL = $0; approved = false }
            ), axis: .vertical).keyboardType(.URL).autocorrectionDisabled().textInputAutocapitalization(.never)
            Toggle("Allow background reads after saving", isOn: $approved)
            if let failure = original?.feed?.failure { Text(failure).foregroundStyle(.red) }
        } header: { Text("Feed permission") } footer: {
            Text("Allow a public HTTPS source returning {\"text\":\"Update\"}. No AI key is sent. Turn off and save to disconnect.")
        }
    }

    private func attempt(_ work: () throws -> Void) {
        do { try work() } catch { issue = error.localizedDescription }
    }

    private func loadProvider() {
        attempt { providerHost = try ProviderSettings.load().flatMap { URL(string: $0.endpoint)?.host } ?? "" }
    }

    private func prompt() throws -> String {
        guard request.fits(4000) else { throw Problem("Describe your request in 1–4000 characters.") }
        return try Exchange.prompt(request, current: draft.blocks.isEmpty ? nil : draft)
    }

    private func replace(_ doc: Document) {
        previous = draft
        draft = doc
        if !doc.hasFeed { approved = false; feedURL = "" }
        message = "Preview updated. Tap Save to keep it."
    }

    private func generate() {
        busy = true
        Task { @MainActor in
            defer { busy = false }
            do {
                guard let provider = try ProviderSettings.load() else { showSettings = true; return }
                var response = try await provider.generate(prompt())
                if draft.celebrate == false && response.celebrate == nil { response.celebrate = false }
                replace(response)
                request = ""
            } catch { issue = error.localizedDescription }
        }
    }

    private func save() {
        attempt {
            let url = try draft.hasFeed && approved ? Network.endpoint(feedURL) : nil
            let saved = try Storage.save(draft, replacing: original, feedURL: url)
            if url != nil {
                Task { _ = try? await Storage.refresh(saved, force: true) }
            }
            if incoming { savedImport = true } else { dismiss() }
        }
    }
}

private struct BlockFields: View {
    @Binding var block: Block
    @State private var series = ""

    var body: some View {
        DisclosureGroup(block.label.isEmpty ? block.type.rawValue.capitalized : block.label) {
            TextField("Label", text: $block.label)
            switch block.type {
            case .text:
                TextField("Text", text: Binding(get: { block.text ?? "" }, set: { block.text = $0 }),
                          axis: .vertical)
            case .counter:
                LabeledContent("Count") {
                    TextField("0", value: $block.value, format: .number.grouping(.never))
                        .keyboardType(.numberPad).multilineTextAlignment(.trailing)
                }
                LabeledContent("Goal") {
                    TextField("1", value: $block.goal, format: .number.grouping(.never))
                        .keyboardType(.numberPad).multilineTextAlignment(.trailing)
                }
            case .check:
                Toggle("Checked", isOn: Binding(get: { block.checked == true }, set: { block.checked = $0 }))
            case .countdown:
                DatePicker("Date", selection: Binding(
                    get: { Day.parse(block.date ?? "") ?? Date() }, set: { block.date = Day.iso($0) }
                ), displayedComponents: .date)
            case .chart:
                TextField("Values separated by commas", text: $series, axis: .vertical)
                    .onChange(of: series) { _, next in
                        let parts = next.components(separatedBy: ",")
                        let numbers = parts.compactMap { Int($0.clean) }
                        block.values = numbers.count == parts.count ? numbers : []
                    }
                    .onAppear { series = (block.values ?? []).map(String.init).joined(separator: ", ") }
                if !block.valid { Text("Use 2–24 whole numbers between 0 and 999999.").font(.caption) }
            case .feed:
                Text("Set the source under Feed permission.").font(.caption)
            }
        }
    }
}
