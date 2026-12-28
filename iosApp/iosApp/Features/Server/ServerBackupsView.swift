import SwiftUI
import Shared

/// Back up now and Upload, the backups on the server, and the restore and delete flows. Mirrors
/// ServerBackupsPaneRoute in server/presentation/ServerBackupsScreen.kt: on iPhone a row opens its
/// actions; on iPad rows carry a Download button and a menu, and the wording says "this device".
struct ServerBackupsView: View {
    let state: ServerBackupsState
    let onEvent: (any ServerBackupsIntent) -> Void
    let onDownload: (BackupFile) -> Void
    let onUpload: () -> Void

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    private var pane: Bool { horizontalSizeClass == .regular }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                VStack(alignment: .leading, spacing: 12) {
                    Text("A backup holds everything on \(state.host): every group, household, person, recipe and photo.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                    actions
                }
                list
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Backups")
        .navigationBarTitleDisplayMode(.inline)
        .confirmationDialog(
            state.actionsFor?.whenText ?? "",
            isPresented: Binding(
                get: { !pane && state.actionsFor != nil },
                set: { if !$0 { onEvent(ServerBackupsIntent.ActionsClosed.shared) } }
            ),
            titleVisibility: .visible,
            presenting: state.actionsFor
        ) { backup in
            Button("Download to this phone") {
                onEvent(ServerBackupsIntent.ActionsClosed.shared)
                onDownload(backup)
            }
            Button("Restore this backup") { onEvent(ServerBackupsIntent.RestoreClicked(backup: backup)) }
            Button("Delete from server", role: .destructive) { onEvent(ServerBackupsIntent.DeleteClicked(backup: backup)) }
        } message: { backup in
            Text(backup.subtitle)
        }
        .sheet(isPresented: Binding(
            get: { state.delete != nil },
            set: { if !$0 { onEvent(ServerBackupsIntent.DeleteCancelled.shared) } }
        )) {
            if let delete = state.delete {
                DeleteSheet(delete: delete, host: state.host, onEvent: onEvent)
            }
        }
        .sheet(isPresented: Binding(
            get: { state.restore is RestoreFlow.Confirm || state.restore is RestoreFlow.Failed },
            set: { if !$0 { onEvent(ServerBackupsIntent.RestoreDismissed.shared) } }
        )) {
            if let confirm = state.restore as? RestoreFlow.Confirm {
                RestoreConfirmSheet(confirm: confirm, host: state.host, onEvent: onEvent)
            } else if let failed = state.restore as? RestoreFlow.Failed {
                RestoreFailedSheet(failed: failed, host: state.host, onEvent: onEvent)
            }
        }
        // Covers everything while the restore runs; it can't be closed.
        .fullScreenCover(isPresented: .constant(state.restore is RestoreFlow.Running)) {
            if let running = state.restore as? RestoreFlow.Running {
                RestoringView(running: running, pane: pane)
            }
        }
    }

    private var actions: some View {
        HStack(spacing: 8) {
            // Stays coloured while it works; the view model ignores a second tap.
            Button {
                onEvent(ServerBackupsIntent.CreateClicked.shared)
            } label: {
                HStack(spacing: 8) {
                    if state.creating {
                        ProgressView().controlSize(.small).tint(OpenSimmerColor.onPrimary)
                    } else {
                        Image(systemName: "plus")
                    }
                    Text(state.creating ? String(localized: "Backing up…") : String(localized: "Back up now"))
                }
                .frame(maxWidth: pane ? nil : .infinity, minHeight: 36)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .tint(OpenSimmerColor.primary)
            .disabled(state.busy && !state.creating)
            Button {
                if !state.busy { onUpload() }
            } label: {
                HStack(spacing: 8) {
                    if state.uploading {
                        ProgressView().controlSize(.small)
                    } else {
                        Image(systemName: "square.and.arrow.up")
                    }
                    Text(state.uploading ? String(localized: "Uploading…") : String(localized: "Upload"))
                }
                .frame(minHeight: 36)
            }
            .buttonStyle(.bordered)
            .buttonBorderShape(.capsule)
            .tint(OpenSimmerColor.primary)
            .disabled(state.busy && !state.uploading)
        }
        .font(OpenSimmerFont.titleMedium)
    }

    @ViewBuilder
    private var list: some View {
        if !state.backups.isEmpty {
            SettingsSection(
                heading: String(localized: "On the server"),
                footnote: pane
                    ? String(localized: "Mealie doesn’t make backups on a schedule. Downloads save a .zip to this device, so you have a copy off the server.")
                    : String(localized: "Mealie doesn’t make backups on a schedule. Downloads save a .zip to this phone, so you have a copy off the server.")
            ) {
                SettingsCard {
                    ForEach(Array(state.backups.enumerated()), id: \.element.name) { index, backup in
                        if index > 0 { RowDivider() }
                        BackupRow(
                            backup: backup,
                            isNew: state.created.contains(backup.name),
                            downloading: state.downloading == backup.name,
                            pane: pane,
                            onEvent: onEvent,
                            onDownload: onDownload
                        )
                    }
                }
            }
        } else if state.isEmpty {
            EmptyBackups()
        } else if state.loading {
            ProgressView()
                .frame(maxWidth: .infinity)
                .padding(.vertical, 48)
        } else if let error = state.loadError {
            SettingsNotice(
                icon: "clock.arrow.circlepath",
                body: String(localized: "Couldn’t read backups. \(actionErrorText(error))"),
                isError: true,
                action: (String(localized: "Try again"), { onEvent(ServerBackupsIntent.RetryClicked.shared) })
            )
        }
    }
}

private struct BackupRow: View {
    let backup: BackupFile
    let isNew: Bool
    let downloading: Bool
    let pane: Bool
    let onEvent: (any ServerBackupsIntent) -> Void
    let onDownload: (BackupFile) -> Void

    var body: some View {
        if pane {
            content
        } else {
            // On a phone the whole row opens the actions.
            Button { onEvent(ServerBackupsIntent.ActionsOpened(backup: backup)) } label: { content }
                .buttonStyle(.plain)
        }
    }

    private var content: some View {
        HStack(spacing: 16) {
            Image(systemName: "doc.zipper")
                .font(.system(size: 20))
                .frame(width: 24)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text(backup.whenText)
                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                Text(backup.subtitle)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .lineLimit(1)
                    .truncationMode(.middle)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if isNew {
                Text("New")
                    .font(OpenSimmerFont.labelMedium.weight(.semibold))
                    .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(OpenSimmerColor.tertiaryContainer, in: Capsule())
            }
            if downloading {
                ProgressView().frame(width: 40, height: 40)
            } else if pane {
                Button { onDownload(backup) } label: {
                    Image(systemName: "arrow.down.circle")
                        .font(.system(size: 20))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 44, height: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(String(localized: "Download \(backup.whenText) backup"))
            }
            if pane {
                Menu {
                    Button { onDownload(backup) } label: { Label("Download to this device", systemImage: "arrow.down.circle") }
                    Button { onEvent(ServerBackupsIntent.RestoreClicked(backup: backup)) } label: {
                        Label("Restore this backup", systemImage: "clock.arrow.circlepath")
                    }
                    Divider()
                    Button(role: .destructive) { onEvent(ServerBackupsIntent.DeleteClicked(backup: backup)) } label: {
                        Label("Delete from server", systemImage: "trash")
                    }
                } label: {
                    Image(systemName: "ellipsis")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 44, height: 44)
                }
                .accessibilityLabel(String(localized: "More for \(backup.whenText) backup"))
            } else {
                Image(systemName: "ellipsis")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 40, height: 40)
                    .accessibilityHidden(true)
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 8)
        .padding(.vertical, 8)
        .frame(minHeight: 72)
        .background(isNew ? SignInColor.sage.opacity(0.06) : Color.clear)
        .contentShape(Rectangle())
    }
}

private struct EmptyBackups: View {
    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "doc.zipper")
                .font(.system(size: 32))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 72, height: 72)
                .background(OpenSimmerColor.surfaceContainerHigh, in: RoundedRectangle(cornerRadius: 24))
                .accessibilityHidden(true)
            Text("No backups yet")
                .font(OpenSimmerFont.headlineSmall)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .accessibilityAddTraits(.isHeader)
            Text("Make one before you update Mealie or clean up storage. Mealie doesn’t make them on its own.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 24)
        .padding(.vertical, 48)
    }
}

// MARK: - Delete and restore

private struct DeleteSheet: View {
    let delete: DeleteBackup
    let host: String
    let onEvent: (any ServerBackupsIntent) -> Void

    var body: some View {
        ServerConfirmSheet(
            icon: "trash",
            title: String(localized: "Delete \(delete.backup.dayText) backup?"),
            confirm: String(localized: "Delete"),
            busy: delete.deleting,
            onCancel: { onEvent(ServerBackupsIntent.DeleteCancelled.shared) },
            onConfirm: { onEvent(ServerBackupsIntent.DeleteConfirmed.shared) }
        ) {
            ConfirmText(String(localized: "\(delete.backup.name) is deleted from \(host). This can’t be undone."))
        }
    }
}

private struct RestoreConfirmSheet: View {
    let confirm: RestoreFlow.Confirm
    let host: String
    let onEvent: (any ServerBackupsIntent) -> Void

    var body: some View {
        let day = confirm.backup.dayText
        ServerConfirmSheet(
            icon: "clock.arrow.circlepath",
            title: String(localized: "Restore \(day) backup?"),
            confirm: String(localized: "Restore"),
            onCancel: { onEvent(ServerBackupsIntent.RestoreDismissed.shared) },
            onConfirm: { onEvent(ServerBackupsIntent.RestoreConfirmed.shared) }
        ) {
            ConfirmText(String(localized: "Everything on \(host) is replaced with this backup, for everyone. Recipes, meal plans and lists added since \(day) are lost. OpenSimmer signs you out when it’s done."))
            Toggle(isOn: Binding(
                get: { confirm.backUpFirst },
                set: { onEvent(ServerBackupsIntent.BackUpFirstToggled(on: $0)) }
            )) {
                Text("Back up today’s data first")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurface)
            }
            .toggleStyle(CheckboxToggleStyle())
            .frame(minHeight: 48)
        }
    }
}

/// A checkbox in the error colour, as the restore dialog shows it.
private struct CheckboxToggleStyle: ToggleStyle {
    func makeBody(configuration: Configuration) -> some View {
        Button { configuration.isOn.toggle() } label: {
            HStack(spacing: 12) {
                Image(systemName: configuration.isOn ? "checkmark.square.fill" : "square")
                    .font(.system(size: 20))
                    .foregroundStyle(configuration.isOn ? OpenSimmerColor.error : OpenSimmerColor.onSurfaceVariant)
                configuration.label
                Spacer(minLength: 0)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(configuration.isOn ? [.isSelected] : [])
    }
}

private struct RestoreFailedSheet: View {
    let failed: RestoreFlow.Failed
    let host: String
    let onEvent: (any ServerBackupsIntent) -> Void

    var body: some View {
        let beforeRestore = failed.failedAt == .BackUp
        let safety = beforeRestore ? nil : failed.safety
        ServerConfirmSheet(
            icon: "exclamationmark.circle.fill",
            title: beforeRestore ? String(localized: "Couldn’t back up first") : String(localized: "Couldn’t restore"),
            cancel: safety == nil ? nil : String(localized: "Close"),
            confirm: safety.map { String(localized: "Restore \($0.timeText)") } ?? String(localized: "Close"),
            destructive: false,
            onCancel: { onEvent(ServerBackupsIntent.RestoreDismissed.shared) },
            onConfirm: {
                if let safety {
                    onEvent(ServerBackupsIntent.RestoreClicked(backup: safety))
                } else {
                    onEvent(ServerBackupsIntent.RestoreDismissed.shared)
                }
            }
        ) {
            ConfirmText(summary(beforeRestore: beforeRestore))
            Text(detail)
                .font(OpenSimmerFont.bodySmall)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .background(OpenSimmerColor.background, in: RoundedRectangle(cornerRadius: 12))
            if let safety {
                ConfirmText(String(localized: "To get back to where you were, restore today’s \(safety.timeText) backup, made just before this one."))
            }
        }
    }

    private func summary(beforeRestore: Bool) -> String {
        if beforeRestore {
            return String(localized: "Mealie couldn’t make a backup, so nothing was restored. Everything on \(host) is as it was.")
        }
        if case .rejected(let box) = failed.error.sealedType() {
            if let status = box.value.status {
                return String(localized: "Mealie stopped partway with Error \(Int(status)). Some data on \(host) may be missing until you restore again.")
            }
            return String(localized: "Mealie couldn’t restore it. Some data on \(host) may be missing until you restore again.")
        }
        return String(localized: "OpenSimmer lost touch with Mealie partway. The restore may still be running on \(host), or it may have stopped. Check in a minute.")
    }

    private var detail: String {
        guard case .rejected(let box) = failed.error.sealedType() else { return actionErrorText(failed.error) }
        let log = String(localized: "Mealie’s server log has the details.")
        guard let message = box.value.message else { return log }
        let sentence = message.hasSuffix(".") ? message : message + "."
        return sentence + " " + log
    }
}

private struct RestoringView: View {
    let running: RestoreFlow.Running
    let pane: Bool

    var body: some View {
        let steps = running.stepList
        let currentIndex = steps.firstIndex(of: running.current) ?? 0
        VStack(spacing: 16) {
            ProgressView().controlSize(.large)
            Text("Restoring backup…")
                .font(OpenSimmerFont.headlineSmall)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .multilineTextAlignment(.center)
            Text("Keep OpenSimmer open. Other people using Mealie may see errors for a minute.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
                .frame(maxWidth: 420)
            VStack(alignment: .leading, spacing: 8) {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                    StepRow(label: label(step, done: index < currentIndex), done: index < currentIndex, current: index == currentIndex)
                }
            }
            .padding(.top, 8)
        }
        .padding(.horizontal, 40)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(OpenSimmerColor.surface)
        .interactiveDismissDisabled()
        .accessibilityElement(children: .contain)
    }

    private func label(_ step: RestoreStep, done: Bool) -> String {
        switch step {
        case .BackUp: done ? String(localized: "Backed up today’s data") : String(localized: "Backing up today’s data")
        case .Restore: String(localized: "Restoring \(running.backup.dayText) backup")
        default: pane ? String(localized: "Signing out of OpenSimmer") : String(localized: "Signing out of this phone")
        }
    }
}

private struct StepRow: View {
    let label: String
    let done: Bool
    let current: Bool

    var body: some View {
        let color: Color = done ? SignInColor.sage : (current ? OpenSimmerColor.onSurface : OpenSimmerColor.onSurfaceVariant)
        HStack(spacing: 8) {
            Image(systemName: done ? "checkmark.circle.fill" : (current ? "smallcircle.filled.circle" : "circle"))
                .font(.system(size: 18))
                .foregroundStyle(done ? SignInColor.sage : (current ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant))
            Text(label)
                .font(current ? OpenSimmerFont.bodyMedium.weight(.medium) : OpenSimmerFont.bodyMedium)
                .foregroundStyle(color)
        }
    }
}
