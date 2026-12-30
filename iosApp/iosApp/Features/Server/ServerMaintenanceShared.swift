import SwiftUI
import Shared

/// Bytes as Mealie shows them, in 1024s: "980 MB", "1.2 GB".
func serverSize(_ bytes: Int64) -> String {
    ExportedKotlinPackages.dev.juanrincon.opensimmer.server.domain.formatServerSize(bytes: bytes)
}

/// Why a maintenance action failed, as a sentence. Mirrors actionErrorText in ServerStorageScreen.kt.
func actionErrorText(_ error: any ServerActionError) -> String {
    switch error.sealedType() {
    case .offline: return String(localized: "You’re offline.")
    case .unreachable: return String(localized: "Mealie didn’t answer.")
    case .rejected(let box):
        let rejected = box.value
        if let message = rejected.message {
            let trimmed = message.hasSuffix(".") ? String(message.dropLast()) : message
            return String(localized: "Mealie said: \(trimmed).")
        }
        if let status = rejected.status {
            return String(localized: "Mealie answered with Error \(Int(status)).")
        }
        return String(localized: "Something went wrong.")
    }
}

/// A backup date in the server's own clock, as a `Date` in this device's calendar: Mealie gives no zone.
func backupDate(_ at: LocalDateTime) -> Date? {
    var parts = DateComponents()
    parts.year = Int(at.year)
    parts.month = Int(at.month.rawValue) + 1 // Kotlin's Month counts from 0
    parts.day = Int(at.day)
    parts.hour = Int(at.hour)
    parts.minute = Int(at.minute)
    return Calendar.current.date(from: parts)
}

/// "Dec 14, 3:00 AM", in the server's own time.
func formatBackupTime(_ at: LocalDateTime) -> String {
    guard let date = backupDate(at) else { return "" }
    return "\(date.formatted(.dateTime.month(.abbreviated).day())), \(date.formatted(date: .omitted, time: .shortened))"
}

extension BackupFile {
    /// "Today, 9:41 AM" or "Dec 14, 8:20 PM"; the file name when Mealie gave no date.
    var whenText: String {
        guard let at = date, let day = backupDate(at) else { return name }
        if Calendar.current.isDateInToday(day) { return String(localized: "Today, \(timeText)") }
        return formatBackupTime(at)
    }

    /// "1.2 GB · mealie_2026.12.14.zip".
    var subtitle: String {
        guard let size else { return name }
        return String(localized: "\(serverSize(size)) · \(name)")
    }

    /// "Dec 12", for titles.
    var dayText: String {
        guard let at = date, let day = backupDate(at) else { return name }
        return day.formatted(.dateTime.month(.abbreviated).day())
    }

    /// "9:41 AM".
    var timeText: String {
        guard let at = date, let day = backupDate(at) else { return name }
        return day.formatted(date: .omitted, time: .shortened)
    }
}

/// A confirmation in a sheet, as the other settings screens show them: an icon, a title, a body,
/// then the buttons on the trailing edge. `busy` keeps it open and shows a spinner on the confirm
/// button.
struct ServerConfirmSheet<Body: View>: View {
    let icon: String
    var iconColor: Color = OpenSimmerColor.error
    let title: String
    var leading: (String, () -> Void)? = nil
    var cancel: String? = String(localized: "Cancel")
    let confirm: String
    var destructive = true
    var busy = false
    let onCancel: () -> Void
    let onConfirm: () -> Void
    @ViewBuilder let content: () -> Body

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.system(size: 24))
                    .foregroundStyle(iconColor)
                    .accessibilityHidden(true)
                Text(title)
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .multilineTextAlignment(.center)
                VStack(alignment: .leading, spacing: 12) { content() }
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(maxWidth: .infinity, alignment: .leading)
                HStack(spacing: 8) {
                    if let leading {
                        Button(leading.0, action: leading.1).disabled(busy)
                    }
                    Spacer()
                    if let cancel {
                        Button(cancel, action: onCancel).disabled(busy)
                    }
                    Button {
                        if !busy { onConfirm() }
                    } label: {
                        HStack(spacing: 8) {
                            if busy {
                                ProgressView().controlSize(.small)
                                    .tint(destructive ? OpenSimmerColor.onError : OpenSimmerColor.onPrimary)
                            }
                            Text(confirm)
                        }
                    }
                    .filledButton(
                        container: destructive ? OpenSimmerColor.error : OpenSimmerColor.primary,
                        content: destructive ? OpenSimmerColor.onError : OpenSimmerColor.onPrimary
                    )
                    .allowsHitTesting(!busy)
                }
                .font(OpenSimmerFont.labelLarge)
            }
            .padding(24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationBackground(OpenSimmerColor.surface)
        .presentationSizing(.form)
        .interactiveDismissDisabled(busy)
    }
}

/// The paragraph style inside a confirm sheet.
struct ConfirmText: View {
    let text: String
    init(_ text: String) { self.text = text }

    var body: some View {
        Text(text).frame(maxWidth: .infinity, alignment: .leading)
    }
}
