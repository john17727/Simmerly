import SwiftUI
import Shared

/// The group's privacy and AI providers, shared by every household in it. Mirrors
/// `GroupSettingsBody` in profile/presentation/GroupSettingsScreen.kt. The role picker and the
/// provider editor are sheets on iPhone and form-sized sheets on iPad, like the phone sheets and
/// pane dialogs on Android.
struct GroupSettingsView: View {
    let state: GroupSettingsState
    let onEvent: (GroupSettingsIntent) -> Void
    let onOpenPrompts: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                if state.isOffline {
                    SettingsNotice(
                        icon: "icloud.slash",
                        title: String(localized: "You’re offline"),
                        body: state.syncedAt.map {
                            String(localized: "Showing settings from \(ProfileTime.moment($0.date)). Changes can’t be saved until you reconnect.")
                        } ?? String(localized: "Showing your saved settings. Changes can’t be saved until you reconnect.")
                    )
                }
                if !state.canManage && state.loaded {
                    SettingsNotice(
                        icon: "lock",
                        title: String(localized: "View only"),
                        body: String(localized: "Only people with the Manage group permission can change these. Ask your Mealie admin.")
                    )
                }

                GroupHero(state: state, onRename: { onEvent(GroupSettingsIntent.RenameClicked.shared) })

                SettingsSection(heading: String(localized: "Privacy")) {
                    SettingsCard {
                        SwitchRow(
                            icon: "eye.slash",
                            title: String(localized: "Private group"),
                            subtitle: state.preferences.privateGroup
                                ? String(localized: "No public links. Overrides every household and recipe set to public.")
                                : String(localized: "Off: households and recipes set to public can be viewed with a link"),
                            isOn: Binding(
                                get: { state.preferences.privateGroup },
                                set: { onEvent(GroupSettingsIntent.PrivateToggled(on: $0)) }
                            ),
                            enabled: state.canEdit
                        )
                        .frame(minHeight: 72)
                    }
                }

                if let ai = state.ai { AiSection(state: state, ai: ai, onEvent: onEvent) }
                if state.showProviders, let ai = state.ai { ProvidersSection(state: state, ai: ai, onEvent: onEvent) }
                // Hidden on servers without prompts (before Mealie 3.30): fetching them fails there.
                if state.showProviders, let prompts = state.prompts {
                    SettingsCard {
                        LinkRow(
                            icon: "pencil.and.list.clipboard",
                            title: String(localized: "AI prompts"),
                            subtitle: prompts.summary,
                            action: onOpenPrompts
                        )
                    }
                }

                Text("Changes save right away and apply to every household in \(state.displayName), on every device and on the web.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Group settings")
        .navigationBarTitleDisplayMode(.large)
        .sheet(isPresented: Binding(
            get: { state.pickerRole != nil },
            set: { if !$0 { onEvent(GroupSettingsIntent.PickerDismissed.shared) } }
        )) {
            if let role = state.pickerRole {
                RolePickerSheet(role: role, state: state, onEvent: onEvent)
            }
        }
        .sheet(isPresented: Binding(
            get: { state.editor != nil },
            set: { if !$0 { onEvent(GroupSettingsIntent.EditorDismissed.shared) } }
        )) {
            if let editor = state.editor {
                ProviderEditorSheet(editor: editor, state: state, onEvent: onEvent)
            }
        }
        .alert(
            "Rename group",
            isPresented: Binding(
                // Hidden while saving; a refusal brings it back with the name still typed.
                get: { state.renameDialog.map { !$0.saving } ?? false },
                set: { _ in }
            )
        ) {
            TextField(
                "Group name",
                text: Binding(
                    get: { state.renameDialog?.name ?? "" },
                    set: { onEvent(GroupSettingsIntent.RenameChanged(name: $0)) }
                )
            )
            .textInputAutocapitalization(.words)
            Button("Cancel", role: .cancel) { onEvent(GroupSettingsIntent.RenameDismissed.shared) }
            Button("Rename") { onEvent(GroupSettingsIntent.RenameConfirmed.shared) }
                .disabled(state.renameDialog?.name.trimmingCharacters(in: .whitespaces).isEmpty ?? true)
        } message: {
            if state.renameDialog?.failed == true {
                Text("Couldn’t rename the group. Try again.")
            } else {
                Text("Public recipe links include the group name, so links already shared will stop working. Admins only. Everyone in the group sees the new name.")
            }
        }
    }
}

extension GroupSettingsState {
    /// The group's name, or "your group" before it's known.
    var displayName: String {
        name.isEmpty ? String(localized: "your group") : name
    }
}

extension AiPrompts {
    /// "Instructions for all prompts · 2 changed", for the AI prompts row.
    var summary: String {
        var parts: [String] = []
        if globalInstructions != nil { parts.append(String(localized: "Instructions for all prompts")) }
        if changedCount > 0 { parts.append(String(localized: "\(Int(changedCount)) changed")) }
        return parts.isEmpty ? String(localized: "Using Mealie’s prompts") : parts.joined(separator: " · ")
    }
}

// MARK: - Hero

/// The group's name on a soft accent gradient, with how many households and people are in it.
private struct GroupHero: View {
    let state: GroupSettingsState
    let onRename: () -> Void

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: "person.3.fill")
                .font(.system(size: 22))
                .foregroundStyle(OpenSimmerColor.primary)
                .frame(width: 56, height: 56)
                .background(OpenSimmerColor.surface, in: RoundedRectangle(cornerRadius: 16))
                .shadow(color: .black.opacity(0.12), radius: 2, y: 1)
            VStack(alignment: .leading, spacing: 2) {
                Text(state.name)
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                if let counts {
                    Text(counts)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if state.isAdmin {
                Button(action: onRename) {
                    Image(systemName: "pencil")
                        .font(.system(size: 18, weight: .medium))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 40, height: 40)
                        .background(OpenSimmerColor.surface.opacity(0.7), in: Circle())
                }
                .buttonStyle(.plain)
                .disabled(!state.canRename)
                .opacity(state.canRename ? 1 : 0.45)
                .accessibilityLabel("Rename group")
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 20)
        .background {
            CSSLinearGradient(angle: 160, from: OpenSimmerColor.primaryContainer, to: OpenSimmerColor.surface, endStop: 1)
        }
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    /// "2 households · 5 people", or whichever half the server gave.
    private var counts: String? {
        let households = state.householdCount.map {
            $0 == 1 ? String(localized: "1 household") : String(localized: "\(Int($0)) households")
        }
        let people = state.memberCount.map {
            $0 == 1 ? String(localized: "1 person") : String(localized: "\(Int($0)) people")
        }
        switch (households, people) {
        case let (h?, p?): return "\(h) · \(p)"
        default: return households ?? people
        }
    }
}

// MARK: - AI features

extension AiRole {
    var icon: String {
        switch self {
        case .Main: return "sparkles"
        case .Photos: return "camera"
        case .Videos: return "video"
        }
    }

    var title: String {
        switch self {
        case .Main: return String(localized: "Main provider")
        case .Photos: return String(localized: "Photos")
        case .Videos: return String(localized: "Videos")
        }
    }

    /// How the role reads in a provider's "Main, Photos" line.
    var shortTitle: String {
        self == .Main ? String(localized: "Main") : title
    }

    var subtitle: String {
        switch self {
        case .Main: return String(localized: "Needed for all AI features")
        case .Photos: return String(localized: "Create recipes from photos")
        case .Videos: return String(localized: "Recipes from video links")
        }
    }

    var pickBody: String {
        switch self {
        case .Main: return String(localized: "Used to parse ingredients, build recipes from text and web pages, and translate. Without one, AI features are off.")
        case .Photos: return String(localized: "Reads recipe photos. Pick a provider that can see images; Test shows whether it can.")
        case .Videos: return String(localized: "Transcribes the audio of recipe videos.")
        }
    }

    /// What the role's row reads with nothing picked.
    var noneValue: String {
        self == .Main ? String(localized: "None") : String(localized: "Off")
    }

    /// The same, as the picker's first option.
    var noneOption: String {
        self == .Main ? String(localized: "None (AI off)") : String(localized: "Off")
    }
}

private struct AiSection: View {
    let state: GroupSettingsState
    let ai: AiSettings
    let onEvent: (GroupSettingsIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                Text("AI features")
                    .font(OpenSimmerFont.titleSmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                StatusChip(on: state.aiEnabled)
            }
            .padding(.horizontal, 4)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)

            if !ai.providers.isEmpty {
                SettingsCard {
                    ForEach(Array(AiRole.allCases.enumerated()), id: \.offset) { index, role in
                        if index > 0 { RowDivider() }
                        RoleRow(role: role, state: state, onTap: { onEvent(GroupSettingsIntent.RoleClicked(role: role)) })
                    }
                    RowDivider()
                    SwitchRow(
                        icon: "wand.and.stars",
                        title: String(localized: "Tidy up other imports"),
                        subtitle: state.aiEnabled
                            ? String(localized: "Link ingredients to steps and suggest tags on imports that don’t use AI")
                            : String(localized: "Needs a main provider"),
                        isOn: Binding(
                            get: { ai.enrichNonAiImports && state.aiEnabled },
                            set: { onEvent(GroupSettingsIntent.EnrichToggled(on: $0)) }
                        ),
                        enabled: state.canEdit && state.aiEnabled
                    )
                    .frame(minHeight: 72)
                }
            } else if state.canEdit {
                AiEmptyState(onAdd: { onEvent(GroupSettingsIntent.AddProviderClicked.shared) })
            } else {
                Text("AI features are off. Someone who can manage the group can turn them on.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
            }
        }
    }
}

private struct StatusChip: View {
    let on: Bool

    var body: some View {
        Text(on ? "On" : "Off")
            .font(OpenSimmerFont.labelMedium)
            .foregroundStyle(on ? OpenSimmerColor.onTertiaryContainer : OpenSimmerColor.onSurfaceVariant)
            .padding(.horizontal, 8)
            .padding(.vertical, 2)
            .background(on ? OpenSimmerColor.tertiaryContainer : OpenSimmerColor.surfaceContainerHigh, in: RoundedRectangle(cornerRadius: 6))
    }
}

private struct RoleRow: View {
    let role: AiRole
    let state: GroupSettingsState
    let onTap: () -> Void

    var body: some View {
        let enabled = state.canPick(role: role)
        let picked = state.providerName(id: state.ai?.providerFor(role: role))
        Button(action: onTap) {
            HStack(spacing: 16) {
                Image(systemName: role.icon)
                    .font(.system(size: 20))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 0) {
                    Text(role.title)
                        .font(OpenSimmerFont.bodyLarge.weight(.medium))
                        .foregroundStyle(OpenSimmerColor.onSurface)
                    Text(role.subtitle)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Text(picked ?? role.noneValue)
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .lineLimit(1)
                    .frame(maxWidth: 112, alignment: .trailing)
                if state.canEdit {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(OpenSimmerColor.outline)
                }
            }
            .padding(.leading, 16)
            .padding(.trailing, state.canEdit ? 12 : 16)
            .padding(.vertical, 8)
            .frame(minHeight: 64)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        // Locked rows dim, as the switches do; view-only and offline rows also lose the chevron.
        .opacity(enabled ? 1 : 0.45)
    }
}

private struct AiEmptyState: View {
    let onAdd: () -> Void

    var body: some View {
        SettingsCard {
            VStack(spacing: 8) {
                Image(systemName: "sparkles")
                    .font(.system(size: 20))
                    .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
                    .frame(width: 48, height: 48)
                    .background(OpenSimmerColor.primaryContainer, in: Circle())
                Text("AI features are off")
                    .font(OpenSimmerFont.bodyLarge.weight(.semibold))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                Text("Connect OpenAI, or a self-hosted service like Ollama, to parse ingredients and create recipes from photos and videos.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .multilineTextAlignment(.center)
                Button(action: onAdd) {
                    Label("Add a provider", systemImage: "plus")
                        .font(OpenSimmerFont.labelLarge)
                        .padding(.horizontal, 8)
                        .frame(minHeight: 32)
                }
                .buttonStyle(.borderedProminent)
                .buttonBorderShape(.capsule)
                .tint(OpenSimmerColor.primary)
                .padding(.top, 8)
            }
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 20)
            .padding(.vertical, 24)
        }
    }
}

// MARK: - Providers

private struct ProvidersSection: View {
    let state: GroupSettingsState
    let ai: AiSettings
    let onEvent: (GroupSettingsIntent) -> Void

    var body: some View {
        SettingsSection(heading: String(localized: "Providers")) {
            SettingsCard {
                ForEach(ai.providers, id: \.id) { provider in
                    let details = state.providerDetails[provider.id]
                    let roles = ai.roles(of: provider.id).map(\.shortTitle)
                    let uses = roles.isEmpty ? String(localized: "Not in use") : roles.joined(separator: ", ")
                    LinkRow(
                        icon: (details?.baseUrl ?? "").isEmpty ? "sparkles" : "server.rack",
                        title: provider.name,
                        subtitle: details.map { "\($0.model) · \(uses)" } ?? uses,
                        action: { onEvent(GroupSettingsIntent.ProviderClicked(id: provider.id)) }
                    )
                    RowDivider()
                }
                Button { onEvent(GroupSettingsIntent.AddProviderClicked.shared) } label: {
                    HStack(spacing: 16) {
                        Image(systemName: "plus")
                            .font(.system(size: 18, weight: .medium))
                            .frame(width: 24)
                        Text("Add a provider")
                            .font(OpenSimmerFont.bodyLarge.weight(.medium))
                        Spacer()
                    }
                    .foregroundStyle(OpenSimmerColor.primary)
                    .padding(.horizontal, 16)
                    .frame(minHeight: 56)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
    }
}

// MARK: - Role picker

private struct RolePickerSheet: View {
    let role: AiRole
    let state: GroupSettingsState
    let onEvent: (GroupSettingsIntent) -> Void
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    var body: some View {
        let current = state.ai?.providerFor(role: role)
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text(role.title)
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 4)
                Text(role.pickBody)
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 12)
                option(id: nil, label: role.noneOption, sub: nil, current: current)
                ForEach(state.ai?.providers ?? [], id: \.id) { provider in
                    let details = state.providerDetails[provider.id]
                    let sub = details.map { d in
                        [d.model, d.baseUrl.map(Self.host) ?? "api.openai.com"].joined(separator: " · ")
                    }
                    option(id: provider.id, label: provider.name, sub: sub, current: current)
                }
                Text("Add or change providers under Providers.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 24)
                    .padding(.top, 12)
                if horizontalSizeClass == .regular {
                    HStack {
                        Spacer()
                        Button("Cancel") { onEvent(GroupSettingsIntent.PickerDismissed.shared) }
                            .font(OpenSimmerFont.labelLarge)
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 8)
                }
            }
            .padding(.vertical, 24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationSizing(.form)
    }

    private func option(id: String?, label: String, sub: String?, current: String?) -> some View {
        let isSelected = id == current
        return Button {
            if !isSelected { AppHaptics.tick() }
            onEvent(GroupSettingsIntent.RolePicked(providerId: id))
        } label: {
            HStack(spacing: 16) {
                RadioIndicator(selected: isSelected)
                VStack(alignment: .leading, spacing: 0) {
                    Text(label)
                        .font(OpenSimmerFont.bodyLarge)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                    if let sub {
                        Text(sub)
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
                Spacer()
            }
            .padding(.horizontal, 24)
            .frame(minHeight: horizontalSizeClass == .regular ? 56 : 64)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? [.isSelected] : [])
    }

    /// "http://ollama.home.lan:11434/v1" → "ollama.home.lan:11434".
    private static func host(_ url: String) -> String {
        let afterScheme = url.components(separatedBy: "://").last ?? url
        let host = afterScheme.split(separator: "/").first.map(String.init) ?? ""
        return host.isEmpty ? url : host
    }
}
