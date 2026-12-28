import SwiftUI
import Shared

// MARK: - What each prompt is

/// The instructions added to every recipe prompt, which Mealie lists apart from the prompts.
let globalPrompt = ExportedKotlinPackages.dev.juanrincon.opensimmer.profile.domain.GLOBAL_PROMPT
/// The longest text Mealie takes for a prompt.
private let promptMaxLength = ExportedKotlinPackages.dev.juanrincon.opensimmer.profile.domain.PROMPT_MAX_LENGTH

/// How a prompt reads in the app; Mealie only gives its name. Mirrors `PromptInfo` in
/// AiPromptsScreen.kt.
struct PromptInfo {
    let icon: String
    let title: String?
    let sub: String?
    let desc: String?

    /// In the order the design lists them; prompts this app doesn't know yet follow.
    static let order = [
        "recipes.build-recipe",
        "recipes.enrich-instructions",
        "recipes.parse-recipe-ingredients",
        "recipes.parse-recipe-video",
        "recipes.resolve-organizers",
        "recipes.translate-recipe",
        "system.compile-source",
        "system.transcribe-audio",
        globalPrompt,
    ]

    static func of(_ name: String) -> PromptInfo {
        switch name {
        case "recipes.build-recipe":
            PromptInfo(
                icon: "doc.text",
                title: String(localized: "Build recipe"),
                sub: String(localized: "Turns a web page, photo or text into a recipe"),
                desc: String(localized: "Turns what was read from a web page, photo or text into a structured recipe.")
            )
        case "recipes.enrich-instructions":
            PromptInfo(
                icon: "list.number",
                title: String(localized: "Add step details"),
                sub: String(localized: "Links each step to its ingredients and timing"),
                desc: String(localized: "Links each step to the ingredients it uses and adds timing, on AI imports and when Tidy up other imports is on.")
            )
        case "recipes.parse-recipe-ingredients":
            PromptInfo(
                icon: "carrot",
                title: String(localized: "Parse ingredients"),
                sub: String(localized: "Splits each line into amount, unit, food and note"),
                desc: String(localized: "Used by the AI ingredient parser to split each ingredient into its amount, unit, food and note.")
            )
        case "recipes.parse-recipe-video":
            PromptInfo(
                icon: "video",
                title: String(localized: "Recipe from video"),
                sub: String(localized: "Turns a video’s transcript into a recipe"),
                desc: String(localized: "Turns the transcript and description of a recipe video into a recipe.")
            )
        case "recipes.resolve-organizers":
            PromptInfo(
                icon: "tag",
                title: String(localized: "Assign organizers"),
                sub: String(localized: "Picks tags, categories and tools on import"),
                desc: String(localized: "Picks tags, categories and tools from the ones you already have when a recipe is imported.")
            )
        case "recipes.translate-recipe":
            PromptInfo(
                icon: "translate",
                title: String(localized: "Translate recipe"),
                sub: String(localized: "Translates an import into the language you pick"),
                desc: String(localized: "Translates an imported recipe into the language you pick.")
            )
        case "system.compile-source":
            PromptInfo(
                icon: "doc.plaintext",
                title: String(localized: "Read source material"),
                sub: String(localized: "Reads pages, photos and text into plain text"),
                desc: String(localized: "Reads web pages, photos and text into a plain-text record of the recipe.")
            )
        case "system.transcribe-audio":
            PromptInfo(
                icon: "waveform",
                title: String(localized: "Transcribe audio"),
                sub: String(localized: "When your audio provider can’t transcribe directly"),
                desc: String(localized: "Writes out what’s said in a recipe video when your audio provider can’t transcribe it directly.")
            )
        case globalPrompt:
            PromptInfo(
                icon: "text.badge.plus",
                title: String(localized: "Instructions for all prompts"),
                sub: nil,
                desc: String(localized: "Added to every recipe prompt: building recipes, parsing ingredients, translating and more. System prompts aren’t affected.")
            )
        default:
            PromptInfo(icon: "sparkles", title: nil, sub: nil, desc: nil)
        }
    }

    /// "recipes.suggest-sides" → "Suggest sides", for prompts newer than this app.
    static func title(of name: String) -> String {
        if let title = of(name).title { return title }
        let words = (name.split(separator: ".").last.map(String.init) ?? name).replacingOccurrences(of: "-", with: " ")
        return words.prefix(1).uppercased() + words.dropFirst()
    }
}

private extension Array where Element == AiPrompt {
    func inDesignOrder() -> [AiPrompt] {
        let order = PromptInfo.order
        return enumerated()
            .sorted { lhs, rhs in
                let l = order.firstIndex(of: lhs.element.name) ?? Int.max
                let r = order.firstIndex(of: rhs.element.name) ?? Int.max
                return l == r ? lhs.offset < rhs.offset : l < r
            }
            .map(\.element)
    }
}

/// The design's amber, for "Mealie updated it": there's no warning colour in the theme.
private enum Amber {
    static let container = Color(light: Color(hex: 0xFFF3D6), dark: Color(hex: 0x4A3800))
    static let content = Color(light: Color(hex: 0x5C3D00), dark: Color(hex: 0xFFDEA6))
}

// MARK: - List

/// What Mealie tells the AI provider for each task, with how the group changed each one.
/// Mirrors `AiPromptsBody` in AiPromptsScreen.kt.
struct AiPromptsView: View {
    let state: AiPromptsState
    let onEvent: (AiPromptsIntent) -> Void
    let onOpenPrompt: (String) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                Text("What Mealie tells your AI provider for each task. Prompts are in English, but recipes keep their own language. Write yours in any language.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
                if let prompts = state.prompts {
                    content(prompts)
                } else if state.failed {
                    SettingsNotice(
                        icon: "icloud.slash",
                        title: String(localized: "Couldn’t load prompts"),
                        body: String(localized: "Check your connection and try again."),
                        action: (String(localized: "Retry"), { onEvent(AiPromptsIntent.RetryClicked.shared) })
                    )
                } else {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(32)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("AI prompts")
        .navigationBarTitleDisplayMode(.large)
    }

    @ViewBuilder
    private func content(_ prompts: AiPrompts) -> some View {
        SettingsSection(heading: String(localized: "For every recipe prompt")) {
            SettingsCard {
                PromptRow(
                    icon: PromptInfo.of(globalPrompt).icon,
                    title: String(localized: "Instructions for all prompts"),
                    sub: prompts.globalInstructions.map { instructions in
                        let firstLine = instructions.split(separator: "\n", omittingEmptySubsequences: false).first ?? ""
                        return "“\(firstLine.trimmingCharacters(in: .whitespaces))”"
                    } ?? String(localized: "None yet"),
                    singleLineSub: true,
                    action: { onOpenPrompt(globalPrompt) }
                )
            }
        }

        let recipe = state.recipePrompts.inDesignOrder()
        if !recipe.isEmpty {
            SettingsSection(heading: String(localized: "Recipe prompts")) {
                PromptCard(prompts: recipe, onOpenPrompt: onOpenPrompt)
            }
        }

        let system = state.systemPrompts.inDesignOrder()
        if !system.isEmpty {
            SettingsSection(heading: String(localized: "System prompts")) {
                VStack(alignment: .leading, spacing: 8) {
                    Text("These copy your source as faithfully as possible before it becomes a recipe. Instructions for all prompts don’t apply, and changing them can make imports less reliable.")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                    PromptCard(prompts: system, onOpenPrompt: onOpenPrompt)
                }
            }
        }

        if !state.groupName.trimmingCharacters(in: .whitespaces).isEmpty {
            Text("Applies to everyone in \(state.groupName). Imports already done aren’t changed.")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 4)
        }
    }
}

private struct PromptCard: View {
    let prompts: [AiPrompt]
    let onOpenPrompt: (String) -> Void

    var body: some View {
        SettingsCard {
            ForEach(Array(prompts.enumerated()), id: \.element.name) { index, prompt in
                if index > 0 { RowDivider() }
                let info = PromptInfo.of(prompt.name)
                PromptRow(
                    icon: info.icon,
                    title: PromptInfo.title(of: prompt.name),
                    sub: info.sub ?? prompt.name,
                    chip: PromptChip(prompt: prompt),
                    action: { onOpenPrompt(prompt.name) }
                )
            }
        }
    }
}

private struct PromptRow: View {
    let icon: String
    let title: String
    let sub: String
    var chip: PromptChip? = nil
    /// The quoted instructions stay on one line; descriptions wrap.
    var singleLineSub = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.system(size: 20))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 8) {
                        Text(title)
                            .font(OpenSimmerFont.bodyLarge.weight(.medium))
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .lineLimit(1)
                        chip
                    }
                    Text(sub)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .lineLimit(singleLineSub ? 1 : nil)
                        .multilineTextAlignment(.leading)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.outline)
            }
            .padding(.leading, 16)
            .padding(.trailing, 12)
            .padding(.vertical, 8)
            .frame(minHeight: 72)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// Added to (green), Replaced (accent), or amber once Mealie's own prompt moved on under a replacement.
private struct PromptChip: View {
    let prompt: AiPrompt

    var body: some View {
        switch prompt.mode {
        case .Override where prompt.defaultChanged:
            Chip(label: String(localized: "Mealie updated it"), icon: "exclamationmark.triangle.fill", container: Amber.container, content: Amber.content)
        case .Override:
            Chip(label: String(localized: "Replaced"), icon: "arrow.left.arrow.right", container: OpenSimmerColor.primaryContainer, content: OpenSimmerColor.onPrimaryContainer)
        case .Append:
            Chip(label: String(localized: "Added to"), icon: "plus", container: OpenSimmerColor.tertiaryContainer, content: OpenSimmerColor.onTertiaryContainer)
        case nil:
            EmptyView()
        }
    }
}

private struct Chip: View {
    let label: String
    var icon: String? = nil
    let container: Color
    let content: Color

    var body: some View {
        HStack(spacing: 4) {
            if let icon {
                Image(systemName: icon).font(.system(size: 10, weight: .semibold))
            }
            Text(label).font(OpenSimmerFont.labelMedium).lineLimit(1)
        }
        .foregroundStyle(content)
        .padding(.horizontal, 8)
        .padding(.vertical, 2)
        .background(container, in: RoundedRectangle(cornerRadius: 6))
        .fixedSize()
    }
}

// MARK: - Editor

/// One prompt: Default, Add to it or Replace, the text, and Mealie's own prompt to compare with.
/// Mirrors `AiPromptEditBody` in AiPromptsScreen.kt.
struct AiPromptEditView: View {
    let state: AiPromptEditState
    let onEvent: (AiPromptEditIntent) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if state.loading {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(32)
                } else if state.loadFailed {
                    SettingsNotice(
                        icon: "icloud.slash",
                        title: String(localized: "Couldn’t load this prompt"),
                        body: String(localized: "Check your connection and try again."),
                        action: (String(localized: "Retry"), { onEvent(AiPromptEditIntent.RetryClicked.shared) })
                    )
                } else {
                    content
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(OpenSimmerColor.background)
    }

    @ViewBuilder
    private var content: some View {
        if state.showChangedBanner { ChangedBanner() }
        if state.isSystem {
            SettingsNotice(
                icon: "shield",
                title: String(localized: "System prompt"),
                body: String(localized: "It copies your source as faithfully as it can, so instructions for all prompts aren’t added. You rarely need to change it, and changes can make imports less reliable.")
            )
        }
        if let desc = PromptInfo.of(state.name).desc {
            Text(desc)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 4)
        }
        if !state.isGlobal { ModePicker(state: state, onEvent: onEvent) }
        if state.showText { PromptText(state: state, onEvent: onEvent) }
        if !state.isGlobal { DefaultPrompt(state: state, onEvent: onEvent) }
        if state.isGlobal {
            Button(role: .destructive) {
                onEvent(AiPromptEditIntent.ClearClicked.shared)
            } label: {
                Label("Clear instructions", systemImage: "delete.left")
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.error)
                    .padding(.horizontal, 12)
                    .frame(minHeight: 44)
            }
            .buttonStyle(.plain)
            .disabled(state.saving || state.savedText.isEmpty)
            .opacity(state.saving || state.savedText.isEmpty ? 0.45 : 1)
        }
    }
}

private struct ChangedBanner: View {
    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "exclamationmark.triangle.fill")
                .font(.system(size: 18))
                .padding(.top, 2)
            VStack(alignment: .leading, spacing: 2) {
                Text("Mealie updated this prompt").font(OpenSimmerFont.bodyMedium.weight(.semibold))
                Text("It changed after you replaced it, so you aren’t getting the update. Compare it with yours below, or switch to Default.")
                    .font(OpenSimmerFont.bodySmall)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(Amber.content)
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(Amber.container, in: RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .combine)
    }
}

private struct ModePicker: View {
    let state: AiPromptEditState
    let onEvent: (AiPromptEditIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Picker(
                "How to use your text",
                selection: Binding<PromptMode?>(
                    get: { state.mode },
                    set: { onEvent(AiPromptEditIntent.ModePicked(mode: $0)) }
                )
            ) {
                Text("Default").tag(PromptMode?.none)
                Text("Add to it").tag(PromptMode?.some(.Append))
                Text("Replace").tag(PromptMode?.some(.Override))
            }
            .pickerStyle(.segmented)
            .disabled(state.saving)
            Text(help)
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 4)
        }
    }

    private var help: String {
        switch state.mode {
        case nil: String(localized: "Mealie’s prompt is used as is, and you get its updates.")
        case .Append: String(localized: "Your text is added after Mealie’s prompt and wins where they disagree. You still get Mealie’s updates.")
        case .Override: String(localized: "Your prompt replaces Mealie’s, so Mealie’s updates no longer apply. Data the task needs, like your units, is still added.")
        }
    }
}

private struct PromptText: View {
    let state: AiPromptEditState
    let onEvent: (AiPromptEditIntent) -> Void
    @FocusState private var focused: Bool

    var body: some View {
        let override = !state.isGlobal && state.mode == .Override
        VStack(alignment: .leading, spacing: 4) {
            ZStack(alignment: .topLeading) {
                if state.text.isEmpty {
                    Text("e.g. Always use metric units.")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant.opacity(0.7))
                        .padding(.horizontal, 5)
                        .padding(.vertical, 8)
                        .allowsHitTesting(false)
                }
                TextEditor(text: Binding(
                    get: { state.text },
                    set: { onEvent(AiPromptEditIntent.TextChanged(text: $0)) }
                ))
                .focused($focused)
                .scrollContentBackground(.hidden)
            }
            .font(OpenSimmerFont.bodyLarge)
            .foregroundStyle(OpenSimmerColor.onSurface)
            .padding(.horizontal, 11)
            .padding(.vertical, 8)
            .frame(minHeight: override ? 240 : 168, alignment: .topLeading)
            .overlay(
                RoundedRectangle(cornerRadius: 4)
                    .strokeBorder(focused ? OpenSimmerColor.primary : OpenSimmerColor.outline, lineWidth: focused ? 2 : 1)
            )
            .overlay(alignment: .topLeading) {
                Text(label)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(focused ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
                    .background(OpenSimmerColor.background)
                    .padding(.leading, 12)
                    .offset(y: -8)
            }
            .disabled(state.saving)
            HStack(spacing: 8) {
                Text(help).frame(maxWidth: .infinity, alignment: .leading)
                Text("\(state.text.count.formatted()) / \(Int(promptMaxLength).formatted())")
                    .monospacedDigit()
            }
            .font(OpenSimmerFont.bodySmall)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .padding(.horizontal, 16)
        }
        .padding(.top, 8)
    }

    private var label: String {
        if state.isGlobal { return String(localized: "Instructions") }
        return state.mode == .Override ? String(localized: "Your prompt") : String(localized: "Your instructions")
    }

    private var help: String {
        if state.isGlobal { return String(localized: "Any language works.") }
        return state.mode == .Override
            ? String(localized: "Replaces Mealie’s prompt")
            : String(localized: "Added after Mealie’s prompt")
    }
}

private struct DefaultPrompt: View {
    let state: AiPromptEditState
    let onEvent: (AiPromptEditIntent) -> Void

    var body: some View {
        SettingsCard {
            Button { onEvent(AiPromptEditIntent.DefaultToggled.shared) } label: {
                HStack(spacing: 12) {
                    Image(systemName: "doc.text")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 24)
                    Text("Mealie’s prompt")
                        .font(OpenSimmerFont.bodyLarge.weight(.medium))
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if state.showChangedBanner {
                        Chip(label: String(localized: "Updated"), container: Amber.container, content: Amber.content)
                    }
                    Image(systemName: state.defaultOpen ? "chevron.up" : "chevron.down")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .frame(minHeight: 56)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(state.defaultOpen ? [.isSelected] : [])

            if state.defaultOpen {
                VStack(alignment: .leading, spacing: 8) {
                    Text(state.defaultContent)
                        .font(.system(.caption, design: .monospaced))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .textSelection(.enabled)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                        .background(OpenSimmerColor.surface, in: RoundedRectangle(cornerRadius: 8))
                        .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
                    Text(state.showChangedBanner
                         ? String(localized: "This is Mealie’s current version. Switch to Default to use it.")
                         : String(localized: "Read only."))
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 16)
            }
        }
    }
}
