import SwiftUI
import Shared

/// Titles, icons and summaries for the Profile screen. Mirrors profile/presentation/ProfileLabels.kt.
extension ProfileSection {
    var icon: String {
        switch self {
        case .Device: return "desktopcomputer"
        case .Household: return "house"
        case .Group: return "person.3"
        case .Server: return "server.rack"
        case .About: return "info.circle"
        }
    }

    var title: String {
        switch self {
        case .Device: return String(localized: "This device")
        case .Household: return String(localized: "Household")
        case .Group: return String(localized: "Group")
        case .Server: return String(localized: "Server")
        case .About: return String(localized: "About")
        }
    }

    /// The line under a section's title; offline server-backed sections say they're unavailable.
    func subtitle(_ state: ProfileState) -> String {
        if needsServer && state.status == .Offline {
            return String(localized: "Available when you’re back online.")
        }
        switch self {
        case .Device: return String(localized: "Only saved on this device. Your Mealie server isn’t changed.")
        case .Household:
            if let name = state.account?.householdName, !name.isEmpty {
                return String(localized: "Shared with everyone in \(name).")
            }
            return String(localized: "Shared with everyone in your household.")
        case .Group: return String(localized: "Shared across every household in your group.")
        case .Server: return String(localized: "The Mealie server this app is signed in to.")
        case .About: return AppInfo.aboutLine
        }
    }

    /// The short line under a section in the iPad section list.
    func summary(_ state: ProfileState) -> String {
        if needsServer && state.status == .Offline {
            return String(localized: "Available when you’re back online")
        }
        switch self {
        case .Device: return String(localized: "Appearance, cooking, offline, reminders")
        case .Household: return String(localized: "Settings, members, webhooks")
        case .Group: return String(localized: "Privacy, data, migrations")
        case .Server:
            let head = ProfileRow.serverStatusLine(state).components(separatedBy: " · ").first ?? ""
            if let host = state.server?.host, !host.isEmpty { return "\(host) · \(head)" }
            return head
        case .About: return String(localized: "Source code, feedback, licenses")
        }
    }

    private var needsServer: Bool { self == .Household || self == .Group }
}

extension ProfileRow {
    var icon: String {
        switch self {
        case .Appearance: return "paintpalette"
        case .StartScreen: return "house"
        case .Amounts: return "ruler"
        case .KeepScreenOn: return "fork.knife"
        case .CheckedToBottom: return "checklist"
        case .Reminders: return "bell"
        case .OfflineRecipes: return "arrow.down.circle"
        case .Haptics: return "iphone.radiowaves.left.and.right"
        case .HouseholdSettings: return "slider.horizontal.3"
        case .Members: return "person.2"
        case .Webhooks: return "link"
        case .Notifiers: return "megaphone"
        case .GroupSettings: return "gearshape"
        case .ManageData: return "externaldrive"
        case .DataMigrations: return "square.and.arrow.down.on.square"
        case .ServerStatus: return "server.rack"
        case .SwitchServer: return "arrow.left.arrow.right"
        case .SignOut: return "rectangle.portrait.and.arrow.right"
        case .SourceCode: return "chevron.left.forwardslash.chevron.right"
        case .SendFeedback: return "bubble.left"
        case .PrivacyPolicy: return "hand.raised"
        case .Licenses: return "doc.text"
        case .EditProfile: return "pencil"
        case .Invite: return "person.badge.plus"
        }
    }

    func title(_ state: ProfileState) -> String {
        switch self {
        case .ServerStatus:
            if let host = state.server?.host, !host.isEmpty { return host }
            return String(localized: "Mealie server")
        case .Appearance: return String(localized: "Appearance")
        case .StartScreen: return String(localized: "Start screen")
        case .Amounts: return String(localized: "Amounts")
        case .KeepScreenOn: return String(localized: "Keep screen on while cooking")
        case .CheckedToBottom: return String(localized: "Move checked items to the bottom")
        case .Reminders: return String(localized: "Reminders")
        case .OfflineRecipes: return String(localized: "Offline recipes")
        case .Haptics: return String(localized: "Haptic feedback")
        case .HouseholdSettings: return String(localized: "Household settings")
        case .Members: return String(localized: "Members")
        case .Webhooks: return String(localized: "Webhooks")
        case .Notifiers: return String(localized: "Notifiers")
        case .GroupSettings: return String(localized: "Group settings")
        case .ManageData: return String(localized: "Manage data")
        case .DataMigrations: return String(localized: "Data migrations")
        case .SwitchServer: return String(localized: "Switch server")
        case .SignOut: return String(localized: "Sign out")
        case .SourceCode: return String(localized: "Source code")
        case .SendFeedback: return String(localized: "Send feedback")
        case .PrivacyPolicy: return String(localized: "Privacy policy")
        case .Licenses: return String(localized: "Open-source licenses")
        case .EditProfile: return String(localized: "Edit profile")
        case .Invite: return String(localized: "Invite someone")
        }
    }

    /// The grey line under a row's title, or nil when the row has none.
    func subtitle(_ state: ProfileState) -> String? {
        switch self {
        case .Appearance:
            let theme: String
            switch state.settings.themeMode {
            case .System: theme = String(localized: "System theme")
            case .Light: theme = String(localized: "Light theme")
            case .Dark: theme = String(localized: "Dark theme")
            }
            return "\(theme) · \(state.settings.accent.label)"
        case .Amounts: return String(localized: "How quantities are written")
        case .KeepScreenOn: return String(localized: "In cook mode and on recipe steps")
        case .CheckedToBottom: return String(localized: "Shopping lists")
        case .Reminders: return String(localized: "What’s for dinner, and more")
        case .OfflineRecipes: return String(localized: "Saved recipes and photos")
        case .HouseholdSettings: return String(localized: "Meal plan start day, privacy")
        case .Members: return String(localized: "People in your household")
        case .Webhooks: return String(localized: "Trigger on meal plan days")
        case .Notifiers: return String(localized: "Email and push on events")
        case .GroupSettings: return String(localized: "Privacy")
        case .ManageData: return String(localized: "Foods, units, labels and more")
        case .DataMigrations: return String(localized: "Import from Nextcloud, Chowdown and others")
        case .ServerStatus: return Self.serverStatusLine(state)
        case .SourceCode: return String(localized: "GitHub")
        default: return nil
        }
    }

    /// The value at the trailing edge of a row, e.g. the current start screen.
    var value: String? {
        self == .StartScreen ? String(localized: "Recipes") : nil
    }

    var isSwitch: Bool {
        self == .KeepScreenOn || self == .CheckedToBottom || self == .Haptics
    }

    /// "Connected · Mealie v3.31 · Up to date", "Connecting…", "Offline · last synced 9:41 AM"…
    static func serverStatusLine(_ state: ProfileState) -> String {
        let raw = state.server?.version ?? ""
        let version = raw.hasPrefix("v") ? String(raw.dropFirst()) : raw
        switch state.status {
        case .Loading: return String(localized: "Connecting…")
        case .Offline:
            let time = state.server?.lastSyncedAt.map { ProfileTime.clock($0.date) } ?? "—"
            return String(localized: "Offline · last synced \(time)")
        case .Error:
            return String(localized: "Not responding · \(state.errorDetail?.localized ?? "")")
        case .Ready:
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

    /// The build number, e.g. "42".
    static var build: String? {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String
    }

    static var aboutLine: String {
        String(localized: "OpenSimmer \(version) · Made for Mealie")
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

extension Instant {
    var date: Date { Date(timeIntervalSince1970: Double(toEpochMilliseconds()) / 1000) }
}
