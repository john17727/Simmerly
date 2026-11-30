import SwiftUI
import Shared

private let disabledOpacity = 0.45

// MARK: - Cards and rows

/// A card of rows with hairline dividers, as the design groups them.
struct SettingsCard<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        VStack(spacing: 0) { content }
            .frame(maxWidth: .infinity)
            .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
            .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

private struct RowDivider: View {
    var body: some View {
        Rectangle().fill(SimmerlyColor.outlineVariant).frame(height: 1)
    }
}

/// One section's rows in a card; the update banner leads the Server section.
struct SectionBody: View {
    let section: ProfileSection
    let rows: [ProfileRow]
    let state: ProfileState
    let onIntent: (ProfileIntent) -> Void
    let onWhatsNew: () -> Void

    var body: some View {
        VStack(spacing: 12) {
            if section == .server && state.showUpdate {
                UpdateBanner(
                    latest: trimmedVersion(state.server?.latestVersion),
                    current: trimmedVersion(state.server?.version),
                    onDismiss: { onIntent(ProfileIntentOnUpdateDismissed.shared) },
                    onWhatsNew: onWhatsNew
                )
            }
            if state.status == .loading && state.account == nil && (section == .household || section == .group) {
                SettingsRowsSkeleton(count: min(rows.count, 4))
            } else {
                SettingsRows(rows: rows, state: state, onIntent: onIntent)
            }
        }
    }
}

struct SettingsRows: View {
    let rows: [ProfileRow]
    let state: ProfileState
    let onIntent: (ProfileIntent) -> Void

    var body: some View {
        SettingsCard {
            ForEach(Array(rows.enumerated()), id: \.element) { index, row in
                if index > 0 { RowDivider() }
                if row.isSwitch {
                    SwitchRow(
                        icon: row.icon,
                        title: row.title(state),
                        subtitle: row.subtitle(state),
                        isOn: Binding(
                            get: { isOn(row) },
                            set: { onIntent(ProfileIntentOnSettingToggled(row: row, value: $0)) }
                        )
                    )
                } else {
                    LinkRow(
                        icon: row.icon,
                        title: row.title(state),
                        subtitle: row.subtitle(state),
                        value: row.value,
                        badge: row == .serverStatus && state.showUpdate
                            ? trimmedVersion(state.server?.latestVersion) : nil,
                        trailing: row.webPath != nil ? "arrow.up.right.square" : (row == .signOut ? nil : "chevron.right"),
                        danger: row == .signOut,
                        // Household and group rows need the server, so they dim while offline.
                        enabled: !row.needsServer || state.isOnline,
                        action: { onIntent(ProfileIntentOnRowClicked(row: row)) }
                    )
                }
            }
        }
    }

    private func isOn(_ row: ProfileRow) -> Bool {
        switch row {
        case .keepScreenOn: return state.settings.keepScreenOn
        case .checkedToBottom: return state.settings.checkedToBottom
        case .wifiOnlyPhotos: return state.settings.wifiOnlyPhotos
        case .haptics: return state.settings.haptics
        default: return false
        }
    }
}

struct LinkRow: View {
    let icon: String
    let title: String
    let subtitle: String?
    var value: String? = nil
    var badge: String? = nil
    var trailing: String? = "chevron.right"
    var danger = false
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.system(size: 20))
                    .frame(width: 24)
                    .foregroundStyle(danger ? SimmerlyColor.error : SimmerlyColor.onSurfaceVariant)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title)
                        .font(SimmerlyFont.bodyLarge.weight(.medium))
                        .foregroundStyle(danger ? SimmerlyColor.error : SimmerlyColor.onSurface)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(SimmerlyFont.bodySmall)
                            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if let badge { UpdateBadge(text: badge) }
                if let value {
                    Text(value)
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
                if let trailing {
                    Image(systemName: trailing)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(SimmerlyColor.outline)
                }
            }
            .padding(.leading, 16)
            .padding(.trailing, 14)
            .padding(.vertical, 8)
            .frame(minHeight: 64)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : disabledOpacity)
    }
}

struct SwitchRow: View {
    let icon: String
    let title: String
    let subtitle: String?
    @Binding var isOn: Bool
    var enabled = true

    var body: some View {
        Toggle(isOn: $isOn) {
            HStack(spacing: 16) {
                Image(systemName: icon)
                    .font(.system(size: 20))
                    .frame(width: 24)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title)
                        .font(SimmerlyFont.bodyLarge.weight(.medium))
                        .foregroundStyle(SimmerlyColor.onSurface)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(SimmerlyFont.bodySmall)
                            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    }
                }
            }
        }
        .tint(SimmerlyColor.primary)
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
        .disabled(!enabled)
        .opacity(enabled ? 1 : disabledOpacity)
    }
}

struct UpdateBadge: View {
    let text: String

    var body: some View {
        HStack(spacing: 2) {
            Image(systemName: "arrow.up").font(.system(size: 11, weight: .bold))
            Text(String(localized: "v\(text)")).font(SimmerlyFont.labelMedium.weight(.semibold))
        }
        .padding(.horizontal, 8)
        .frame(height: 24)
        .foregroundStyle(SimmerlyColor.onPrimaryContainer)
        .background(SimmerlyColor.primaryContainer, in: Capsule())
    }
}

func trimmedVersion(_ version: String?) -> String {
    guard let version else { return "" }
    return version.hasPrefix("v") ? String(version.dropFirst()) : version
}

// MARK: - Account

struct ProfileAvatar: View {
    let account: ProfileAccount
    var size: CGFloat = 80

    var body: some View {
        RemoteImage(
            url: account.image,
            targetSize: CGSize(width: size, height: size),
            placeholder: { initials },
            failure: { initials }
        )
        .frame(width: size, height: size)
        .clipShape(Circle())
    }

    private var initials: some View {
        ZStack {
            SimmerlyColor.tertiaryContainer
            Text(account.initials)
                .font(size >= 64 ? SimmerlyFont.headlineSmall : SimmerlyFont.titleMedium)
                .foregroundStyle(SimmerlyColor.onTertiaryContainer)
        }
    }
}

/// The avatar, then the username (with Admin) and the household chip. The name is the screen title.
struct AccountHeader: View {
    let account: ProfileAccount

    var body: some View {
        HStack(spacing: 16) {
            ProfileAvatar(account: account, size: 80)
            VStack(alignment: .leading, spacing: 2) {
                Text(account.isAdmin ? "\(account.handle) · \(String(localized: "Admin"))" : account.handle)
                    .font(SimmerlyFont.bodyMedium)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    .lineLimit(1)
                if !account.householdName.isEmpty {
                    HStack(spacing: 4) {
                        Image(systemName: ProfileSection.household.icon).font(.system(size: 12))
                        Text(account.householdName).font(SimmerlyFont.labelMedium)
                    }
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .foregroundStyle(SimmerlyColor.onTertiaryContainer)
                    .background(SimmerlyColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
                    .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(SimmerlyColor.tertiary, lineWidth: 1))
                    .padding(.top, 4)
                }
            }
            Spacer(minLength: 0)
        }
    }
}

/// Edit profile, and Invite someone for users who may invite. Dimmed and inert while offline.
struct AccountActions: View {
    let showInvite: Bool
    let enabled: Bool
    let onEdit: () -> Void
    let onInvite: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Button(action: onEdit) {
                Label("Edit profile", systemImage: "pencil").frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            if showInvite {
                Button(action: onInvite) {
                    Label("Invite someone", systemImage: "person.badge.plus").frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
            }
        }
        .buttonBorderShape(.capsule)
        .controlSize(.regular)
        .lineLimit(1)
        .disabled(!enabled)
        .opacity(enabled ? 1 : disabledOpacity)
    }
}

struct StatTiles: View {
    let stats: ProfileStats

    var body: some View {
        HStack(spacing: 8) {
            tile("book", Int(stats.recipes), String(localized: "Recipes"))
            tile("square.grid.2x2", Int(stats.categories), String(localized: "Categories"))
            tile("tag", Int(stats.tags), String(localized: "Tags"))
            tile("wrench.and.screwdriver", Int(stats.tools), String(localized: "Tools"))
        }
    }

    private func tile(_ icon: String, _ count: Int, _ label: String) -> some View {
        VStack(spacing: 2) {
            Image(systemName: icon).font(.system(size: 18)).foregroundStyle(SimmerlyColor.primary)
            Text("\(count)").font(SimmerlyFont.titleMedium)
            Text(label)
                .font(SimmerlyFont.labelMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .padding(.horizontal, 4)
        .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
    }
}

// MARK: - Banners and states

struct OfflineBanner: View {
    let syncedAt: String?
    let onRetry: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "icloud.slash")
                .font(.system(size: 18))
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .padding(.top, 2)
            VStack(alignment: .leading, spacing: 2) {
                Text("You’re offline").font(SimmerlyFont.bodyMedium.weight(.semibold))
                Text(body(syncedAt))
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Button("Retry", action: onRetry).buttonStyle(.borderless)
        }
        .padding(.leading, 16)
        .padding(.vertical, 12)
        .padding(.trailing, 12)
        .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
    }

    private func body(_ syncedAt: String?) -> String {
        if let syncedAt {
            return String(localized: "Showing your profile from \(syncedAt). Device settings still work. Household and group settings come back when you reconnect.")
        }
        return String(localized: "Showing your saved profile. Device settings still work. Household and group settings come back when you reconnect.")
    }
}

struct ProfileErrorCard: View {
    let detail: String
    let onRetry: () -> Void

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "exclamationmark.circle.fill")
                .font(.system(size: 30))
                .foregroundStyle(SimmerlyColor.onErrorContainer)
                .frame(width: 64, height: 64)
                .background(SimmerlyColor.errorContainer, in: Circle())
            Text("Couldn’t load your profile").font(SimmerlyFont.titleLarge)
            Text("Your Mealie server didn’t respond. Device settings still work.")
                .font(SimmerlyFont.bodyMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
            Button(action: onRetry) { Label("Try again", systemImage: "arrow.clockwise") }
                .buttonStyle(.borderedProminent)
                .buttonBorderShape(.capsule)
            Text(detail).font(SimmerlyFont.labelMedium).foregroundStyle(SimmerlyColor.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.vertical, 24)
        .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
    }
}

struct UpdateBanner: View {
    let latest: String
    let current: String
    let onDismiss: () -> Void
    let onWhatsNew: () -> Void

    var body: some View {
        VStack(spacing: 12) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "arrow.up.circle")
                    .font(.system(size: 20))
                    .foregroundStyle(SimmerlyColor.onPrimaryContainer)
                    .frame(width: 40, height: 40)
                    .background(SimmerlyColor.primaryContainer, in: Circle())
                VStack(alignment: .leading, spacing: 4) {
                    Text("Mealie v\(latest) is available")
                        .font(SimmerlyFont.titleMedium)
                        .foregroundStyle(SimmerlyColor.onPrimaryContainer)
                    Text("Your server is on v\(current). Updates happen where you host Mealie, for example by pulling the new Docker image. Simmerly keeps working in the meantime.")
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            HStack(spacing: 8) {
                Spacer()
                Button("Not now", action: onDismiss).buttonStyle(.borderless)
                Button(action: onWhatsNew) { Label("What’s new", systemImage: "arrow.up.right.square") }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
            }
        }
        .padding(16)
        .background(SimmerlyColor.primaryContainer.opacity(0.4), in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.primaryContainer, lineWidth: 1))
    }
}

private struct SkeletonBlock<S: Shape>: View {
    let shape: S
    var width: CGFloat? = nil
    var height: CGFloat

    var body: some View {
        ShimmerFill().frame(width: width, height: height).clipShape(shape)
    }
}

/// Placeholder for the account header and stat tiles while the first load runs.
struct ProfileHeaderSkeleton: View {
    var body: some View {
        VStack(spacing: 16) {
            HStack(spacing: 16) {
                SkeletonBlock(shape: Circle(), width: 80, height: 80)
                VStack(alignment: .leading, spacing: 10) {
                    SkeletonBlock(shape: RoundedRectangle(cornerRadius: 6), width: 160, height: 22)
                    SkeletonBlock(shape: RoundedRectangle(cornerRadius: 4), width: 100, height: 14)
                    SkeletonBlock(shape: RoundedRectangle(cornerRadius: 8), width: 130, height: 24)
                }
                Spacer(minLength: 0)
            }
            HStack(spacing: 8) {
                SkeletonBlock(shape: Capsule(), height: 40)
                SkeletonBlock(shape: Capsule(), height: 40)
            }
            HStack(spacing: 8) {
                ForEach(0..<4, id: \.self) { _ in
                    SkeletonBlock(shape: RoundedRectangle(cornerRadius: 12), height: 92)
                }
            }
        }
    }
}

/// Placeholder rows for the server-backed groups while the first load runs.
struct SettingsRowsSkeleton: View {
    let count: Int
    private let widths: [CGFloat] = [180, 130, 200, 150, 110]

    var body: some View {
        SettingsCard {
            ForEach(0..<count, id: \.self) { index in
                if index > 0 { RowDivider() }
                HStack(spacing: 16) {
                    SkeletonBlock(shape: RoundedRectangle(cornerRadius: 6), width: 24, height: 24)
                    VStack(alignment: .leading, spacing: 8) {
                        SkeletonBlock(shape: RoundedRectangle(cornerRadius: 4), width: widths[index % widths.count], height: 14)
                        SkeletonBlock(shape: RoundedRectangle(cornerRadius: 4), width: 120, height: 10)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 16)
                .frame(minHeight: 64)
            }
        }
    }
}

// MARK: - Section headers

/// A section's title with its icon and one-line description, above its rows.
struct SectionHeader: View {
    let section: ProfileSection
    let state: ProfileState
    /// The iPad detail pane draws it larger, with the icon in a tile.
    var prominent = false

    var body: some View {
        if prominent {
            HStack(spacing: 16) {
                Image(systemName: section.icon)
                    .font(.system(size: 22))
                    .foregroundStyle(SimmerlyColor.onPrimaryContainer)
                    .frame(width: 48, height: 48)
                    .background(SimmerlyColor.primaryContainer, in: RoundedRectangle(cornerRadius: 14))
                VStack(alignment: .leading, spacing: 2) {
                    Text(section.title).font(SimmerlyFont.headlineMedium)
                    Text(section.subtitle(state))
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
            }
        } else {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Image(systemName: section.icon).font(.system(size: 14))
                    Text(section.title).font(SimmerlyFont.titleSmall)
                }
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                Text(section.subtitle(state))
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
        }
    }
}

/// A row in the iPad section list: icon tile, title, one-line summary.
struct SectionListItem: View {
    let section: ProfileSection
    let state: ProfileState
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: section.icon)
                    .font(.system(size: 18))
                    .foregroundStyle(selected ? SimmerlyColor.onPrimaryContainer : SimmerlyColor.onSurfaceVariant)
                    .frame(width: 40, height: 40)
                    .background(
                        selected ? SimmerlyColor.primaryContainer : SimmerlyColor.surfaceContainer,
                        in: RoundedRectangle(cornerRadius: 12)
                    )
                VStack(alignment: .leading, spacing: 0) {
                    Text(section.title).font(SimmerlyFont.bodyLarge.weight(.semibold))
                    Text(section.summary(state))
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                        .lineLimit(1)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if section == .server && state.showUpdate {
                    UpdateBadge(text: trimmedVersion(state.server?.latestVersion))
                }
                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(SimmerlyColor.outline)
            }
            .foregroundStyle(SimmerlyColor.onSurface)
            .padding(.horizontal, 12)
            .frame(minHeight: 64)
            .background(
                selected ? SimmerlyColor.primaryContainer.opacity(0.45) : Color.clear,
                in: RoundedRectangle(cornerRadius: 12)
            )
            .overlay {
                if selected { RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.primaryContainer, lineWidth: 1) }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// The offline banner and account block, or their loading and error stand-ins.
struct ProfileTop: View {
    let state: ProfileState
    let onIntent: (ProfileIntent) -> Void

    var body: some View {
        VStack(spacing: 16) {
            if state.status == .offline {
                OfflineBanner(
                    syncedAt: state.server?.lastSyncedAt.map { ProfileTime.moment($0.date) },
                    onRetry: { onIntent(ProfileIntentOnRefresh.shared) }
                )
            }
            if state.status == .loading && state.account == nil {
                ProfileHeaderSkeleton()
            }
            if state.status == .error {
                ProfileErrorCard(
                    detail: [state.errorDetail, state.server?.host]
                        .compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · "),
                    onRetry: { onIntent(ProfileIntentOnRefresh.shared) }
                )
            }
            if let account = state.account, state.status != .error {
                AccountHeader(account: account)
                AccountActions(
                    showInvite: state.permissions.canInvite,
                    enabled: state.isOnline,
                    onEdit: { onIntent(ProfileIntentOnEditProfileClicked.shared) },
                    onInvite: { onIntent(ProfileIntentOnInviteClicked.shared) }
                )
                if let stats = state.stats { StatTiles(stats: stats) }
            }
        }
    }
}
