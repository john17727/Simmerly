import SwiftUI
import Shared

/// Adds or edits an AI provider: name, base URL, API key and model, with timeout, headers and
/// parameters under Advanced. Mirrors the editor sheet and dialog in GroupSettingsScreen.kt: on
/// iPad the form sheet lays the four fields out in two columns, as the 600dp pane dialog does.
struct ProviderEditorSheet: View {
    let editor: ProviderEditor
    let state: GroupSettingsState
    let onEvent: (GroupSettingsIntent) -> Void
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    heading
                    if editor.loading {
                        ProgressView()
                            .frame(maxWidth: .infinity)
                            .padding(32)
                    } else {
                        EditorFields(editor: editor, twoColumns: horizontalSizeClass == .regular, onEvent: onEvent)
                        EditorAdvanced(editor: editor, onEvent: onEvent)
                        EditorStatus(editor: editor)
                    }
                }
                .padding(.top, 24)
                .padding(.bottom, 8)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
            Divider().overlay(OpenSimmerColor.outlineVariant)
            EditorActions(editor: editor, onEvent: onEvent)
                .padding(.horizontal, 24)
                .padding(.vertical, 12)
        }
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .presentationSizing(.form)
        // Swiping away while saving would leave the save running with nothing to show it.
        .interactiveDismissDisabled(editor.saving || editor.deleting)
        .alert(
            "Delete \(editor.savedName)?",
            isPresented: Binding(
                get: { editor.confirmDelete },
                set: { if !$0 { onEvent(GroupSettingsIntent.DeleteDismissed.shared) } }
            )
        ) {
            Button("Delete", role: .destructive) { onEvent(GroupSettingsIntent.DeleteConfirmed.shared) }
                .disabled(editor.deleting)
            Button("Cancel", role: .cancel) { onEvent(GroupSettingsIntent.DeleteDismissed.shared) }
        } message: {
            Text(deleteMessage)
        }
    }

    private var heading: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(editor.isAdd ? String(localized: "Add a provider") : String(localized: "Edit \(editor.savedName)"))
                .font(OpenSimmerFont.headlineSmall)
                .foregroundStyle(OpenSimmerColor.onSurface)
            Text("Any OpenAI-compatible service works, including Ollama on your own server.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 16)
    }

    /// Which roles go with the provider, and what that means for the group.
    private var deleteMessage: String {
        let roles = editor.id.map { state.ai?.roles(of: $0) ?? [] } ?? []
        let names = roles.map { $0 == .Main ? String(localized: "main") : $0.title }
        let joined: String
        switch names.count {
        case 0: joined = ""
        case 1: joined = names[0]
        default: joined = String(localized: "\(names.dropLast().joined(separator: ", ")) and \(names.last!)")
        }
        let body: String
        if roles.contains(.Main) {
            body = String(localized: "It’s your \(joined) provider. AI features turn off for everyone in \(state.displayName) until you pick another main provider. Its API key is deleted from Mealie.")
        } else if !roles.isEmpty {
            body = String(localized: "It’s your \(joined) provider, which turns off until you pick another. Its API key is deleted from Mealie.")
        } else {
            body = String(localized: "It isn’t used for anything. Its API key is deleted from Mealie.")
        }
        return editor.deleteFailed
            ? body + "\n\n" + String(localized: "Couldn’t delete the provider. Try again.")
            : body
    }
}

// MARK: - Fields

private struct EditorFields: View {
    let editor: ProviderEditor
    let twoColumns: Bool
    let onEvent: (GroupSettingsIntent) -> Void

    var body: some View {
        let errors = editor.showErrors ? editor.errorSet : []
        VStack(spacing: 16) {
            if twoColumns {
                HStack(alignment: .top, spacing: 16) { name(errors); url }
                HStack(alignment: .top, spacing: 16) { key(errors); model(errors) }
            } else {
                name(errors)
                url
                key(errors)
                model(errors)
            }
        }
        .padding(.horizontal, 24)
        .disabled(editor.saving)
    }

    private func binding(_ field: ProviderField, _ value: String) -> Binding<String> {
        Binding(get: { value }, set: { onEvent(GroupSettingsIntent.FieldChanged(field: field, value: $0)) })
    }

    private func name(_ errors: Set<ProviderField>) -> some View {
        OutlinedInput(
            label: String(localized: "Name"),
            text: binding(.Name, editor.name),
            error: errors.contains(.Name) ? String(localized: "Required") : nil,
            help: String(localized: "Shown in Mealie and in this app"),
            autocapitalize: true,
            fill: OpenSimmerColor.surfaceContainerLow
        )
    }

    private var url: some View {
        OutlinedInput(
            label: String(localized: "Base URL"),
            text: binding(.BaseUrl, editor.baseUrl),
            placeholder: String(localized: "Blank for OpenAI"),
            help: editor.isAdd
                ? String(localized: "Leave blank for OpenAI. Must be OpenAI-compatible.")
                : String(localized: "Leave blank for OpenAI. Changing it means entering the key again."),
            contentType: .URL,
            keyboard: .URL,
            autocapitalize: false,
            fill: OpenSimmerColor.surfaceContainerLow
        )
    }

    private func key(_ errors: Set<ProviderField>) -> some View {
        OutlinedInput(
            label: String(localized: "API key"),
            text: binding(.ApiKey, editor.apiKey),
            placeholder: editor.isAdd ? nil : String(localized: "Saved, hidden"),
            secure: true,
            error: errors.contains(.ApiKey) ? String(localized: "Required") : nil,
            help: editor.isAdd
                ? String(localized: "Required. If your service has no key, type anything.")
                : editor.baseUrlChanged
                    ? String(localized: "Required, since the base URL changed.")
                    : String(localized: "Leave blank to keep the saved key."),
            autocapitalize: false,
            fill: OpenSimmerColor.surfaceContainerLow
        )
    }

    private func model(_ errors: Set<ProviderField>) -> some View {
        OutlinedInput(
            label: String(localized: "Model"),
            text: binding(.Model, editor.model),
            placeholder: String(localized: "e.g. gpt-5"),
            error: errors.contains(.Model) ? String(localized: "Required") : nil,
            help: String(localized: "The model name your provider uses"),
            autocapitalize: false,
            fill: OpenSimmerColor.surfaceContainerLow
        )
    }
}

// MARK: - Advanced

private struct EditorAdvanced: View {
    let editor: ProviderEditor
    let onEvent: (GroupSettingsIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button { onEvent(GroupSettingsIntent.AdvancedToggled.shared) } label: {
                HStack(spacing: 16) {
                    Image(systemName: "slider.horizontal.3")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 24)
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Advanced")
                            .font(OpenSimmerFont.bodyLarge.weight(.medium))
                            .foregroundStyle(OpenSimmerColor.onSurface)
                        Text("Timeout \(editor.timeout.isEmpty ? "–" : editor.timeout) s · \(extras)")
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    Image(systemName: editor.advancedOpen ? "chevron.up" : "chevron.down")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.leading, 24)
                .padding(.trailing, 20)
                .padding(.vertical, 8)
                .frame(minHeight: 56)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .padding(.top, 8)
            .accessibilityAddTraits(editor.advancedOpen ? [.isSelected] : [])

            if editor.advancedOpen {
                let errors = editor.showErrors ? editor.errorSet : []
                VStack(alignment: .leading, spacing: 16) {
                    OutlinedInput(
                        label: String(localized: "Timeout (seconds)"),
                        text: Binding(
                            get: { editor.timeout },
                            set: { onEvent(GroupSettingsIntent.FieldChanged(field: .Timeout, value: $0)) }
                        ),
                        error: errors.contains(.Timeout) ? String(localized: "Required") : nil,
                        help: String(localized: "How long Mealie waits for an answer. Slow local models may need more."),
                        keyboard: .numberPad,
                        autocapitalize: false,
                        fill: OpenSimmerColor.surfaceContainerLow
                    )
                    .frame(maxWidth: 276)
                    .disabled(editor.saving)
                    KeyValueGroup(editor: editor, kind: .Header, onEvent: onEvent)
                    KeyValueGroup(editor: editor, kind: .Param, onEvent: onEvent)
                    Text("Values stay hidden once saved, since they often hold keys. If you change the base URL, enter each one again.")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.horizontal, 24)
                .padding(.top, 4)
                .padding(.bottom, 8)
            }
        }
    }

    /// "1 header, 2 parameters", counting rows that will be sent.
    private var extras: String {
        let headers = editor.headers.filter { $0.saved || !$0.key.trimmingCharacters(in: .whitespaces).isEmpty }.count
        let params = editor.params.filter { $0.saved || !$0.key.trimmingCharacters(in: .whitespaces).isEmpty }.count
        var parts: [String] = []
        if headers > 0 { parts.append(headers == 1 ? String(localized: "1 header") : String(localized: "\(headers) headers")) }
        if params > 0 { parts.append(params == 1 ? String(localized: "1 parameter") : String(localized: "\(params) parameters")) }
        return parts.isEmpty ? String(localized: "no headers or parameters") : parts.joined(separator: ", ")
    }
}

private struct KeyValueGroup: View {
    let editor: ProviderEditor
    let kind: KeyValueKind
    let onEvent: (GroupSettingsIntent) -> Void

    var body: some View {
        let rows = editor.rows(kind: kind)
        VStack(alignment: .leading, spacing: 8) {
            Text(kind == .Header ? "Request headers" : "Request parameters")
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .accessibilityAddTraits(.isHeader)
            ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
                let at = Int32(index)
                let needsValue = editor.needsValue(field: row)
                if row.saved && row.value.isEmpty && !needsValue {
                    SavedValueRow(
                        row: row,
                        onChange: { onEvent(GroupSettingsIntent.RowReplaced(kind: kind, index: at)) },
                        onRemove: { onEvent(GroupSettingsIntent.RowRemoved(kind: kind, index: at)) }
                    )
                } else {
                    NewValueRow(
                        row: row,
                        needsValue: needsValue && (editor.showErrors || row.saved),
                        onChange: { key, value in
                            onEvent(GroupSettingsIntent.RowChanged(kind: kind, index: at, key: key, value: value))
                        },
                        onRemove: { onEvent(GroupSettingsIntent.RowRemoved(kind: kind, index: at)) }
                    )
                }
            }
            Button { onEvent(GroupSettingsIntent.RowAdded(kind: kind)) } label: {
                Label(kind == .Header ? "Add header" : "Add parameter", systemImage: "plus")
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.primary)
                    .frame(minHeight: 40)
            }
            .buttonStyle(.plain)
            .disabled(editor.saving)
        }
    }
}

private struct SavedValueRow: View {
    let row: KeyValueField
    let onChange: () -> Void
    let onRemove: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 0) {
                Text(row.key)
                    .font(OpenSimmerFont.bodyMedium.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                Label("Value saved, hidden", systemImage: "lock.fill")
                    .labelStyle(SmallIconLabel())
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            iconButton("pencil", label: String(localized: "Change \(row.key) value"), action: onChange)
            iconButton("xmark", label: String(localized: "Remove \(row.key)"), action: onRemove)
        }
        .padding(.leading, 16)
        .padding(.trailing, 4)
        .padding(.vertical, 4)
        .frame(minHeight: 56)
        .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 12))
    }
}

private struct NewValueRow: View {
    let row: KeyValueField
    let needsValue: Bool
    let onChange: (String, String) -> Void
    let onRemove: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .center, spacing: 8) {
                OutlinedInput(
                    label: String(localized: "Name"),
                    text: Binding(get: { row.key }, set: { onChange($0, row.value) }),
                    // A saved row's name can't change: Mealie matches hidden values by name.
                    enabled: !row.saved,
                    isError: needsValue && row.key.trimmingCharacters(in: .whitespaces).isEmpty,
                    autocapitalize: false,
                    fill: OpenSimmerColor.surfaceContainerLow
                )
                OutlinedInput(
                    label: String(localized: "Value"),
                    text: Binding(get: { row.value }, set: { onChange(row.key, $0) }),
                    isError: needsValue && row.value.isEmpty,
                    autocapitalize: false,
                    fill: OpenSimmerColor.surfaceContainerLow
                )
                iconButton(
                    "xmark",
                    label: row.saved ? String(localized: "Remove \(row.key)") : String(localized: "Remove this row"),
                    action: onRemove
                )
            }
            if row.saved && needsValue {
                Text("Enter it again: the base URL changed")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.error)
                    .padding(.leading, 16)
                    .padding(.top, 4)
            }
        }
    }
}

private func iconButton(_ systemName: String, label: String, action: @escaping () -> Void) -> some View {
    Button(action: action) {
        Image(systemName: systemName)
            .font(.system(size: 16, weight: .medium))
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .frame(width: 44, height: 44)
            .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
    .accessibilityLabel(label)
}

/// A label whose icon is drawn smaller than its text, like the 14dp lock in Compose.
private struct SmallIconLabel: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 4) {
            configuration.icon.imageScale(.small)
            configuration.title
        }
    }
}

// MARK: - Status

private struct EditorStatus: View {
    let editor: ProviderEditor

    var body: some View {
        VStack(spacing: 0) {
            if let connected = editor.test as? ProviderTest.Connected {
                StatusCard(
                    icon: "checkmark.circle.fill",
                    title: String(localized: "Connected"),
                    message: connected.supportsImages
                        ? String(localized: "\(connected.model) answered and can read photos, so it can be your Photos provider.")
                        : String(localized: "\(connected.model) answered."),
                    container: OpenSimmerColor.tertiaryContainer,
                    content: OpenSimmerColor.onTertiaryContainer,
                    iconTint: OpenSimmerColor.tertiary
                )
            } else if let failed = editor.test as? ProviderTest.Failed {
                StatusCard(
                    icon: "exclamationmark.circle.fill",
                    title: String(localized: "Couldn’t connect"),
                    message: failed.message.map { message in
                        let sentence = message.trimmingCharacters(in: CharacterSet(charactersIn: ".")) + "."
                        return String(localized: "\(sentence) Check the base URL and that Mealie can reach it. You can still save.")
                    } ?? String(localized: "Couldn’t reach your Mealie server to run the test."),
                    container: OpenSimmerColor.errorContainer,
                    content: OpenSimmerColor.onErrorContainer,
                    iconTint: OpenSimmerColor.error
                )
            }
            if editor.saveFailed {
                StatusCard(
                    icon: "exclamationmark.circle.fill",
                    title: nil,
                    message: String(localized: "Couldn’t save the provider. Check the fields and try again."),
                    container: OpenSimmerColor.errorContainer,
                    content: OpenSimmerColor.onErrorContainer,
                    iconTint: OpenSimmerColor.error
                )
            }
        }
    }
}

private struct StatusCard: View {
    let icon: String
    let title: String?
    let message: String
    let container: Color
    let content: Color
    let iconTint: Color

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 18))
                .foregroundStyle(iconTint)
            VStack(alignment: .leading, spacing: 2) {
                if let title {
                    Text(title).font(OpenSimmerFont.bodyMedium.weight(.semibold))
                }
                Text(message).font(OpenSimmerFont.bodySmall)
            }
            .foregroundStyle(content)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(container, in: RoundedRectangle(cornerRadius: 12))
        .padding(.horizontal, 24)
        .padding(.top, 4)
        .padding(.bottom, 8)
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Actions

private struct EditorActions: View {
    let editor: ProviderEditor
    let onEvent: (GroupSettingsIntent) -> Void

    var body: some View {
        let busy = editor.loading || editor.saving
        let testing = editor.test is ProviderTest.Running
        HStack(spacing: 8) {
            if !editor.isAdd {
                Button("Delete") { onEvent(GroupSettingsIntent.DeleteClicked.shared) }
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.error)
                    .disabled(busy)
            }
            Spacer()
            Button {
                onEvent(GroupSettingsIntent.TestClicked.shared)
            } label: {
                Text(testing ? "Testing…" : editor.test != nil ? "Test again" : "Test")
                    .font(OpenSimmerFont.labelLarge)
                    .padding(.horizontal, 8)
                    .frame(minHeight: 32)
            }
            .buttonStyle(.bordered)
            .buttonBorderShape(.capsule)
            .tint(OpenSimmerColor.primary)
            .disabled(busy || testing)
            Button {
                onEvent(GroupSettingsIntent.SaveClicked.shared)
            } label: {
                Group {
                    if editor.saving {
                        ProgressView().controlSize(.small).tint(OpenSimmerColor.onPrimary)
                    } else {
                        Text("Save")
                    }
                }
                .font(OpenSimmerFont.labelLarge)
                .padding(.horizontal, 8)
                .frame(minHeight: 32)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .tint(OpenSimmerColor.primary)
            .disabled(busy)
        }
    }
}
