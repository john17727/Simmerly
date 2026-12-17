import SwiftUI
import UIKit
import Shared

/// Server details: the hero, the update banner, then Connection, About, and for admins Health,
/// Details and Maintenance. Mirrors ServerDetailsBody in server/presentation/ServerDetailsScreen.kt;
/// sections sit side by side when there's room for two 320pt columns, as on the foldable boards.
struct ServerDetailsView: View {
    let state: ServerDetailsState
    let onEvent: (ServerDetailsIntent) -> Void
    let onSwitchServer: () -> Void
    let onCopied: () -> Void

    @Environment(\.openURL) private var openURL

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                if state.isOffline {
                    SettingsNotice(icon: "icloud.slash", title: String(localized: "You’re offline"), body: offlineBody)
                }
                ServerHero(state: state, onEvent: onEvent, onSwitchServer: onSwitchServer)
                if state.showUpdateBanner, let details = state.details, let latest = details.admin?.latestVersion {
                    ServerUpdateBanner(
                        latest: trimV(latest),
                        current: details.version,
                        onDismiss: { onEvent(ServerDetailsIntent.UpdateDismissed.shared) },
                        onWhatsNew: {
                            if let url = URL(string: "https://github.com/mealie-recipes/mealie/releases/tag/v\(trimV(latest))") {
                                openURL(url)
                            }
                        }
                    )
                }
                ServerSections(state: state, onEvent: onEvent, onCopied: onCopied)
                if !state.isAdmin && state.details != nil {
                    SettingsNotice(icon: "person.badge.shield.checkmark", body: String(localized: "Server health, storage and backups are for admins."))
                }
                Text("Email, sign-in methods and the base URL are set where you host Mealie, not in the app.")
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(SimmerlyColor.background)
        .navigationTitle("Server")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: Binding(
            get: { state.emailTest != nil },
            set: { if !$0 { onEvent(ServerDetailsIntent.EmailDismissed.shared) } }
        )) {
            if let test = state.emailTest {
                EmailTestSheet(test: test, onEvent: onEvent)
            }
        }
    }

    private var offlineBody: String {
        guard let synced = state.detailsSyncedAt else {
            return String(localized: "Maintenance and backups need a connection.")
        }
        return String(localized: "Showing what Simmerly knew at \(ProfileTime.clock(synced.date)). Maintenance and backups need a connection.")
    }
}

func trimV(_ version: String) -> String {
    version.hasPrefix("v") ? String(version.dropFirst()) : version
}

/// The sections, one under another, or two to a row when the width allows.
private struct ServerSections: View {
    let state: ServerDetailsState
    let onEvent: (ServerDetailsIntent) -> Void
    let onCopied: () -> Void

    /// Two 320pt columns and the gap between them.
    private static let twoColumnsMin: CGFloat = 664

    private enum Kind: Hashable { case connection, about, health, details, maintenance }

    @State private var width: CGFloat = 0

    var body: some View {
        // Two to a row only when each column gets its 320pt.
        grid(sections, perRow: width >= Self.twoColumnsMin ? 2 : 1)
            .frame(maxWidth: .infinity, alignment: .leading)
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = $0 }
    }

    private var sections: [Kind] {
        var kinds: [Kind] = [.connection]
        guard let details = state.details else { return kinds }
        kinds.append(.about)
        if state.showAdmin, let admin = details.admin {
            kinds.append(.health)
            if DetailsSection.hasRows(admin) { kinds.append(.details) }
            kinds.append(.maintenance)
        }
        return kinds
    }

    private func grid(_ kinds: [Kind], perRow: Int) -> some View {
        let rows = stride(from: 0, to: kinds.count, by: perRow).map { Array(kinds[$0..<min($0 + perRow, kinds.count)]) }
        return VStack(alignment: .leading, spacing: 24) {
            ForEach(rows, id: \.self) { row in
                HStack(alignment: .top, spacing: 24) {
                    ForEach(row, id: \.self) { kind in
                        section(kind).frame(maxWidth: .infinity, alignment: .topLeading)
                    }
                    if row.count < perRow { Color.clear.frame(maxWidth: .infinity, maxHeight: 0) }
                }
            }
        }
    }

    @ViewBuilder
    private func section(_ kind: Kind) -> some View {
        switch kind {
        case .connection:
            ConnectionSection(state: state, onCopied: onCopied)
        case .about:
            if let details = state.details { AboutSection(state: state, details: details) }
        case .health:
            if let details = state.details, let admin = details.admin {
                HealthSection(state: state, details: details, admin: admin, onEvent: onEvent)
            }
        case .details:
            if let admin = state.details?.admin { DetailsSection(admin: admin) }
        case .maintenance:
            if let admin = state.details?.admin { MaintenanceSection(state: state, admin: admin) }
        }
    }
}

// MARK: - Hero

private struct ServerHero: View {
    let state: ServerDetailsState
    let onEvent: (ServerDetailsIntent) -> Void
    let onSwitchServer: () -> Void

    var body: some View {
        let accent = accentColor
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 16) {
                Image(systemName: "server.rack")
                    .font(.system(size: 26))
                    .foregroundStyle(accent)
                    .frame(width: 56, height: 56)
                    .background(SimmerlyColor.background, in: RoundedRectangle(cornerRadius: 16))
                    .shadow(color: .black.opacity(0.08), radius: 2, y: 1)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text(state.host)
                        .font(SimmerlyFont.headlineSmall)
                        .foregroundStyle(SimmerlyColor.onSurface)
                        .lineLimit(1)
                        .truncationMode(.middle)
                    StatusChip(state: state, color: accent)
                }
            }
            if state.isUnreachable {
                Text("Mealie didn’t answer at \(state.address). Check that the server is running, and that this device is on the right network or VPN.")
                    .font(SimmerlyFont.bodyMedium)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                HStack(spacing: 8) {
                    Button {
                        onEvent(ServerDetailsIntent.RetryClicked.shared)
                    } label: {
                        HStack(spacing: 8) {
                            if state.retrying {
                                ProgressView().controlSize(.small).tint(SimmerlyColor.onPrimary)
                            } else {
                                Image(systemName: "arrow.clockwise")
                            }
                            Text(state.retrying ? String(localized: "Trying…") : String(localized: "Try again"))
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
                    .tint(SimmerlyColor.primary)
                    .disabled(state.retrying)
                    Button("Switch server", action: onSwitchServer)
                        .buttonStyle(.bordered)
                        .buttonBorderShape(.capsule)
                        .tint(SimmerlyColor.primary)
                }
                .font(SimmerlyFont.labelLarge)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(background, in: RoundedRectangle(cornerRadius: 20))
    }

    private var accentColor: Color {
        switch state.connection.sealedType() {
        case .unreachable: SimmerlyColor.error
        case .offline, .checking: SimmerlyColor.onSurfaceVariant
        case .connected: SignInColor.sage
        }
    }

    private var background: AnyShapeStyle {
        switch state.connection.sealedType() {
        case .unreachable: AnyShapeStyle(SimmerlyColor.errorContainer)
        case .offline, .checking: AnyShapeStyle(SimmerlyColor.surfaceContainerHigh)
        case .connected:
            AnyShapeStyle(LinearGradient(
                colors: [SimmerlyColor.tertiaryContainer.opacity(0.55), SimmerlyColor.tertiaryContainer.opacity(0.2), SimmerlyColor.surface],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            ))
        }
    }
}

private struct StatusChip: View {
    let state: ServerDetailsState
    let color: Color

    var body: some View {
        let (icon, text) = content
        HStack(spacing: 4) {
            Image(systemName: icon).font(.system(size: 13, weight: .semibold))
            Text(text).font(SimmerlyFont.labelMedium.weight(.semibold))
        }
        .foregroundStyle(color)
        .padding(.leading, 6)
        .padding(.trailing, 10)
        .frame(height: 24)
        .background(SimmerlyColor.background, in: Capsule())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.updatesFrequently)
    }

    private var content: (String, String) {
        switch state.connection.sealedType() {
        case .checking:
            return ("arrow.triangle.2.circlepath", String(localized: "Checking…"))
        case .connected:
            if let version = state.details?.version {
                return ("checkmark.icloud", String(localized: "Connected · Mealie v\(trimV(version))"))
            }
            return ("checkmark.icloud", String(localized: "Connected"))
        case .offline:
            if let synced = state.lastSyncedAt {
                return ("icloud.slash", String(localized: "Offline · last synced \(ProfileTime.clock(synced.date))"))
            }
            return ("icloud.slash", String(localized: "Offline"))
        case .unreachable(let box):
            if state.retrying { return ("exclamationmark.circle.fill", String(localized: "Trying again…")) }
            if let reason = Self.label(box.value.reason) {
                return ("exclamationmark.circle.fill", String(localized: "Not responding · \(reason)"))
            }
            return ("exclamationmark.circle.fill", String(localized: "Not responding"))
        }
    }

    private static func label(_ reason: UnreachableReason) -> String? {
        switch reason {
        case .ServerError: String(localized: "Server error")
        case .TimedOut: String(localized: "Timed out")
        case .NotFound: String(localized: "Address not found")
        default: nil
        }
    }
}

private struct ServerUpdateBanner: View {
    let latest: String
    let current: String
    let onDismiss: () -> Void
    let onWhatsNew: () -> Void

    var body: some View {
        VStack(spacing: 12) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "arrow.down.app")
                    .font(.system(size: 20))
                    .foregroundStyle(SimmerlyColor.error)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Mealie v\(latest) is out")
                        .font(SimmerlyFont.titleMedium)
                        .foregroundStyle(SimmerlyColor.onPrimaryContainer)
                        .accessibilityAddTraits(.isHeader)
                    Text("You’re on v\(trimV(current)). Updates happen where you host Mealie, for example by pulling the new Docker image. Simmerly keeps working in the meantime.")
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            HStack(spacing: 8) {
                Spacer()
                Button("Not now", action: onDismiss)
                    .buttonStyle(.borderless)
                    .foregroundStyle(SimmerlyColor.error)
                Button(action: onWhatsNew) { Label("What’s new", systemImage: "arrow.up.right.square") }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
                    .tint(SimmerlyColor.primaryContainer)
                    .foregroundStyle(SimmerlyColor.onPrimaryContainer)
            }
            .font(SimmerlyFont.labelLarge)
        }
        .padding(16)
        .background(SimmerlyColor.primaryContainer.opacity(0.45), in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(SimmerlyColor.primaryContainer, lineWidth: 1))
    }
}

// MARK: - Sections

private struct ConnectionSection: View {
    let state: ServerDetailsState
    let onCopied: () -> Void

    var body: some View {
        SettingsSection(heading: String(localized: "Connection")) {
            SettingsCard {
                DetailRow(icon: "link", label: String(localized: "Address"), value: state.address) {
                    Button {
                        UIPasteboard.general.string = state.address
                        onCopied()
                    } label: {
                        Image(systemName: "doc.on.doc")
                            .font(.system(size: 17))
                            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(String(localized: "Copy Address"))
                }
                RowDivider()
                DetailRow(icon: "person.crop.circle", label: String(localized: "Signed in as"), value: state.accountName, note: signedInNote)
                RowDivider()
                DetailRow(icon: "arrow.triangle.2.circlepath", label: String(localized: "Last synced"), value: lastSynced)
            }
        }
    }

    private var signedInNote: String? {
        let method: String?
        switch state.loginMethod {
        case .Password: method = String(localized: "signed in with password")
        case .Sso:
            if let sso = state.details?.ssoName {
                method = String(localized: "signed in with \(sso)")
            } else {
                method = String(localized: "signed in with single sign-on")
            }
        case .ApiToken: method = String(localized: "signed in with an API token")
        // Signed in before the app kept track of how.
        default: method = nil
        }
        if state.isAdmin, let method { return String(localized: "Admin · \(method)") }
        if state.isAdmin { return String(localized: "Admin") }
        return method.map { $0.prefix(1).uppercased() + $0.dropFirst() }
    }

    private var lastSynced: String {
        guard let at = state.lastSyncedAt?.date else { return String(localized: "Not yet") }
        if case .connected = state.connection.sealedType(), Date().timeIntervalSince(at) < 60 {
            return String(localized: "Just now")
        }
        let moment = ProfileTime.moment(at)
        return moment.prefix(1).uppercased() + moment.dropFirst()
    }
}

private struct AboutSection: View {
    let state: ServerDetailsState
    let details: ServerDetails

    var body: some View {
        let admin = state.showAdmin ? details.admin : nil
        SettingsSection(heading: String(localized: "About this server")) {
            SettingsCard {
                DetailRow(
                    icon: "shippingbox",
                    label: String(localized: "Mealie version"),
                    value: "v\(trimV(details.version))",
                    note: admin.map { $0.updateAvailable
                        ? String(localized: "v\(trimV($0.latestVersion ?? "")) is available")
                        : String(localized: "Up to date") },
                    noteColor: admin.map { $0.updateAvailable ? SimmerlyColor.error : SignInColor.sage }
                )
                RowDivider()
                DetailRow(icon: "person.badge.key", label: String(localized: "Ways to sign in"), value: signInWays)
                RowDivider()
                DetailRow(
                    icon: "person.badge.plus",
                    label: String(localized: "New accounts"),
                    value: details.allowSignup ? String(localized: "Anyone can sign up") : String(localized: "Invite only"),
                    note: details.allowSignup
                        ? String(localized: "Anyone who can reach this server can make an account")
                        : String(localized: "Sign-ups are off on this server")
                )
                if let hours = details.tokenHours {
                    RowDivider()
                    DetailRow(
                        icon: "timer",
                        label: String(localized: "Stay signed in"),
                        value: hours == 1 ? String(localized: "1 hour") : String(localized: "\(Int(hours)) hours"),
                        note: state.loginMethod == .ApiToken
                            ? String(localized: "API tokens don’t expire this way")
                            : String(localized: "Simmerly renews it while you use the app")
                    )
                }
            }
        }
    }

    private var signInWays: String {
        switch (details.passwordLogin, details.ssoName) {
        case (true, let sso?): String(localized: "Password and \(sso)")
        case (true, nil): String(localized: "Password")
        case (false, let sso?): sso
        case (false, nil): String(localized: "API tokens only")
        }
    }
}

private struct HealthSection: View {
    let state: ServerDetailsState
    let details: ServerDetails
    let admin: AdminDetails
    let onEvent: (ServerDetailsIntent) -> Void

    var body: some View {
        SettingsSection(heading: String(localized: "Server health"), footnote: String(localized: "Checked by Mealie when you open this screen.")) {
            SettingsCard {
                if admin.updateAvailable {
                    HealthRow(
                        ok: false,
                        label: String(localized: "Version"),
                        value: String(localized: "Update available"),
                        note: String(localized: "v\(trimV(admin.latestVersion ?? "")) is out. You are on v\(trimV(details.version)).")
                    )
                } else {
                    HealthRow(ok: true, label: String(localized: "Version"), value: String(localized: "Up to date"))
                }
                RowDivider()
                HealthRow(
                    ok: admin.emailReady,
                    label: String(localized: "Email"),
                    value: admin.emailReady ? String(localized: "Ready") : String(localized: "Not set up"),
                    note: admin.emailReady ? nil : String(localized: "Mealie can’t email invites or password resets.")
                ) {
                    if admin.emailReady {
                        Button("Send test") { onEvent(ServerDetailsIntent.SendTestClicked.shared) }
                            .buttonStyle(.bordered)
                            .buttonBorderShape(.capsule)
                            .tint(SimmerlyColor.onSurface)
                            .font(SimmerlyFont.labelLarge)
                            .disabled(!state.canSendTestEmail)
                            .padding(.trailing, 8)
                    }
                }
                RowDivider()
                HealthRow(
                    ok: admin.baseUrlSet,
                    label: String(localized: "Base URL"),
                    value: admin.baseUrlSet ? String(localized: "Set") : String(localized: "Not set"),
                    note: admin.baseUrlSet ? nil : String(localized: "Invite and password-reset links may point to the wrong address. Set BASE_URL where you host Mealie.")
                )
                if let ready = admin.ssoReady {
                    RowDivider()
                    HealthRow(
                        ok: ready,
                        label: String(localized: "Single sign-on"),
                        value: ready
                            ? (details.ssoName.map { String(localized: "\($0) is ready") } ?? String(localized: "Ready"))
                            : String(localized: "Not ready"),
                        note: ready ? nil : String(localized: "Check the OIDC settings where you host Mealie.")
                    )
                }
            }
        }
    }
}

private struct DetailsSection: View {
    let admin: AdminDetails

    static func hasRows(_ admin: AdminDetails) -> Bool {
        admin.people != nil || admin.households != nil || admin.groups != nil || admin.database != nil
            || admin.defaultGroup != nil || admin.defaultHousehold != nil || admin.buildId != nil || admin.scraperVersion != nil
    }

    var body: some View {
        let rows = self.rows
        SettingsSection(heading: String(localized: "Details")) {
            SettingsCard {
                ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
                    if index > 0 { RowDivider() }
                    DetailRow(icon: row.icon, label: row.label, value: row.value, note: row.note)
                }
            }
        }
    }

    private struct Row {
        let icon: String
        let label: String
        let value: String
        var note: String? = nil
    }

    private var rows: [Row] {
        var rows: [Row] = []
        let people = [
            admin.people.map { $0 == 1 ? String(localized: "1 person") : String(localized: "\(Int($0)) people") },
            admin.households.map { $0 == 1 ? String(localized: "1 household") : String(localized: "\(Int($0)) households") },
            admin.groups.map { $0 == 1 ? String(localized: "1 group") : String(localized: "\(Int($0)) groups") },
        ].compactMap { $0 }.joined(separator: " · ")
        if !people.isEmpty { rows.append(Row(icon: "person.2", label: String(localized: "People"), value: people)) }
        if let db = admin.database {
            rows.append(Row(icon: "cylinder.split.1x2", label: String(localized: "Database"), value: Self.databaseName(db)))
        }
        let joins = [admin.defaultGroup, admin.defaultHousehold].compactMap { $0 }.joined(separator: " · ")
        if !joins.isEmpty {
            rows.append(Row(icon: "house", label: String(localized: "New people join"), value: joins, note: String(localized: "Default group and household")))
        }
        let build: String?
        switch (admin.buildId.map { String($0.prefix(7)) }, admin.scraperVersion) {
        case (let id?, let scraper?): build = String(localized: "\(id) · scraper \(scraper)")
        case (let id?, nil): build = id
        case (nil, let scraper?): build = scraper
        case (nil, nil): build = nil
        }
        if let build { rows.append(Row(icon: "hammer", label: String(localized: "Build"), value: build)) }
        return rows
    }

    private static func databaseName(_ raw: String) -> String {
        switch raw.lowercased() {
        case "postgres", "postgresql": "PostgreSQL"
        case "sqlite": "SQLite"
        default: raw
        }
    }
}

private struct MaintenanceSection: View {
    let state: ServerDetailsState
    let admin: AdminDetails

    var body: some View {
        let enabled = state.maintenanceEnabled
        SettingsSection(heading: String(localized: "Maintenance")) {
            SettingsCard {
                ServerPageLink(page: .storage, icon: "internaldrive", title: String(localized: "Storage and cleanup"), subtitle: storage, enabled: enabled)
                RowDivider()
                ServerPageLink(page: .backups, icon: "clock.arrow.circlepath", title: String(localized: "Backups"), subtitle: backups, enabled: enabled)
            }
        }
    }

    private var storage: String? {
        let parts = [
            admin.storageUsed.map { String(localized: "\($0) used") },
            admin.unusedImages.map { $0 == 1 ? String(localized: "1 unused image") : String(localized: "\(Int($0)) unused images") },
        ].compactMap { $0 }
        return parts.isEmpty ? nil : parts.joined(separator: " · ")
    }

    private var backups: String? {
        guard let count = admin.backupCount else { return nil }
        if count == 0 { return String(localized: "No backups yet") }
        var parts = [count == 1 ? String(localized: "1 backup") : String(localized: "\(Int(count)) backups")]
        if let newest = admin.newestBackup {
            parts.append(String(localized: "newest \(formatBackupTime(newest))"))
        }
        return parts.joined(separator: " · ")
    }
}

/// Server details' pages, pushed on the stack the details are on.
enum ServerPage: Hashable {
    case storage, backups
}

/// A Maintenance row that pushes its page.
private struct ServerPageLink: View {
    let page: ServerPage
    let icon: String
    let title: String
    let subtitle: String?
    let enabled: Bool

    var body: some View {
        NavigationLink {
            ServerPageScreen(page: page)
        } label: {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.system(size: 20))
                    .frame(width: 24)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title)
                        .font(SimmerlyFont.bodyLarge.weight(.medium))
                        .foregroundStyle(SimmerlyColor.onSurface)
                    if let subtitle {
                        Text(subtitle)
                            .font(SimmerlyFont.bodySmall)
                            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(SimmerlyColor.outline)
            }
            .padding(.leading, 16)
            .padding(.trailing, 14)
            .padding(.vertical, 8)
            .frame(minHeight: 64)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.45)
    }
}

/// Storage and Backups. Not built on iOS yet.
struct ServerPageScreen: View {
    let page: ServerPage

    var body: some View {
        ComingSoonView()
            .navigationTitle(page == .storage ? String(localized: "Storage and cleanup") : String(localized: "Backups"))
            .navigationBarTitleDisplayMode(.inline)
    }
}

/// "Dec 14, 3:00 AM", in the server's own time: Mealie gives no zone.
func formatBackupTime(_ at: LocalDateTime) -> String {
    var parts = DateComponents()
    parts.year = Int(at.year)
    parts.month = Int(at.monthNumber)
    parts.day = Int(at.day)
    parts.hour = Int(at.hour)
    parts.minute = Int(at.minute)
    guard let date = Calendar.current.date(from: parts) else { return "" }
    return date.formatted(.dateTime.month(.abbreviated).day().hour().minute())
}

// MARK: - Rows

/// A labelled value: small label over the value, an optional note under it. Read-only.
private struct DetailRow<Trailing: View>: View {
    let icon: String
    let label: String
    let value: String
    var note: String? = nil
    var iconTint: Color = SimmerlyColor.onSurfaceVariant
    var noteColor: Color? = nil
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: icon)
                .font(.system(size: 20))
                .frame(width: 24)
                .foregroundStyle(iconTint)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text(label)
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                Text(value)
                    .font(SimmerlyFont.bodyLarge.weight(.medium))
                    .foregroundStyle(SimmerlyColor.onSurface)
                if let note {
                    Text(note)
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(noteColor ?? SimmerlyColor.onSurfaceVariant)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            trailing()
        }
        .padding(.leading, 16)
        .padding(.trailing, 8)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
    }
}

extension DetailRow where Trailing == EmptyView {
    init(icon: String, label: String, value: String, note: String? = nil, iconTint: Color = SimmerlyColor.onSurfaceVariant, noteColor: Color? = nil) {
        self.init(icon: icon, label: label, value: value, note: note, iconTint: iconTint, noteColor: noteColor, trailing: { EmptyView() })
    }
}

/// A health check: a green tick when fine, a warning otherwise.
private struct HealthRow<Trailing: View>: View {
    let ok: Bool
    let label: String
    let value: String
    var note: String? = nil
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        DetailRow(
            icon: ok ? "checkmark.circle.fill" : "exclamationmark.triangle.fill",
            label: label,
            value: value,
            note: note,
            iconTint: ok ? SignInColor.sage : SimmerlyColor.error,
            trailing: trailing
        )
    }
}

extension HealthRow where Trailing == EmptyView {
    init(ok: Bool, label: String, value: String, note: String? = nil) {
        self.init(ok: ok, label: label, value: value, note: note, trailing: { EmptyView() })
    }
}

// MARK: - Email test

private struct EmailTestSheet: View {
    let test: EmailTest
    let onEvent: (ServerDetailsIntent) -> Void
    @FocusState private var focused: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Send a test email")
                        .font(SimmerlyFont.titleLarge)
                        .foregroundStyle(SimmerlyColor.onSurface)
                    Text("Mealie sends it with the email settings on the server, the same way it sends invites and password resets.")
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
                VStack(alignment: .leading, spacing: 4) {
                    Text("Send to")
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(focused ? SimmerlyColor.primary : SimmerlyColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                    TextField(
                        String(localized: "Send to"),
                        text: Binding(get: { test.to }, set: { onEvent(ServerDetailsIntent.EmailChanged(to: $0)) })
                    )
                    .keyboardType(.emailAddress)
                    .textContentType(.emailAddress)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.send)
                    .onSubmit { onEvent(ServerDetailsIntent.EmailSendClicked.shared) }
                    .focused($focused)
                    .disabled(test.sending)
                    .padding(.horizontal, 16)
                    .frame(minHeight: 56)
                    .overlay(
                        RoundedRectangle(cornerRadius: 4)
                            .strokeBorder(focused ? SimmerlyColor.primary : SimmerlyColor.outline, lineWidth: focused ? 2 : 1)
                    )
                }
                if let failure = test.failure {
                    EmailFailure(failure: failure)
                }
                HStack(spacing: 8) {
                    Spacer()
                    Button("Cancel") { onEvent(ServerDetailsIntent.EmailDismissed.shared) }
                        .disabled(test.sending)
                    Button {
                        onEvent(ServerDetailsIntent.EmailSendClicked.shared)
                    } label: {
                        HStack(spacing: 8) {
                            if test.sending { ProgressView().controlSize(.small).tint(SimmerlyColor.onPrimary) }
                            Text(sendLabel)
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
                    .tint(SimmerlyColor.primary)
                    .disabled(test.sending || test.to.trimmingCharacters(in: .whitespaces).isEmpty)
                }
                .font(SimmerlyFont.labelLarge)
            }
            .padding(24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollDismissesKeyboard(.interactively)
        .background(SimmerlyColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationSizing(.form)
        .interactiveDismissDisabled(test.sending)
    }

    private var sendLabel: String {
        if test.sending { return String(localized: "Sending…") }
        if test.failure != nil { return String(localized: "Try again") }
        return String(localized: "Send")
    }
}

private struct EmailFailure: View {
    let failure: EmailTestFailure

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "exclamationmark.circle.fill")
                .font(.system(size: 18))
                .foregroundStyle(SimmerlyColor.error)
                .padding(.top, 2)
            VStack(alignment: .leading, spacing: 2) {
                switch failure.sealedType() {
                case .rejected(let box):
                    Text("Mealie couldn’t send it")
                        .font(SimmerlyFont.bodyMedium.weight(.semibold))
                        .foregroundStyle(SimmerlyColor.error)
                    if let message = box.value.message {
                        Text(message).font(SimmerlyFont.bodySmall).foregroundStyle(SimmerlyColor.error)
                    }
                    Text("Check the SMTP settings where you host Mealie, then try again.")
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                case .network:
                    Text("Simmerly couldn’t reach Mealie. Check your connection, then try again.")
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(SimmerlyColor.error)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(SimmerlyColor.errorContainer.opacity(0.5), in: RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .combine)
    }
}
