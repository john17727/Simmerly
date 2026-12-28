import SwiftUI
import Shared

/// What Mealie's data folder holds, what can be cleaned, and a link to Backups. Mirrors
/// ServerStorageBody in server/presentation/ServerStorageScreen.kt.
struct ServerStorageView: View {
    let state: ServerStorageState
    let onEvent: (ServerStorageIntent) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                if let report = state.report {
                    UsageCard(host: state.host, usage: report.usage)
                    CleanupSection(state: state, onEvent: onEvent)
                    SettingsCard {
                        NavigationLink {
                            ServerBackupsRoot()
                        } label: {
                            BackupsLinkLabel(subtitle: backupsSubtitle(report.usage.backups))
                        }
                        .buttonStyle(.plain)
                    }
                } else if state.loading {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 48)
                } else if let error = state.loadError {
                    SettingsNotice(
                        icon: "internaldrive",
                        body: String(localized: "Couldn’t read storage. \(actionErrorText(error))"),
                        isError: true,
                        action: (String(localized: "Try again"), { onEvent(ServerStorageIntent.RetryClicked.shared) })
                    )
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Storage and cleanup")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: Binding(
            get: { state.confirming != nil },
            set: { if !$0 { onEvent(ServerStorageIntent.CleanCancelled.shared) } }
        )) {
            if let target = state.confirming {
                CleanConfirmSheet(target: target, state: state, onEvent: onEvent)
            }
        }
    }

    private func backupsSubtitle(_ bytes: Int64?) -> String? {
        guard let bytes else { return nil }
        let size = serverSize(bytes)
        guard let count = state.backupCount.map(Int.init) else { return String(localized: "Backups use \(size)") }
        return count == 1 ? String(localized: "1 backup uses \(size)") : String(localized: "\(count) backups use \(size)")
    }
}

private struct BackupsLinkLabel: View {
    let subtitle: String?

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: "clock.arrow.circlepath")
                .font(.system(size: 20))
                .frame(width: 24)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            VStack(alignment: .leading, spacing: 0) {
                Text("Backups")
                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                if let subtitle {
                    Text(subtitle)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Image(systemName: "chevron.right")
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(OpenSimmerColor.outline)
        }
        .padding(.leading, 16)
        .padding(.trailing, 14)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
        .contentShape(Rectangle())
    }
}

// MARK: - Usage

private struct UsageCard: View {
    let host: String
    let usage: StorageUsage

    private struct Part: Identifiable {
        let label: String
        let bytes: Int64
        let color: Color
        var id: String { label }
    }

    var body: some View {
        let parts = self.parts
        let total = max(usage.total, 1)
        VStack(alignment: .leading, spacing: 16) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Mealie data folder on \(host)")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text(serverSize(usage.total))
                    .font(OpenSimmerFont.displaySmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
            }
            // One bar, a segment per part, in proportion to its size.
            GeometryReader { proxy in
                let shown = parts.filter { $0.bytes > 0 }
                let gaps = CGFloat(max(shown.count - 1, 0)) * 2
                HStack(spacing: 2) {
                    ForEach(shown) { part in
                        part.color.frame(width: max((proxy.size.width - gaps) * CGFloat(part.bytes) / CGFloat(total), 0))
                    }
                }
            }
            .frame(height: 12)
            .background(OpenSimmerColor.background)
            .clipShape(Capsule())
            .accessibilityElement()
            .accessibilityLabel(parts.map { "\($0.label) \(serverSize($0.bytes))" }.joined(separator: ", "))
            // The legend, two to a row.
            Grid(alignment: .leading, horizontalSpacing: 16, verticalSpacing: 8) {
                ForEach(0..<((parts.count + 1) / 2), id: \.self) { row in
                    GridRow {
                        legend(parts[row * 2])
                        if row * 2 + 1 < parts.count { legend(parts[row * 2 + 1]) } else { Color.clear.gridCellUnsizedAxes([.horizontal, .vertical]) }
                    }
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 20))
    }

    private var parts: [Part] {
        [
            Part(label: String(localized: "Recipes"), bytes: usage.recipes ?? 0, color: OpenSimmerColor.primary),
            Part(label: String(localized: "Backups"), bytes: usage.backups ?? 0, color: SignInColor.sage),
            Part(label: String(localized: "Groups"), bytes: usage.groups ?? 0, color: OpenSimmerColor.outline),
            Part(label: String(localized: "Temporary"), bytes: usage.temp ?? 0, color: OpenSimmerColor.outlineVariant),
            Part(label: String(localized: "Users"), bytes: usage.users ?? 0, color: OpenSimmerColor.inverseSurface),
        ]
    }

    private func legend(_ part: Part) -> some View {
        HStack(spacing: 8) {
            RoundedRectangle(cornerRadius: 3).fill(part.color).frame(width: 10, height: 10)
            Text(part.label)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(maxWidth: .infinity, alignment: .leading)
            Text(serverSize(part.bytes))
                .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                .foregroundStyle(OpenSimmerColor.onSurface)
        }
    }
}

// MARK: - Cleanup

private struct CleanupSection: View {
    let state: ServerStorageState
    let onEvent: (ServerStorageIntent) -> Void

    var body: some View {
        SettingsSection(
            heading: String(localized: "Clean up"),
            footnote: String(localized: "Cleaning only removes files no recipe uses. It can’t be undone, so make a backup first if you’re unsure.")
        ) {
            SettingsCard {
                CleanupRow(target: .Images, state: state, onEvent: onEvent)
                RowDivider()
                CleanupRow(target: .RecipeFolders, state: state, onEvent: onEvent)
                RowDivider()
                CleanupRow(target: .Temp, state: state, onEvent: onEvent)
            }
        }
    }
}

private struct CleanupRow: View {
    let target: CleanTarget
    let state: ServerStorageState
    let onEvent: (ServerStorageIntent) -> Void

    var body: some View {
        let amount = state.amount(target: target) ?? 0
        let nothing = amount <= 0
        let busy = state.cleaning == target
        HStack(spacing: 16) {
            Image(systemName: nothing ? "checkmark.circle.fill" : icon)
                .font(.system(size: 20))
                .frame(width: 24)
                .foregroundStyle(nothing ? SignInColor.sage : OpenSimmerColor.onSurfaceVariant)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text(title)
                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                Text(subtitle(amount: amount, nothing: nothing))
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            if busy {
                ProgressView()
                    .frame(width: 40, height: 40)
                    .accessibilityLabel(String(localized: "Cleaning"))
            } else if !nothing {
                Button("Clean") { onEvent(ServerStorageIntent.CleanClicked(target: target)) }
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.capsule)
                    .tint(OpenSimmerColor.onSurface)
                    .font(OpenSimmerFont.labelLarge)
                    .disabled(state.cleaning != nil)
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 8)
        .padding(.vertical, 12)
        .frame(minHeight: 72)
    }

    private var icon: String {
        switch target {
        case .Images: "photo.badge.exclamationmark"
        case .RecipeFolders: "folder.badge.minus"
        default: "clock.badge.xmark"
        }
    }

    private var title: String {
        switch target {
        case .Images: String(localized: "Unused images")
        case .RecipeFolders: String(localized: "Empty recipe folders")
        default: String(localized: "Temporary files")
        }
    }

    private func subtitle(amount: Int64, nothing: Bool) -> String {
        if nothing { return String(localized: "Nothing to clean") }
        let count = Int(amount)
        switch target {
        case .Images:
            return count == 1 ? String(localized: "1 image no recipe uses") : String(localized: "\(count) images no recipe uses")
        case .RecipeFolders:
            return count == 1 ? String(localized: "1 folder left by deleted recipes") : String(localized: "\(count) folders left by deleted recipes")
        default:
            return String(localized: "\(serverSize(amount)) from imports and scraping")
        }
    }
}

private struct CleanConfirmSheet: View {
    let target: CleanTarget
    let state: ServerStorageState
    let onEvent: (ServerStorageIntent) -> Void

    var body: some View {
        ServerConfirmSheet(
            icon: "trash.slash",
            title: title,
            leading: (String(localized: "Back up first"), { onEvent(ServerStorageIntent.BackUpFirstClicked.shared) }),
            confirm: String(localized: "Delete"),
            onCancel: { onEvent(ServerStorageIntent.CleanCancelled.shared) },
            onConfirm: { onEvent(ServerStorageIntent.CleanConfirmed.shared) }
        ) {
            ConfirmText(bodyText)
        }
    }

    private var count: Int { Int(state.amount(target: target) ?? 0) }

    private var title: String {
        switch target {
        case .Images: count == 1 ? String(localized: "Delete 1 unused image?") : String(localized: "Delete \(count) unused images?")
        case .RecipeFolders: count == 1 ? String(localized: "Delete 1 empty folder?") : String(localized: "Delete \(count) empty folders?")
        default: String(localized: "Delete temporary files?")
        }
    }

    private var bodyText: String {
        switch target {
        case .Images:
            String(localized: "These images aren’t used by any recipe on \(state.host). They’re deleted from the server for everyone, and this can’t be undone.")
        case .RecipeFolders:
            String(localized: "These recipe folders on \(state.host) were left behind by deleted recipes. They’re deleted from the server, and this can’t be undone.")
        default:
            String(localized: "Mealie keeps these on \(state.host) from imports and recipe scraping. An import that’s running right now may fail.")
        }
    }
}
