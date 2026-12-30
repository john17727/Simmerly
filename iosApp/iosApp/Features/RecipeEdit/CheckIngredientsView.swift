import Shared
import SwiftUI

/// Checking what the server read before it goes in the recipe. A phone lists the lines and pushes
/// the open one; wider layouts show it beside the list. Which line is open lives in the view model,
/// so resizing the window keeps the place. Mirrors CheckIngredients.kt.
struct CheckIngredientsView: View {
    let state: RecipeEditState
    let check: CheckState
    let wide: Bool
    let onEvent: (RecipeEditIntent) -> Void
    /// Follows adding the ingredients.
    let onDone: () -> Void

    private var isReady: Bool { !check.isReading && !check.isFailed }

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(OpenSimmerColor.background)
            .navigationTitle("Check ingredients")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if isReady {
                    ToolbarItem(placement: .primaryAction) {
                        // Its title would squeeze the screen's own on a phone.
                        ReadAgainMenu(title: "Read all again", iconOnly: !wide, all: true, state: state, onEvent: onEvent)
                    }
                }
            }
            .navigationDestination(isPresented: Binding(
                get: { !wide && state.check?.current != nil },
                set: { if !$0 && state.check?.current != nil { onEvent(CheckIntent.BackToList.shared) } }
            )) {
                Lasting(check.current) { line in
                    CheckLineScreen(state: state, check: check, line: line, onEvent: onEvent)
                }
            }
            // A swipe would throw the checking away.
            .interactiveDismissDisabled()
    }

    @ViewBuilder
    private var content: some View {
        if check.isReading {
            ContentUnavailableView {
                ProgressView().controlSize(.large).padding(.bottom, 8)
                Text(check.sources.count == 1 ? "Reading 1 ingredient" : "Reading \(check.sources.count) ingredients")
            } description: {
                Text("Your server is splitting each line into amount, unit and food.")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        } else if check.isFailed {
            failed
        } else if wide {
            columns
        } else {
            CheckLineList(check: check, selecting: false, onEvent: onEvent)
                .safeAreaInset(edge: .bottom, spacing: 0) { footer }
        }
    }

    private var failed: some View {
        ContentUnavailableView {
            EmptyStateLabel("The ingredients couldn’t be read", systemImage: "icloud.slash")
        } description: {
            Text("Your server didn’t finish. Nothing in your recipe changed. Try again, or read them another way.")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        } actions: {
            Button("Try again") { onEvent(CheckIntent.ReadAllAgain(reader: nil)) }
                .filledButton()
            ReadAgainMenu(title: "Read another way", all: true, state: state, onEvent: onEvent)
                .outlinedButton()
            if !check.isMatch {
                Button("Add as plain text") {
                    onEvent(CheckIntent.AddAsText.shared)
                    onDone()
                }
            }
        }
    }

    private var columns: some View {
        HStack(spacing: 0) {
            CheckLineList(check: check, selecting: true, onEvent: onEvent).frame(width: 344)
            Divider().overlay(OpenSimmerColor.outlineVariant)
            Group {
                if let line = check.current {
                    CheckLineForm(state: state, check: check, line: line, wide: true, onEvent: onEvent)
                        .id(line.key)
                        // Beside another column, a form drops its leading margin.
                        .contentMargins(.horizontal, 20, for: .scrollContent)
                } else {
                    nothingOpen
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) { footer }
    }

    private var nothingOpen: some View {
        let left = Int(check.leftToCheck)
        return ContentUnavailableView {
            if left == 0 {
                Label { Text("Everything’s checked") } icon: {
                    Image(systemName: "checkmark.circle").foregroundStyle(OpenSimmerColor.tertiary)
                }
            } else {
                Image(systemName: "exclamationmark.circle").font(.system(size: 40)).foregroundStyle(OpenSimmerAmber.content)
            }
        } description: {
            if left == 0 {
                Text("Pick any ingredient to change it, or use them as they are.")
            } else if left == 1 {
                Text("1 ingredient still needs a choice. Skip and it stays as plain text.")
            } else {
                Text("\(left) ingredients still need a choice. Skip and they stay as plain text.")
            }
        }
    }

    private var footer: some View {
        let left = Int(check.leftToCheck)
        return CheckFooter {
            Spacer()
            if left > 0 {
                Button("Skip the rest", action: apply).buttonStyle(.borderless)
                if wide && check.current != nil {
                    CheckNextButton(check: check, onEvent: onEvent)
                } else {
                    CheckMainButton(title: String(localized: "Check \(left)")) { onEvent(CheckIntent.Start.shared) }
                }
            } else {
                CheckMainButton(title: applyLabel, action: apply)
            }
        }
    }

    private var applyLabel: String {
        let kept = Int(check.keptCount)
        if kept == 0 { return String(localized: "Done") }
        if check.isMatch { return String(localized: "Use these \(kept)") }
        return kept == 1 ? String(localized: "Add 1 ingredient") : String(localized: "Add \(kept) ingredients")
    }

    private func apply() {
        onEvent(CheckIntent.Apply.shared)
        onDone()
    }
}

// MARK: - The list

/// The lines in two groups. With `selecting` the open one is marked, as it shows beside the list.
private struct CheckLineList: View {
    let check: CheckState
    let selecting: Bool
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        let left = Int(check.leftToCheck)
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 4) {
                    FlowLayout(spacing: 8) {
                        chip("\(check.lines.count - left) ready", icon: "checkmark.circle", OpenSimmerColor.tertiaryContainer, OpenSimmerColor.onTertiaryContainer)
                        if left > 0 {
                            chip("\(left) to check", icon: "exclamationmark.circle", OpenSimmerAmber.container, OpenSimmerAmber.content)
                        }
                    }
                    .padding(.horizontal, 8)
                    group(left > 0 ? "Needs a look" : "You checked these", check.flagged)
                    group("Read without problems", check.ready)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 12)
            }
            // "Next" can open one that has scrolled out of the list.
            .onChange(of: check.current?.key) { _, key in
                if selecting, let key { withAnimation { proxy.scrollTo(key) } }
            }
        }
    }

    @ViewBuilder
    private func group(_ title: LocalizedStringKey, _ lines: [CheckLine]) -> some View {
        if !lines.isEmpty {
            Text(title)
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 8)
                .padding(.top, 12)
                .accessibilityAddTraits(.isHeader)
            ForEach(lines, id: \.key) { line in
                CheckLineRow(line: line, selected: selecting ? line.key == check.current?.key : nil) {
                    onEvent(CheckIntent.Open(key: line.key))
                }
            }
        }
    }

    private func chip(_ text: LocalizedStringKey, icon: String, _ container: Color, _ content: Color) -> some View {
        IconLabel(text, systemImage: icon)
            .font(OpenSimmerFont.labelLarge)
            .foregroundStyle(content)
            .padding(.horizontal, 12)
            .frame(minHeight: 32)
            .background(container, in: Capsule())
    }
}

private struct CheckLineRow: View {
    let line: CheckLine
    /// Nil where rows open a screen of their own.
    let selected: Bool?
    let action: () -> Void

    var body: some View {
        let asWritten = line.needsCheck || line.asText || line.removed
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon).foregroundStyle(tint).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(asWritten ? AttributedString(line.input) : settled)
                        .font(OpenSimmerFont.bodyMedium)
                        .strikethrough(line.removed)
                        .foregroundStyle(line.removed ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
                    if !asWritten, let substitutions = line.settledSubstitutions?.localized {
                        Text(substitutions).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    Text(status)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(line.needsCheck ? OpenSimmerAmber.content : OpenSimmerColor.onSurfaceVariant)
                        .lineLimit(asWritten ? 2 : 1)
                }
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                if selected == nil { PickerChevron(opensBeside: false) }
            }
            .padding(.horizontal, 8)
            .padding(.vertical, 8)
            .frame(minHeight: 60)
            .background(background, in: RoundedRectangle(cornerRadius: 12))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(selected == true ? .isSelected : [])
    }

    private var settled: AttributedString {
        let text = line.settledText
        let amount = line.settledAmount
        guard !amount.isEmpty, text.hasPrefix(amount) else { return AttributedString(text) }
        var start = AttributedString(amount)
        start.foregroundColor = OpenSimmerColor.primary
        start.font = OpenSimmerFont.bodyMedium.weight(.semibold)
        return start + AttributedString(text.dropFirst(amount.count))
    }

    private var background: Color {
        if selected == true { return OpenSimmerColor.primaryContainer.opacity(0.6) }
        return line.needsCheck ? OpenSimmerAmber.container.opacity(0.5) : .clear
    }

    private var icon: String {
        if line.removed { return "trash" }
        if line.asText { return "textformat" }
        return line.needsCheck ? "exclamationmark.circle" : "checkmark.circle"
    }

    private var tint: Color {
        if line.removed || line.asText { return OpenSimmerColor.onSurfaceVariant }
        return line.needsCheck ? OpenSimmerAmber.content : OpenSimmerColor.tertiary
    }

    private var status: String {
        if line.removed { return String(localized: "Removed") }
        if line.asText { return String(localized: "Stays as plain text") }
        if !line.needsCheck { return line.input }
        if line.foodIsMissing { return String(localized: "New food: \(line.missingFood ?? "")") }
        if line.unitIsMissing { return String(localized: "New unit: \(line.missingUnit ?? "")") }
        if line.food == nil { return String(localized: "No food found") }
        return line.isUnsure ? String(localized: "Not sure about this one") : String(localized: "Ready for your OK")
    }
}

// MARK: - Shared pieces

/// Keeps drawing the last value while the screen that shows it slides away.
struct Lasting<Value, Content: View>: View {
    private final class Kept { var value: Value? }

    let value: Value?
    @ViewBuilder let content: (Value) -> Content
    @State private var kept = Kept()

    init(_ value: Value?, @ViewBuilder content: @escaping (Value) -> Content) {
        self.value = value
        self.content = content
    }

    var body: some View {
        let _ = { if let value { kept.value = value } }()
        if let shown = value ?? kept.value { content(shown) }
    }
}

/// The list and an ingredient side by side need more than a form's width on iPad.
struct CheckSizing: PresentationSizing {
    let isLarge: Bool

    func proposedSize(for root: PresentationSizingRoot, context: PresentationSizingContext) -> ProposedViewSize {
        isLarge
            ? ProposedViewSize(width: 1000, height: 820)
            : AutomaticPresentationSizing.automatic.proposedSize(for: root, context: context)
    }
}

/// The buttons along the bottom. They stay above the keyboard.
struct CheckFooter<Content: View>: View {
    static var height: CGFloat { 64 }
    @ViewBuilder let content: Content

    var body: some View {
        HStack(spacing: 16) { content }
            .font(OpenSimmerFont.labelLarge)
            .tint(OpenSimmerColor.primary)
            .padding(.horizontal, 20)
            .frame(maxWidth: .infinity, minHeight: Self.height)
            .background(OpenSimmerColor.background)
            .overlay(alignment: .top) { Divider().overlay(OpenSimmerColor.outlineVariant) }
    }
}

struct CheckMainButton: View {
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).foregroundStyle(OpenSimmerColor.onPrimary).padding(.horizontal, 8)
        }
        .filledButton()
        .controlSize(.large)
    }
}

/// Confirms the open line and goes to the next one that needs a look.
struct CheckNextButton: View {
    let check: CheckState
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        CheckMainButton(title: check.hasNext ? String(localized: "Next") : String(localized: "Done")) {
            onEvent(CheckIntent.Next.shared)
        }
        .keyboardShortcut(.return, modifiers: .command)
    }
}

/// The ways to read again. `all` starts over; otherwise only the current line is replaced.
struct ReadAgainMenu: View {
    let title: LocalizedStringKey
    var iconOnly = false
    let all: Bool
    let state: RecipeEditState
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        Menu {
            Section(all ? "Starts over, so changes you made here are replaced." : "Replaces what’s in the fields for this ingredient.") {
                // A toggle marks the one used last and, unlike a picker, can choose it again.
                ForEach(state.readerRows, id: \.id) { row in
                    Toggle(isOn: Binding(get: { row.isCurrent }, set: { _ in read(row.reader) })) {
                        Text(name(row.reader))
                        Text(detail(row.reader))
                    }
                }
            }
        } label: {
            if iconOnly {
                Image(systemName: "arrow.clockwise").accessibilityLabel(Text(title))
            } else {
                IconLabel(title, systemImage: "arrow.clockwise")
            }
        }
    }

    private func read(_ reader: IngredientReader) {
        onEvent(all ? CheckIntent.ReadAllAgain(reader: reader) : CheckIntent.ReadOneAgain(reader: reader))
    }

    private func name(_ reader: IngredientReader) -> LocalizedStringKey {
        switch reader {
        case .Standard: "Standard"
        case .Simple: "Simple"
        case .Ai: "AI"
        }
    }

    private func detail(_ reader: IngredientReader) -> LocalizedStringKey {
        switch reader {
        case .Standard: return "Built into your server. Best with recipes in English."
        case .Simple: return "Built into your server. Works in any language, but misses more."
        case .Ai:
            let provider = state.checkSetup.aiProvider ?? ""
            return provider.isEmpty
                ? "Sends the text to the AI provider your group set up."
                : "Sends the text to \(provider), the AI provider your group set up."
        }
    }
}
