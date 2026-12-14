import SwiftUI
import PhotosUI
import Shared

private let disabledOpacity = 0.45

/// Details, photo, password, Mealie preferences and API tokens for the signed-in user. Mirrors
/// `EditProfileBody` and its dialogs in profile/presentation/EditProfileScreen.kt. The token dialog
/// is a sheet on iPhone and a form-sized sheet on iPad, like the phone sheet and pane dialog.
struct EditProfileView: View {
    let state: EditProfileState
    let onEvent: (EditProfileIntent) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 28) {
                if state.isOffline {
                    Notice(
                        icon: "icloud.slash",
                        title: String(localized: "You’re offline"),
                        body: String(localized: "You can look, but changes can’t be saved until you reconnect.")
                    )
                }
                if state.detailsError == .NoResponse || state.detailsError == .Rejected {
                    Notice(
                        icon: "exclamationmark.circle.fill",
                        title: String(localized: "Couldn’t save your details"),
                        body: state.detailsError == .NoResponse
                            ? String(localized: "Your Mealie server didn’t respond. Your changes are still here.")
                            : String(localized: "Mealie didn’t accept these details. Your changes are still here."),
                        isError: true,
                        action: (String(localized: "Try again"), { onEvent(EditProfileIntent.SaveDetails.shared) })
                    )
                }
                PhotoSection(state: state, onEvent: onEvent)
                DetailsSection(state: state, onEvent: onEvent)
                if !state.isManagedElsewhere { PasswordSection(state: state, onEvent: onEvent) }
                PreferencesSection(state: state, onEvent: onEvent)
                TokensSection(state: state, onEvent: onEvent)
                if !state.permissionList.isEmpty { PermissionsSection(permissions: state.permissionList) }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(SimmerlyColor.background)
        .navigationTitle("Edit profile")
        .navigationBarTitleDisplayMode(.large)
        .sheet(isPresented: Binding(
            get: { state.tokenDialog != nil },
            set: { if !$0 { onEvent(EditProfileIntent.TokenDialogDismissed.shared) } }
        )) {
            if let dialog = state.tokenDialog {
                TokenSheet(dialog: dialog, onEvent: onEvent)
            }
        }
        .alert(
            state.confirmDelete.map { String(localized: "Delete \($0.name) token?") } ?? "",
            isPresented: Binding(
                get: { state.confirmDelete != nil },
                set: { if !$0 { onEvent(EditProfileIntent.DeleteTokenDismissed.shared) } }
            )
        ) {
            Button("Delete", role: .destructive) { onEvent(EditProfileIntent.DeleteTokenConfirmed.shared) }
            Button("Cancel", role: .cancel) { onEvent(EditProfileIntent.DeleteTokenDismissed.shared) }
        } message: {
            Text("Apps using it will stop working until you give them a new token. This can’t be undone.")
        }
    }
}

// MARK: - Sections

private struct SectionTitle: View {
    let text: String

    var body: some View {
        Text(text)
            .font(SimmerlyFont.titleSmall.weight(.semibold))
            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            .accessibilityAddTraits(.isHeader)
    }
}

private struct Footnote: View {
    let text: String
    var color: Color = SimmerlyColor.onSurfaceVariant

    var body: some View {
        Text(text)
            .font(SimmerlyFont.bodySmall)
            .foregroundStyle(color)
            .padding(.horizontal, 4)
    }
}

private struct PhotoSection: View {
    let state: EditProfileState
    let onEvent: (EditProfileIntent) -> Void
    @State private var photoItem: PhotosPickerItem?

    var body: some View {
        let enabled = state.canEdit && !state.uploadingPhoto
        // Read here: PhotosPicker's label closure is Sendable, and these colors follow the settings.
        let badge = (fill: SimmerlyColor.primary, icon: SimmerlyColor.onPrimary, ring: SimmerlyColor.background)
        VStack(spacing: 12) {
            ZStack(alignment: .bottomTrailing) {
                ProfileAvatar(account: state.account, size: 96)
                    .overlay {
                        if state.uploadingPhoto {
                            ZStack {
                                Circle().fill(Color.black.opacity(0.32))
                                ProgressView().tint(.white)
                            }
                        }
                    }
                PhotosPicker(selection: $photoItem, matching: .images) {
                    Image(systemName: "camera.fill")
                        .font(.system(size: 18))
                        .foregroundStyle(badge.icon)
                        .frame(width: 34, height: 34)
                        .background(badge.fill, in: Circle())
                        .padding(3)
                        .background(badge.ring, in: Circle())
                        // A 48pt target around the 40pt badge, on the photo's lower corner.
                        .frame(width: 48, height: 48)
                        .contentShape(Circle())
                }
                .offset(x: 8, y: 8)
                .disabled(!enabled)
                .opacity(enabled ? 1 : disabledOpacity)
                .accessibilityLabel("Change photo")
            }
            if state.uploadingPhoto {
                Footnote(text: String(localized: "Uploading photo…"))
            } else if state.photoFailed {
                Footnote(text: String(localized: "Couldn’t upload that photo. Try again."), color: SimmerlyColor.error)
            } else {
                Footnote(text: String(localized: "Shown to everyone in your household"))
            }
        }
        .frame(maxWidth: .infinity)
        .onChange(of: photoItem) { _, item in
            guard let item else { return }
            Task { await upload(item) }
        }
    }

    /// Re-encodes as JPEG so HEIC and other library formats always upload as something Mealie accepts.
    private func upload(_ item: PhotosPickerItem) async {
        defer { photoItem = nil }
        guard let data = try? await item.loadTransferable(type: Data.self),
              let image = UIImage(data: data),
              let jpeg = image.jpegData(compressionQuality: 0.85)
        else { return }
        let picked = IosPickedImage.shared.from(data: jpeg as NSData, extension: "jpg")
        onEvent(EditProfileIntent.PhotoPicked(bytes: picked.bytes, extension: picked.extension))
    }
}

private struct DetailsSection: View {
    let state: EditProfileState
    let onEvent: (EditProfileIntent) -> Void

    var body: some View {
        let locked = state.isManagedElsewhere
        let provider = state.signIn.providerLabel
        VStack(alignment: .leading, spacing: 12) {
            SectionTitle(text: String(localized: "Details"))
            if locked {
                Notice(
                    icon: "person.text.rectangle",
                    body: String(localized: "You sign in with \(provider), so your username, email and password are managed there. You can still change your name and photo.")
                )
            }
            let nameMissing = state.loaded && state.fullName.trimmingCharacters(in: .whitespaces).isEmpty
            OutlinedInput(
                label: String(localized: "Full name"),
                text: Binding(get: { state.fullName }, set: { onEvent(EditProfileIntent.FullNameChanged(value: $0)) }),
                enabled: state.loaded,
                error: nameMissing ? String(localized: "Enter your name") : nil,
                contentType: .name
            )
            let usernameError: String? = {
                if state.detailsError == .UsernameTaken { return String(localized: "That username is taken. Try another.") }
                if !locked && state.loaded && state.username.trimmingCharacters(in: .whitespaces).isEmpty {
                    return String(localized: "Enter a username")
                }
                return nil
            }()
            OutlinedInput(
                label: String(localized: "Username"),
                text: Binding(get: { state.username }, set: { onEvent(EditProfileIntent.UsernameChanged(value: $0)) }),
                prefix: "@",
                enabled: state.loaded && !locked,
                locked: locked,
                error: usernameError,
                help: locked ? String(localized: "Managed by \(provider)") : String(localized: "Used to sign in to Mealie"),
                contentType: .username,
                autocapitalize: false
            )
            let emailBlank = state.email.trimmingCharacters(in: .whitespaces).isEmpty
            let emailInvalid = !locked && state.loaded && !emailBlank && !state.detailsValid
                && !state.fullName.trimmingCharacters(in: .whitespaces).isEmpty
                && !state.username.trimmingCharacters(in: .whitespaces).isEmpty
            let emailError: String? = {
                if state.detailsError == .EmailTaken { return String(localized: "That email is already used by another account.") }
                if emailInvalid || (!locked && state.loaded && emailBlank) {
                    return String(localized: "Enter an email address, like you@example.com")
                }
                return nil
            }()
            OutlinedInput(
                label: String(localized: "Email"),
                text: Binding(get: { state.email }, set: { onEvent(EditProfileIntent.EmailChanged(value: $0)) }),
                enabled: state.loaded && !locked,
                locked: locked,
                error: emailError,
                help: locked ? String(localized: "Managed by \(provider)") : nil,
                contentType: .emailAddress,
                keyboard: .emailAddress,
                autocapitalize: false
            )
            let saved = state.detailsSaved && !state.detailsChanged
            HStack {
                Spacer()
                OutlinedActionButton(
                    title: saved ? String(localized: "Saved") : String(localized: "Save details"),
                    icon: saved ? "checkmark" : nil,
                    busy: state.savingDetails,
                    enabled: state.canSaveDetails,
                    action: { onEvent(EditProfileIntent.SaveDetails.shared) }
                )
            }
        }
    }
}

private struct PasswordSection: View {
    let state: EditProfileState
    let onEvent: (EditProfileIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionTitle(text: String(localized: "Password"))
            SettingsCard {
                Button { onEvent(EditProfileIntent.TogglePassword.shared) } label: {
                    HStack(spacing: 16) {
                        Image(systemName: "lock")
                            .font(.system(size: 20))
                            .frame(width: 24)
                            .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                        VStack(alignment: .leading, spacing: 0) {
                            Text("Change password")
                                .font(SimmerlyFont.bodyLarge.weight(.medium))
                                .foregroundStyle(SimmerlyColor.onSurface)
                            if state.passwordChanged {
                                Text("Password updated")
                                    .font(SimmerlyFont.bodySmall)
                                    .foregroundStyle(SimmerlyColor.tertiary)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        Image(systemName: state.passwordOpen ? "chevron.up" : "chevron.down")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(SimmerlyColor.outline)
                    }
                    .padding(.leading, 16)
                    .padding(.trailing, 12)
                    .padding(.vertical, 8)
                    .frame(minHeight: 64)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .disabled(!state.loaded)
                .accessibilityAddTraits(state.passwordOpen ? [.isSelected] : [])
                if state.passwordOpen {
                    RowDivider()
                    PasswordForm(state: state, onEvent: onEvent)
                        .transition(.opacity.combined(with: .move(edge: .top)))
                }
            }
            .animation(.easeInOut(duration: 0.2), value: state.passwordOpen)
        }
    }
}

private struct PasswordForm: View {
    let state: EditProfileState
    let onEvent: (EditProfileIntent) -> Void

    var body: some View {
        let wrongCurrent = state.passwordError == .WrongCurrent
        let confirmTyped = !state.confirmPassword.isEmpty && state.confirmPassword.count >= state.newPassword.count
        VStack(alignment: .leading, spacing: 12) {
            OutlinedInput(
                label: String(localized: "Current password"),
                text: Binding(get: { state.currentPassword }, set: { onEvent(EditProfileIntent.CurrentPasswordChanged(value: $0)) }),
                secure: true,
                error: wrongCurrent ? String(localized: "Current password is wrong") : nil,
                contentType: .password,
                fill: SimmerlyColor.surface
            )
            OutlinedInput(
                label: String(localized: "New password"),
                text: Binding(get: { state.newPassword }, set: { onEvent(EditProfileIntent.NewPasswordChanged(value: $0)) }),
                secure: true,
                contentType: .newPassword,
                fill: SimmerlyColor.surface,
                supporting: { StrengthMeter(password: state.newPassword, strength: Int(state.passwordStrength)) }
            )
            OutlinedInput(
                label: String(localized: "Confirm new password"),
                text: Binding(get: { state.confirmPassword }, set: { onEvent(EditProfileIntent.ConfirmPasswordChanged(value: $0)) }),
                secure: true,
                isError: confirmTyped && !state.passwordsMatch,
                contentType: .newPassword,
                fill: SimmerlyColor.surface,
                supporting: {
                    if state.passwordsMatch {
                        StatusLine(icon: "checkmark.circle.fill", text: String(localized: "Passwords match"), color: SimmerlyColor.tertiary)
                    } else if confirmTyped {
                        StatusLine(icon: "exclamationmark.circle.fill", text: String(localized: "Passwords don’t match"), color: SimmerlyColor.error)
                    }
                }
            )
            if state.passwordError == .NoResponse {
                StatusLine(icon: "exclamationmark.circle.fill", text: String(localized: "Your Mealie server didn’t respond. Try again."), color: SimmerlyColor.error)
            }
            HStack {
                Spacer()
                OutlinedActionButton(
                    title: String(localized: "Update password"),
                    busy: state.savingPassword,
                    enabled: state.canUpdatePassword,
                    action: { onEvent(EditProfileIntent.UpdatePassword.shared) }
                )
            }
        }
        .padding(EdgeInsets(top: 12, leading: 16, bottom: 16, trailing: 16))
        .background(SimmerlyColor.surface)
    }
}

/// Four bars that fill with the password's strength, and what that strength means.
private struct StrengthMeter: View {
    let password: String
    let strength: Int

    var body: some View {
        let empty = password.isEmpty
        let color: Color = switch strength {
        case 0, 1: SimmerlyColor.error
        case 2: SimmerlyColor.secondary
        default: SimmerlyColor.tertiary
        }
        VStack(alignment: .leading, spacing: 6) {
            if !empty {
                HStack(spacing: 4) {
                    ForEach(0..<4, id: \.self) { index in
                        Capsule()
                            .fill(index < strength ? color : SimmerlyColor.outlineVariant)
                            .frame(height: 4)
                    }
                }
            }
            Text(label(empty: empty))
                .font(SimmerlyFont.bodySmall)
                .foregroundStyle(empty ? SimmerlyColor.onSurfaceVariant : color)
        }
    }

    private func label(empty: Bool) -> String {
        if empty { return String(localized: "At least 8 characters.") }
        if password.count < 8 { return String(localized: "Too short. At least 8 characters.") }
        switch strength {
        case ...1: return String(localized: "Weak. At least 8 characters.")
        case 2: return String(localized: "Fair. At least 8 characters.")
        case 3: return String(localized: "Strong. At least 8 characters.")
        default: return String(localized: "Very strong. At least 8 characters.")
        }
    }
}

private struct PreferencesSection: View {
    let state: EditProfileState
    let onEvent: (EditProfileIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionTitle(text: String(localized: "Mealie preferences"))
            SettingsCard {
                SwitchRow(
                    icon: "slider.horizontal.3",
                    title: String(localized: "Show advanced features"),
                    subtitle: String(localized: "Extra recipe fields like nutrition and tools"),
                    isOn: Binding(get: { state.advanced }, set: { onEvent(EditProfileIntent.AdvancedToggled(enabled: $0)) }),
                    enabled: state.canEdit
                )
            }
            Footnote(text: String(localized: "Saved to your Mealie account, so it applies on the web too."))
        }
    }
}

private struct TokensSection: View {
    let state: EditProfileState
    let onEvent: (EditProfileIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionTitle(text: String(localized: "API tokens"))
            SettingsCard {
                if state.tokens.isEmpty {
                    Text("No tokens yet. Create one to connect apps like Home Assistant.")
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(16)
                }
                ForEach(Array(state.tokens.enumerated()), id: \.element.id) { index, token in
                    if index > 0 { RowDivider() }
                    TokenRow(token: token, enabled: state.canEdit) {
                        onEvent(EditProfileIntent.DeleteTokenClicked(token: token))
                    }
                }
            }
            if state.deleteFailed {
                StatusLine(icon: "exclamationmark.circle.fill", text: String(localized: "Couldn’t delete that token. Try again."), color: SimmerlyColor.error)
            }
            OutlinedActionButton(
                title: String(localized: "Create token"),
                icon: "plus",
                enabled: state.canEdit,
                action: { onEvent(EditProfileIntent.CreateTokenClicked.shared) }
            )
            Footnote(text: String(localized: "A new token is shown once. Anyone with it can use your account."))
        }
    }
}

private struct TokenRow: View {
    let token: ApiToken
    let enabled: Bool
    let onDelete: () -> Void

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: "key")
                .font(.system(size: 20))
                .frame(width: 24)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            VStack(alignment: .leading, spacing: 0) {
                Text(token.name)
                    .font(SimmerlyFont.bodyLarge.weight(.medium))
                    .foregroundStyle(SimmerlyColor.onSurface)
                    .lineLimit(1)
                if let createdAt = token.createdAt {
                    Text("Created \(createdAt.date.formatted(date: .abbreviated, time: .omitted))")
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Button(action: onDelete) {
                Image(systemName: "trash")
                    .font(.system(size: 18))
                    .foregroundStyle(enabled ? SimmerlyColor.error : SimmerlyColor.outline)
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
            .disabled(!enabled)
            .accessibilityLabel("Delete \(token.name) token")
        }
        .padding(.leading, 16)
        .padding(.trailing, 4)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
    }
}

private struct PermissionsSection: View {
    let permissions: [AccountPermission]

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionTitle(text: String(localized: "What you can do"))
            FlowLayout(spacing: 8) {
                ForEach(permissions, id: \.self) { PermissionChip(permission: $0) }
            }
            Footnote(text: String(localized: "Set by an admin in Mealie."))
        }
    }
}

/// A read-only chip; the design draws these like selected filter chips, but they don't toggle.
private struct PermissionChip: View {
    let permission: AccountPermission

    var body: some View {
        let (icon, label): (String, String) = switch permission {
        case .Admin: ("shield.lefthalf.filled", String(localized: "Admin"))
        case .Invite: ("person.badge.plus", String(localized: "Invite people"))
        case .ManageHousehold: ("house", String(localized: "Manage household"))
        case .ManageGroup: ("person.3", String(localized: "Manage group"))
        default: ("square.grid.2x2", String(localized: "Organize recipes"))
        }
        HStack(spacing: 6) {
            Image(systemName: icon).font(.system(size: 14))
            Text(label).font(SimmerlyFont.labelLarge)
        }
        .foregroundStyle(SimmerlyColor.onTertiaryContainer)
        .padding(.leading, 8)
        .padding(.trailing, 12)
        .frame(height: 32)
        .background(SimmerlyColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(SimmerlyColor.tertiary, lineWidth: 1))
    }
}

// MARK: - Token sheet

private struct TokenSheet: View {
    let dialog: TokenDialog
    let onEvent: (EditProfileIntent) -> Void

    var body: some View {
        let creating = (dialog as? TokenDialog.Naming)?.creating == true
        ScrollView {
            Group {
                switch dialog.sealedType() {
                case .naming(let namingBox):
                    let naming = namingBox.value
                    NameToken(dialog: naming, onEvent: onEvent)
                case .created(let createdBox):
                    let created = createdBox.value
                    RevealToken(dialog: created, onDone: { onEvent(EditProfileIntent.TokenDialogDismissed.shared) })
                }
            }
            .padding(EdgeInsets(top: 24, leading: 16, bottom: 24, trailing: 16))
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(SimmerlyColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationSizing(.form)
        // While Mealie makes the token the sheet stays put, and once it's shown only Done closes
        // it: swiping away would lose the only showing.
        .interactiveDismissDisabled(creating || dialog is TokenDialog.Created)
    }
}

private struct NameToken: View {
    let dialog: TokenDialog.Naming
    let onEvent: (EditProfileIntent) -> Void
    @FocusState private var focused: Bool

    var body: some View {
        let canCreate = !dialog.name.trimmingCharacters(in: .whitespaces).isEmpty && !dialog.creating
        VStack(alignment: .leading, spacing: 20) {
            VStack(alignment: .leading, spacing: 4) {
                Text("New API token").font(SimmerlyFont.headlineSmall)
                Text("Give it a name so you know what it’s for. Mealie makes the token.")
                    .font(SimmerlyFont.bodyMedium)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            .padding(.horizontal, 8)
            OutlinedInput(
                label: String(localized: "Token name"),
                text: Binding(get: { dialog.name }, set: { onEvent(EditProfileIntent.TokenNameChanged(value: $0)) }),
                placeholder: String(localized: "Home Assistant"),
                enabled: !dialog.creating,
                error: dialog.failed ? String(localized: "Couldn’t create the token. Try again.") : nil,
                help: String(localized: "Like the app or device that will use it"),
                fill: SimmerlyColor.surfaceContainerLow,
                onSubmit: { if canCreate { onEvent(EditProfileIntent.CreateTokenConfirmed.shared) } }
            )
            .focused($focused)
            HStack(spacing: 8) {
                Spacer()
                Button("Cancel") { onEvent(EditProfileIntent.TokenDialogDismissed.shared) }
                    .font(SimmerlyFont.labelLarge)
                    .disabled(dialog.creating)
                    .padding(.horizontal, 12)
                Button {
                    onEvent(EditProfileIntent.CreateTokenConfirmed.shared)
                } label: {
                    HStack(spacing: 8) {
                        if dialog.creating { ProgressView().controlSize(.small).tint(SimmerlyColor.onPrimary) }
                        Text("Create token").font(SimmerlyFont.labelLarge)
                    }
                    .foregroundStyle(SimmerlyColor.onPrimary)
                    .padding(.horizontal, 24)
                    .frame(height: 40)
                    .background(SimmerlyColor.primary, in: Capsule())
                    .opacity(canCreate || dialog.creating ? 1 : disabledOpacity)
                }
                .buttonStyle(.plain)
                .disabled(!canCreate)
            }
        }
        .onAppear { focused = true }
    }
}

private struct RevealToken: View {
    let dialog: TokenDialog.Created
    let onDone: () -> Void
    @State private var copied = false

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 12) {
                Image(systemName: "key.fill")
                    .font(.system(size: 18))
                    .foregroundStyle(SimmerlyColor.onTertiaryContainer)
                    .frame(width: 40, height: 40)
                    .background(SimmerlyColor.tertiaryContainer, in: Circle())
                VStack(alignment: .leading, spacing: 0) {
                    Text("Token created").font(SimmerlyFont.headlineSmall)
                    Text(dialog.name)
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                        .lineLimit(1)
                }
            }
            .padding(.horizontal, 8)
            VStack(spacing: 12) {
                Text(dialog.token)
                    .font(.system(.body, design: .monospaced))
                    .textSelection(.enabled)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(4)
                Button {
                    // Marked local-only and expiring, the counterpart of Android's sensitive clip.
                    UIPasteboard.general.setItems(
                        [[UTType.utf8PlainText.identifier: dialog.token]],
                        options: [.localOnly: true, .expirationDate: Date().addingTimeInterval(120)]
                    )
                    AppHaptics.confirm()
                    copied = true
                } label: {
                    Label(copied ? String(localized: "Copied") : String(localized: "Copy token"), systemImage: copied ? "checkmark" : "doc.on.doc")
                        .font(SimmerlyFont.labelLarge)
                        .foregroundStyle(SimmerlyColor.onSecondaryContainer)
                        .frame(maxWidth: .infinity)
                        .frame(height: 40)
                        .background(SimmerlyColor.secondaryContainer, in: Capsule())
                }
                .buttonStyle(.plain)
            }
            .padding(12)
            .background(SimmerlyColor.surface, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "exclamationmark.triangle.fill").font(.system(size: 18))
                Text("Copy it now. You won’t be able to see this token again, and anyone who has it can use your account.")
                    .font(SimmerlyFont.bodyMedium)
            }
            .foregroundStyle(SimmerlyColor.onErrorContainer)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(SimmerlyColor.errorContainer.opacity(0.5), in: RoundedRectangle(cornerRadius: 12))
            HStack {
                Spacer()
                Button(action: onDone) {
                    Text("Done")
                        .font(SimmerlyFont.labelLarge)
                        .foregroundStyle(SimmerlyColor.onPrimary)
                        .padding(.horizontal, 24)
                        .frame(height: 40)
                        .background(SimmerlyColor.primary, in: Capsule())
                }
                .buttonStyle(.plain)
            }
        }
        .task(id: copied) {
            guard copied else { return }
            try? await Task.sleep(for: .seconds(2))
            copied = false
        }
    }
}

// MARK: - Building blocks

/// A banner card: neutral (offline, SSO note) or error (save failed), with an optional text action.
private struct Notice: View {
    let icon: String
    let title: String?
    let message: String
    let isError: Bool
    let action: (String, () -> Void)?

    init(icon: String, title: String? = nil, body: String, isError: Bool = false, action: (String, () -> Void)? = nil) {
        self.icon = icon
        self.title = title
        self.message = body
        self.isError = isError
        self.action = action
    }

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 18))
                .foregroundStyle(isError ? SimmerlyColor.error : SimmerlyColor.onSurfaceVariant)
                .padding(.top, 2)
            VStack(alignment: .leading, spacing: 2) {
                if let title {
                    Text(title).font(SimmerlyFont.bodyMedium.weight(.semibold)).foregroundStyle(SimmerlyColor.onSurface)
                }
                Text(message)
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(title != nil ? SimmerlyColor.onSurfaceVariant : SimmerlyColor.onSurface)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if let action {
                Button(action.0, action: action.1)
                    .font(SimmerlyFont.labelLarge)
                    .foregroundStyle(isError ? SimmerlyColor.error : SimmerlyColor.primary)
            }
        }
        .padding(EdgeInsets(top: 12, leading: 16, bottom: 12, trailing: action != nil ? 8 : 16))
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(isError ? SimmerlyColor.errorContainer.opacity(0.5) : SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
    }
}
