import SwiftUI

extension Color {
    static let ink = Color(red: 0.15, green: 0.09, blue: 0.20)
    static let violet = Color(red: 0.38, green: 0.20, blue: 0.70)
    static let lemon = Color(red: 1, green: 0.87, blue: 0.36)
}

extension Theme {
    var background: Color {
        switch self {
        case .paper: return Color(red: 1, green: 0.98, blue: 0.93)
        case .midnight: return .ink
        case .lilac: return Color(red: 0.85, green: 0.79, blue: 1)
        case .mint: return Color(red: 0.72, green: 0.95, blue: 0.86)
        case .peach: return Color(red: 1, green: 0.84, blue: 0.71)
        }
    }
    var foreground: Color { self == .midnight ? .white : .ink }
}

struct Card: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let document: Document
    var feed: Feed?
    var now = Date()
    var limit = 8
    var compact = false
    var target: Saved?
    var onTap: ((Int, Int) -> Void)?

    var body: some View {
        VStack(alignment: .leading, spacing: compact ? 5 : 9) {
            HStack(spacing: 4) {
                Text(document.title).font(.headline.bold()).lineLimit(1)
                Spacer(minLength: 0)
                if let result = document.completion {
                    HStack(spacing: 3) {
                        Image(systemName: "star.fill")
                        if !compact { Text(result) }
                    }
                    .font(.caption2.bold())
                    .foregroundStyle(Color.ink)
                    .padding(.horizontal, 6).padding(.vertical, 3)
                    .background(Color.lemon, in: Capsule())
                    .accessibilityElement(children: .ignore).accessibilityLabel(Text(result))
                    .transition(reduceMotion ? .identity : .scale.combined(with: .opacity))
                }
                if document.blocks.count > limit {
                    Text("+\(document.blocks.count - limit)").font(.caption.bold())
                }
            }
            .animation(reduceMotion ? nil : .spring(response: 0.38, dampingFraction: 0.62), value: document.completion)
            ForEach(Array(document.blocks.prefix(limit).indices), id: \.self) { index in
                let block = document.blocks[index]
                Rectangle().fill(document.theme.foreground.opacity(0.23)).frame(height: 1)
                switch block.type {
                case .counter:
                    if compact {
                        counterTitle(block)
                        counterButtons(index, block)
                    } else {
                        HStack {
                            counterTitle(block)
                            Spacer(minLength: 4)
                            counterButtons(index, block)
                        }
                    }
                case .check:
                    action(index, 1, "\(block.checked == true ? "Uncheck" : "Check") \(block.label)") {
                        HStack {
                            Image(systemName: block.checked == true ? "checkmark.square.fill" : "square")
                            Text(block.label).strikethrough(block.checked == true)
                            Spacer(minLength: 0)
                        }.frame(minHeight: 30).contentShape(Rectangle())
                    }
                case .text, .feed:
                    let value = block.type == .text ? block.text : feed?.text
                    VStack(alignment: .leading, spacing: 2) {
                        Text(block.label + (block.type == .feed && feed?.failure != nil ? " · Offline" : ""))
                            .font(.caption.bold())
                        Text(value ?? (feed == nil ? "Set a source in the app" : "Waiting for data"))
                            .lineLimit(target == nil ? nil : 2)
                    }
                case .countdown:
                    VStack(alignment: .leading, spacing: 1) {
                        Text(block.label).font(.caption.bold())
                        Text(Day.distance(to: block.date ?? "", from: now))
                            .font(.title3.bold().monospacedDigit())
                    }
                case .chart:
                    Text(block.label).font(.caption.bold())
                    bars(block.values ?? [])
                }
            }
        }
        .font(.subheadline.weight(.medium))
        .lineLimit(target == nil ? nil : 1)
        .minimumScaleFactor(0.75)
        .foregroundStyle(document.theme.foreground)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func counterTitle(_ block: Block) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(block.label).font(.caption.bold())
            Text("\(block.value ?? 0) / \(block.goal ?? 1)").font(.title3.monospacedDigit().bold())
        }
    }

    private func counterButtons(_ i: Int, _ block: Block) -> some View {
        HStack(spacing: 10) {
            ForEach([-1, 1], id: \.self) { delta in
                action(i, delta, "\(delta > 0 ? "Add to" : "Subtract from") \(block.label), \(block.value ?? 0)") {
                    Image(systemName: delta > 0 ? "plus" : "minus")
                        .font(.headline.bold())
                        .frame(width: 40, height: 34)
                        .background(document.theme.foreground.opacity(0.13), in: Capsule())
                }
            }
        }
    }

    private func action<Label: View>(_ index: Int, _ delta: Int, _ title: String,
                                     @ViewBuilder label: () -> Label) -> some View {
        Group {
            #if WIDGET_EXTENSION
            if let target {
                Button(intent: TapBlock(target, index, delta)) { label() }
            } else { label() }
            #else
            if let onTap {
                Button { onTap(index, delta) } label: { label() }
            } else { label() }
            #endif
        }.buttonStyle(.plain).accessibilityLabel(Text(title))
    }

    private func bars(_ values: [Int]) -> some View {
        let peak = max(1, values.max() ?? 1)
        return HStack(alignment: .bottom, spacing: 4) {
            ForEach(values.indices, id: \.self) { index in
                RoundedRectangle(cornerRadius: 3)
                    .frame(height: max(2, 36 * CGFloat(values[index]) / CGFloat(peak)))
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(values.map(String.init).joined(separator: ", ")))
    }
}
