import SwiftUI
import Shared

/// Titles, icons and summaries for the Profile screen. Mirrors profile/presentation/ProfileLabels.kt.
extension ProfileSection {
    var icon: String {
        switch self {
        case .device: return "desktopcomputer"
        case .household: return "house"
        case .group: return "person.3"
        case .server: return "server.rack"
        case .about: return "info.circle"
        }
    }

    var title: String {
        switch self {
        case .device: return String(localized: "This device")
        case .household: return String(localized: "Household")
        case .group: return String(localized: "Group")
        case .server: return String(localized: "Server")
        case .about: return String(localized: "About")
        }
    }

    /// The line under a section's title; offline server-backed sections say they're unavailable.
    func subtitle(_ state: ProfileState) -> String {
        if needsServer && state.status == .offline {
            return String(localized: "Available when you’re back online.")
        }
        switch self {
        case .device: return String(localized: "Only saved on this device. Your Mealie server isn’t changed.")
        case .household:
            if let name = state.account?.householdName, !name.isEmpty {
                return String(localized: "Shared with everyone in \(name).")
            }
            return String(localized: "Shared with everyone in your household.")
        case .group: return String(localized: "Shared across every household in your group.")
        case .server: return String(localized: "The Mealie server this app is signed in to.")
        case .about: return AppInfo.aboutLine
        }
    }

    /// The short line under a section in the iPad section list.
    func summary(_ state: ProfileState) -> String {
        if needsServer && state.status == .offline {
            return String(localized: "Available when you’re back online")
        }
        switch self {
        case .device: return String(localized: "Appearance, cooking, offline, reminders")
        case .household: return String(localized: "Settings, members, webhooks")
        case .group: return String(localized: "Privacy, data, migrations")
        case .server:
            let head = ProfileRow.serverStatusLine(state).components(separatedBy: " · ").first ?? ""
            if let host = state.server?.host, !host.isEmpty { return "\(host) · \(head)" }
            return head
        case .about: return String(localized: "Source code, feedback, licenses")
        }
    }

    private var needsServer: Bool { self == .household || self == .group }
}

extension ProfileRow {
    var icon: String {
        switch self {
        case .appearance: return "paintpalette"
        case .startScreen: return "house"
        case .amounts: return "ruler"
        case .keepScreenOn: return "fork.knife"
        case .checkedToBottom: return "checklist"
        case .reminders: return "bell"
        case .offlineRecipes: return "arrow.down.circle"
        case .wifiOnlyPhotos: return "wifi"
        case .haptics: return "iphone.radiowaves.left.and.right"
        case .householdSettings: return "slider.horizontal.3"
        case .members: return "person.2"
        case .webhooks: return "link"
        case .notifiers: return "megaphone"
        case .groupSettings: return "gearshape"
        case .manageData: return "externaldrive"
        case .dataMigrations: return "square.and.arrow.down.on.square"
        case .serverStatus: return "server.rack"
        case .switchServer: return "arrow.left.arrow.right"
        case .signOut: return "rectangle.portrait.and.arrow.right"
        case .sourceCode: return "chevron.left.forwardslash.chevron.right"
        case .sendFeedback: return "bubble.left"
        case .licenses: return "doc.text"
        case .editProfile: return "pencil"
        case .invite: return "person.badge.plus"
        }
    }

    func title(_ state: ProfileState) -> String {
        switch self {
        case .serverStatus:
            if let host = state.server?.host, !host.isEmpty { return host }
            return String(localized: "Mealie server")
        case .appearance: return String(localized: "Appearance")
        case .startScreen: return String(localized: "Start screen")
        case .amounts: return String(localized: "Amounts")
        case .keepScreenOn: return String(localized: "Keep screen on while cooking")
        case .checkedToBottom: return String(localized: "Move checked items to the bottom")
        case .reminders: return String(localized: "Reminders")
        case .offlineRecipes: return String(localized: "Offline recipes")
        case .wifiOnlyPhotos: return String(localized: "Download photos on Wi-Fi only")
        case .haptics: return String(localized: "Haptic feedback")
        case .householdSettings: return String(localized: "Household settings")
        case .members: return String(localized: "Members")
        case .webhooks: return String(localized: "Webhooks")
        case .notifiers: return String(localized: "Notifiers")
        case .groupSettings: return String(localized: "Group settings")
        case .manageData: return String(localized: "Manage data")
        case .dataMigrations: return String(localized: "Data migrations")
        case .switchServer: return String(localized: "Switch server")
        case .signOut: return String(localized: "Sign out")
        case .sourceCode: return String(localized: "Source code")
        case .sendFeedback: return String(localized: "Send feedback")
        case .licenses: return String(localized: "Open-source licenses")
        case .editProfile: return String(localized: "Edit profile")
        case .invite: return String(localized: "Invite someone")
        }
    }

    /// The grey line under a row's title, or nil when the row has none.
    func subtitle(_ state: ProfileState) -> String? {
        switch self {
        case .appearance:
            let theme: String
            switch state.settings.themeMode {
            case .system: theme = String(localized: "System theme")
            case .light: theme = String(localized: "Light theme")
            case .dark: theme = String(localized: "Dark theme")
            }
            return "\(theme) · \(state.settings.accent.label)"
        case .amounts: return String(localized: "How quantities are written")
        case .keepScreenOn: return String(localized: "In cook mode and on recipe steps")
        case .checkedToBottom: return String(localized: "Shopping lists")
        case .reminders: return String(localized: "What’s for dinner, and more")
        case .offlineRecipes: return String(localized: "Saved recipes and photos")
        case .householdSettings: return String(localized: "Meal plan start day, privacy")
        case .members: return String(localized: "People in your household")
        case .webhooks: return String(localized: "Trigger on meal plan days")
        case .notifiers: return String(localized: "Email and push on events")
        case .groupSettings: return String(localized: "Privacy")
        case .manageData: return String(localized: "Foods, units, labels and more")
        case .dataMigrations: return String(localized: "Import from Nextcloud, Chowdown and others")
        case .serverStatus: return Self.serverStatusLine(state)
        case .sourceCode: return String(localized: "GitHub")
        default: return nil
        }
    }

    /// The value at the trailing edge of a row, e.g. the current start screen.
    var value: String? {
        self == .startScreen ? String(localized: "Recipes") : nil
    }

    var isSwitch: Bool {
        self == .keepScreenOn || self == .checkedToBottom || self == .wifiOnlyPhotos || self == .haptics
    }

    /// "Connected · Mealie v3.31 · Up to date", "Connecting…", "Offline · last synced 9:41 AM"…
    static func serverStatusLine(_ state: ProfileState) -> String {
        let raw = state.server?.version ?? ""
        let version = raw.hasPrefix("v") ? String(raw.dropFirst()) : raw
        switch state.status {
        case .loading: return String(localized: "Connecting…")
        case .offline:
            let time = state.server?.lastSyncedAt.map { ProfileTime.clock($0.date) } ?? "—"
            return String(localized: "Offline · last synced \(time)")
        case .error:
            return String(localized: "Not responding · \(state.errorDetail ?? "")")
        case .ready:
            if version.isEmpty { return String(localized: "Mealie server") }
            if state.showUpdate || state.server?.latestVersion == nil {
                return String(localized: "Connected · Mealie v\(version)")
            }
            return String(localized: "Connected · Mealie v\(version) · Up to date")
        }
    }
}

enum AppInfo {
    static var version: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
    }

    static var aboutLine: String {
        String(localized: "Simmerly \(version) · Made for Mealie")
    }
}

enum ProfileTime {
    /// "9:41 AM".
    static func clock(_ date: Date) -> String {
        date.formatted(date: .omitted, time: .shortened)
    }

    /// "today at 9:41 AM", or "Nov 28 at 9:41 AM" for an older sync.
    static func moment(_ date: Date) -> String {
        let time = clock(date)
        if Calendar.current.isDateInToday(date) {
            return String(localized: "today at \(time)")
        }
        let day = date.formatted(.dateTime.month(.abbreviated).day())
        return String(localized: "\(day) at \(time)")
    }
}

extension KotlinInstant {
    var date: Date { Date(timeIntervalSince1970: Double(toEpochMilliseconds()) / 1000) }
}
