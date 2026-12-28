import SwiftUI
import Shared

/// Mealie's page for every user; moving and deleting people also live there.
private let mealieUsersPath = "/admin/manage/users"
private let disabledOpacity = 0.45

/// Who's in the household and what each person may do, plus moving or deleting people for admins.
/// Mirrors `MembersBody` and its overlays in profile/presentation/MembersScreen.kt. The member
/// sheet, move picker and delete confirmation are sheets on iPhone and form-sized sheets on iPad,
/// the counterparts of the phone sheets and pane dialogs.
struct MembersView: View {
    let state: MembersState
    let onEvent: (MembersIntent) -> Void
    let onInvite: () -> Void
    let onOpenWeb: (String) -> Void

    var body: some View {
        let householdName = state.householdName.isEmpty ? String(localized: "your household") : state.householdName
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                if state.isOffline {
                    SettingsNotice(
                        icon: "icloud.slash",
                        title: String(localized: "You’re offline"),
                        body: state.syncedAt.map {
                            String(localized: "Showing members from \(ProfileTime.moment($0.date)). Invites and permission changes need a connection.")
                        } ?? String(localized: "Showing saved members. Invites and permission changes need a connection.")
                    )
                }

                VStack(alignment: .leading, spacing: 8) {
                    header(householdName: householdName)
                    SettingsCard {
                        ForEach(Array(state.members.enumerated()), id: \.element.id) { index, member in
                            if index > 0 { RowDivider() }
                            MemberRow(
                                member: member,
                                isYou: member.id == state.meId,
                                editable: state.canEditPermissions,
                                action: { onEvent(MembersIntent.MemberClicked(id: member.id)) }
                            )
                        }
                    }
                    Text(state.canManageGroup
                         ? String(localized: "Tap someone to change what they can do.")
                         : String(localized: "Only group managers can change what people can do."))
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                }

                if state.canInvite, let latest = state.latestOpenInvite {
                    SettingsSection(heading: String(localized: "Open invites")) {
                        SettingsCard {
                            LinkRow(
                                icon: "link",
                                title: state.openInvites.count == 1
                                    ? String(localized: "1 invite link")
                                    : String(localized: "\(state.openInvites.count) invite links"),
                                subtitle: latest.usesLeft == 1
                                    ? String(localized: "1 use left · Tap to share it again")
                                    : String(localized: "\(Int(latest.usesLeft)) uses left · Tap to share it again"),
                                enabled: !state.isOffline,
                                action: onInvite
                            )
                        }
                    }
                }

                if state.isAdmin {
                    SettingsSection(heading: String(localized: "Admin")) {
                        SettingsCard {
                            LinkRow(
                                icon: "person.2.badge.gearshape",
                                title: String(localized: "Remove or move people"),
                                subtitle: String(localized: "Opens user management on the Mealie website"),
                                trailing: "arrow.up.right.square",
                                action: { onOpenWeb(mealieUsersPath) }
                            )
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Members")
        .navigationBarTitleDisplayMode(.large)
        .sheet(isPresented: Binding(
            get: { state.openMember != nil },
            set: { if !$0 { onEvent(MembersIntent.SheetDismissed.shared) } }
        )) {
            if let member = state.openMember {
                MemberSheet(state: state, member: member, onEvent: onEvent)
            }
        }
    }

    private func header(householdName: String) -> some View {
        HStack {
            let count = state.members.count == 1
                ? String(localized: "1 person")
                : String(localized: "\(state.members.count) people")
            Text("\(count) in \(householdName)")
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(maxWidth: .infinity, alignment: .leading)
            if state.canInvite {
                Button(action: onInvite) {
                    Label("Invite", systemImage: "person.badge.plus")
                        .font(OpenSimmerFont.labelLarge)
                }
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
                .tint(OpenSimmerColor.primary)
                .disabled(state.isOffline)
            }
        }
        .frame(minHeight: 40)
        .padding(.horizontal, 4)
    }
}

// MARK: - List

private struct MemberRow: View {
    let member: HouseholdMember
    let isYou: Bool
    let editable: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                MemberAvatar(member: member, isYou: isYou, size: 44)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(member.fullName)
                            .font(OpenSimmerFont.bodyLarge.weight(.medium))
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .lineLimit(1)
                        if isYou {
                            Text("(you)")
                                .font(OpenSimmerFont.bodySmall)
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        }
                        if member.admin { AdminBadge() }
                    }
                    if let summary = member.summary {
                        Text(summary)
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .lineLimit(1)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if editable {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(OpenSimmerColor.outline)
                }
            }
            .padding(.leading, 16)
            .padding(.trailing, 14)
            .padding(.vertical, 10)
            .frame(minHeight: 76)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!editable)
        .accessibilityLabel(editable ? String(localized: "\(member.fullName), change permissions") : member.fullName)
    }
}

private struct AdminBadge: View {
    var body: some View {
        Text("Admin")
            .font(OpenSimmerFont.labelSmall.weight(.semibold))
            .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(OpenSimmerColor.primaryContainer, in: RoundedRectangle(cornerRadius: 6))
    }
}

private struct MemberAvatar: View {
    let member: HouseholdMember
    let isYou: Bool
    let size: CGFloat

    var body: some View {
        let colors = avatarColors
        Text(initials)
            .font(size >= 52 ? OpenSimmerFont.titleLarge : OpenSimmerFont.titleMedium)
            .foregroundStyle(colors.1)
            .frame(width: size, height: size)
            .background(colors.0, in: Circle())
            .accessibilityHidden(true)
    }

    private var initials: String {
        let parts = member.fullName.split(separator: " ").prefix(2)
        let letters = parts.compactMap { $0.first.map { String($0).uppercased() } }.joined()
        return letters.isEmpty ? "?" : letters
    }

    /// The signed-in user is green, as on their own profile; everyone else gets a steady colour
    /// from their id (Swift's hashValue changes every launch, so the scalars are summed instead).
    private var avatarColors: (Color, Color) {
        if isYou { return (OpenSimmerColor.tertiaryContainer, OpenSimmerColor.onTertiaryContainer) }
        let options: [(Color, Color)] = [
            (OpenSimmerColor.primaryContainer, OpenSimmerColor.onPrimaryContainer),
            (OpenSimmerColor.secondaryContainer, OpenSimmerColor.onSecondaryContainer),
            (OpenSimmerColor.surfaceContainerHighest, OpenSimmerColor.onSurfaceVariant),
        ]
        let seed = member.id.unicodeScalars.reduce(0) { $0 &+ Int($1.value) }
        return options[seed % options.count]
    }
}

extension HouseholdMember {
    /// "@maria · Manage household, Invite people"; nil when only the name is known.
    var summary: String? {
        guard detailed else { return nil }
        let labels = MemberPermission.allCases.filter { permissions.has($0) }.map(\.title)
        let summary: String
        if admin {
            summary = String(localized: "Can do everything")
        } else if labels.isEmpty {
            summary = String(localized: "Can view, cook and plan")
        } else {
            summary = labels.joined(separator: ", ")
        }
        return username.isEmpty ? summary : "@\(username) · \(summary)"
    }
}

extension UserPermissions {
    func has(_ permission: MemberPermission) -> Bool {
        switch permission {
        case .ManageHousehold: return canManageHousehold
        case .Invite: return canInvite
        case .Organize: return canOrganize
        case .ManageGroup: return canManage
        }
    }
}

extension MemberPermission {
    var icon: String {
        switch self {
        case .ManageHousehold: return "person.badge.shield.checkmark"
        case .Invite: return "person.badge.plus"
        case .Organize: return "tag"
        case .ManageGroup: return "person.3"
        }
    }

    var title: String {
        switch self {
        case .ManageHousehold: return String(localized: "Manage household")
        case .Invite: return String(localized: "Invite people")
        case .Organize: return String(localized: "Organize recipes")
        case .ManageGroup: return String(localized: "Manage group")
        }
    }

    var subtitle: String {
        switch self {
        case .ManageHousehold: return String(localized: "Household settings and who can do what")
        case .Invite: return String(localized: "Create invite links for this household")
        case .Organize: return String(localized: "Edit categories, tags and tools")
        case .ManageGroup: return String(localized: "Group settings and shared data")
        }
    }
}

private func firstName(_ name: String) -> String {
    let first = name.trimmingCharacters(in: .whitespaces).split(separator: " ").first.map(String.init) ?? ""
    return first.isEmpty ? name : first
}

// MARK: - Member sheet

/// Who they are, what they can do, and (admins) moving or deleting them. The move picker and
/// delete confirmation open on top of it.
private struct MemberSheet: View {
    let state: MembersState
    let member: HouseholdMember
    let onEvent: (MembersIntent) -> Void

    var body: some View {
        let isSelf = member.id == state.meId
        let first = firstName(member.fullName)
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 14) {
                    MemberAvatar(member: member, isYou: isSelf, size: 52)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(member.fullName)
                            .font(OpenSimmerFont.headlineSmall)
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .lineLimit(1)
                        let handle = [member.username.isEmpty ? nil : "@\(member.username)", member.email.isEmpty ? nil : member.email]
                            .compactMap { $0 }
                            .joined(separator: " · ")
                        if !handle.isEmpty {
                            Text(handle)
                                .font(OpenSimmerFont.bodySmall)
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                .lineLimit(1)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    Button {
                        onEvent(MembersIntent.SheetDismissed.shared)
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Close")
                }
                .padding(.horizontal, 24)
                .padding(.bottom, 16)

                if isSelf {
                    SettingsNotice(
                        icon: "lock",
                        body: String(localized: "You can’t change your own permissions, so you can’t lock yourself out. Another group manager can change them.")
                    )
                    .padding(.horizontal, 16)
                    .padding(.bottom, 12)
                }

                Text(isSelf ? String(localized: "What you can do") : String(localized: "What \(first) can do"))
                    .font(OpenSimmerFont.titleSmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 24)
                    .padding(.vertical, 4)

                ForEach(MemberPermission.allCases, id: \.self) { permission in
                    SwitchRow(
                        icon: permission.icon,
                        title: permission.title,
                        subtitle: permission.subtitle,
                        isOn: Binding(
                            get: { member.permissions.has(permission) },
                            set: { onEvent(MembersIntent.PermissionToggled(permission: permission, on: $0)) }
                        ),
                        enabled: !isSelf && state.canEditPermissions
                    )
                    .padding(.horizontal, 8)
                }

                if !isSelf {
                    Text("Saves right away. \(first) sees the change next time the app refreshes.")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 24)
                        .padding(.top, 8)
                }

                if state.isAdmin && !isSelf {
                    RowDivider().padding(.top, 12)
                    HStack(spacing: 6) {
                        Text("Admin")
                            .font(OpenSimmerFont.titleSmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        Text("· only admins see this")
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 16)
                    .padding(.bottom, 4)
                    LinkRow(
                        icon: "arrow.right.arrow.left",
                        title: String(localized: "Move to another household"),
                        subtitle: String(localized: "Now in \(state.householdName)"),
                        enabled: !state.isOffline,
                        action: { onEvent(MembersIntent.MoveClicked.shared) }
                    )
                    .padding(.horizontal, 8)
                    LinkRow(
                        icon: "person.badge.minus",
                        title: String(localized: "Delete account"),
                        subtitle: String(localized: "Removes \(first) from Mealie entirely"),
                        trailing: nil,
                        danger: true,
                        enabled: !state.isOffline,
                        action: { onEvent(MembersIntent.DeleteClicked.shared) }
                    )
                    .padding(.horizontal, 8)
                }

                if state.failedPermission?.memberId == member.id {
                    PermissionFailure(name: first, onRetry: { onEvent(MembersIntent.RetryPermission.shared) })
                        .padding(.horizontal, 16)
                        .padding(.top, 16)
                }
            }
            .padding(.vertical, 24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.large])
        .presentationSizing(.form)
        .sheet(isPresented: Binding(
            get: { state.move != nil },
            set: { if !$0 { onEvent(MembersIntent.DialogDismissed.shared) } }
        )) {
            if let move = state.move {
                MoveSheet(state: state, move: move, target: member, onEvent: onEvent)
            }
        }
        .sheet(isPresented: Binding(
            get: { state.delete != nil },
            set: { if !$0 { onEvent(MembersIntent.DialogDismissed.shared) } }
        )) {
            if let delete = state.delete {
                DeleteAccountSheet(state: state, delete: delete, target: member, onEvent: onEvent)
            }
        }
    }
}

/// The inline snackbar the design puts at the bottom of the member sheet.
private struct PermissionFailure: View {
    let name: String
    let onRetry: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Text("Couldn’t update \(name)’s permissions. Nothing changed.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.inverseOnSurface)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button("Retry", action: onRetry)
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.inversePrimary)
                .frame(minHeight: 40)
        }
        .padding(.leading, 16)
        .padding(.trailing, 8)
        .padding(.vertical, 4)
        .frame(minHeight: 48)
        .background(OpenSimmerColor.inverseSurface, in: RoundedRectangle(cornerRadius: 8))
    }
}

// MARK: - Move

private struct MoveSheet: View {
    let state: MembersState
    let move: MoveDialog
    let target: HouseholdMember
    let onEvent: (MembersIntent) -> Void

    var body: some View {
        let first = firstName(target.fullName)
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("Move \(first) to…")
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 4)
                Text("Households in your group. \(first) keeps their account and permissions, and starts using the new household’s meal plans and shopping lists.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 12)
                if move.loading {
                    ProgressView().frame(maxWidth: .infinity).padding(24)
                }
                ForEach(move.households, id: \.id) { household in
                    let current = state.isCurrent(household: household)
                    let selected = household.id == move.destinationId
                    Button {
                        if !selected { AppHaptics.tick() }
                        onEvent(MembersIntent.DestinationPicked(householdId: household.id))
                    } label: {
                        HStack(spacing: 16) {
                            RadioIndicator(selected: selected)
                            VStack(alignment: .leading, spacing: 0) {
                                Text(household.name)
                                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                                    .foregroundStyle(OpenSimmerColor.onSurface)
                                if current {
                                    Text("Current household")
                                        .font(OpenSimmerFont.bodySmall)
                                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                }
                            }
                            Spacer()
                        }
                        .padding(.horizontal, 24)
                        .padding(.vertical, 8)
                        .frame(minHeight: 64)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .disabled(current || move.moving)
                    .opacity(current ? disabledOpacity : 1)
                    .accessibilityAddTraits(selected ? [.isSelected] : [])
                }
                if move.failed {
                    SettingsNotice(
                        icon: "exclamationmark.circle.fill",
                        body: String(localized: "Couldn’t move \(first). They’re still in \(state.householdName)."),
                        isError: true
                    )
                    .padding(.horizontal, 16)
                    .padding(.top, 8)
                }
                HStack(spacing: 8) {
                    Spacer()
                    Button("Cancel") { onEvent(MembersIntent.DialogDismissed.shared) }
                        .disabled(move.moving)
                    Button {
                        onEvent(MembersIntent.MoveConfirmed.shared)
                    } label: {
                        if move.moving {
                            ProgressView()
                        } else {
                            Text(move.failed ? String(localized: "Try again") : String(localized: "Move"))
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
                    .disabled(move.destinationId == nil || move.moving)
                }
                .font(OpenSimmerFont.labelLarge)
                .tint(OpenSimmerColor.primary)
                .padding(.horizontal, 24)
                .padding(.top, 16)
            }
            .padding(.vertical, 24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationSizing(.form)
        .interactiveDismissDisabled(move.moving)
    }
}

// MARK: - Delete

private struct DeleteAccountSheet: View {
    let state: MembersState
    let delete: DeleteDialog
    let target: HouseholdMember
    let onEvent: (MembersIntent) -> Void
    @FocusState private var focused: Bool

    var body: some View {
        let first = firstName(target.fullName)
        let word = state.confirmWord(member: target)
        let matches = delete.typed.trimmingCharacters(in: .whitespaces) == word
        ScrollView {
            VStack(spacing: 16) {
                Image(systemName: "person.badge.minus")
                    .font(.system(size: 24))
                    .foregroundStyle(OpenSimmerColor.error)
                Text("Delete \(target.fullName)’s account?")
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .multilineTextAlignment(.center)
                Text("\(first) is removed from Mealie, not just from \(state.householdName), and signed out everywhere. To come back they’d need a new invite. This can’t be undone.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(maxWidth: .infinity, alignment: .leading)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Type \(word) to confirm")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(focused || delete.failed ? OpenSimmerColor.error : OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                    TextField(
                        String(localized: "Type \(word) to confirm"),
                        text: Binding(
                            get: { delete.typed },
                            set: { onEvent(MembersIntent.DeleteTyped(text: $0)) }
                        )
                    )
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .focused($focused)
                    .disabled(delete.deleting)
                    .padding(.horizontal, 16)
                    .frame(minHeight: 56)
                    .overlay(
                        RoundedRectangle(cornerRadius: 4)
                            .strokeBorder(focused || delete.failed ? OpenSimmerColor.error : OpenSimmerColor.outline, lineWidth: focused ? 2 : 1)
                    )
                    if delete.failed {
                        Text("Couldn’t delete the account. Nothing changed.")
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.error)
                            .padding(.horizontal, 16)
                    }
                }
                HStack(spacing: 8) {
                    Spacer()
                    Button("Cancel") { onEvent(MembersIntent.DialogDismissed.shared) }
                        .disabled(delete.deleting)
                    Button {
                        onEvent(MembersIntent.DeleteConfirmed.shared)
                    } label: {
                        if delete.deleting {
                            ProgressView()
                        } else {
                            Text("Delete account")
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
                    .tint(OpenSimmerColor.error)
                    .disabled(!matches || delete.deleting)
                }
                .font(OpenSimmerFont.labelLarge)
            }
            .padding(24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollDismissesKeyboard(.interactively)
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationSizing(.form)
        .interactiveDismissDisabled(delete.deleting)
        .onAppear { focused = true }
    }
}
