import SwiftUI
import Shared

/// "Sign out of <host>?": what leaves this device, what stays, and (for an API token) that the
/// token keeps working. Mirrors profile/presentation/SignOutDialog.kt, as a sheet like the other
/// confirmations on iOS.
///
/// `onEditProfile` is set on iPad, where the token note links to Edit profile.
struct SignOutSheet: View {
    let signOut: SignOutUi
    let onConfirm: () -> Void
    let onDismiss: () -> Void
    var onEditProfile: (() -> Void)? = nil

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Image(systemName: "rectangle.portrait.and.arrow.right")
                    .font(.system(size: 24))
                    .foregroundStyle(OpenSimmerColor.error)
                    .accessibilityHidden(true)
                Text(title)
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .multilineTextAlignment(.center)
                VStack(alignment: .leading, spacing: 12) {
                    if signOut.offline {
                        SettingsNotice(icon: "icloud.slash", body: offlineNote)
                    }
                    paragraph(bodyText)
                    paragraph(String(localized: "Device settings like appearance and reminders stay. Nothing on the server changes."))
                    if signOut.apiToken {
                        SettingsNotice(
                            icon: "key",
                            body: String(localized: "You signed in with an API token. It keeps working on the server until you delete it in Edit profile."),
                            action: onEditProfile
                                .flatMap { open in signOut.busy ? nil : (String(localized: "Edit profile"), open) }
                        )
                    }
                }
                HStack(spacing: 8) {
                    Spacer()
                    Button("Cancel", action: onDismiss)
                        .disabled(signOut.busy)
                    Button {
                        if !signOut.busy { onConfirm() }
                    } label: {
                        HStack(spacing: 8) {
                            if signOut.busy {
                                ProgressView().controlSize(.small).tint(OpenSimmerColor.onError)
                            }
                            Text(signOut.busy ? String(localized: "Signing out…") : String(localized: "Sign out"))
                        }
                    }
                    .filledButton(container: OpenSimmerColor.error, content: OpenSimmerColor.onError)
                    // Stays red while signing out: the spinner says it's busy.
                    .allowsHitTesting(!signOut.busy)
                }
                .font(OpenSimmerFont.labelLarge)
            }
            .padding(24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationBackground(OpenSimmerColor.surfaceContainerLow)
        .presentationSizing(.form)
        .interactiveDismissDisabled(signOut.busy)
    }

    private var title: String {
        signOut.host.isEmpty
            ? String(localized: "Sign out?")
            : String(localized: "Sign out of \(signOut.host)?")
    }

    private var offlineNote: String {
        let count = Int(signOut.offlineCount)
        if count == 0 { return String(localized: "You’re offline. You’ll need a connection to sign back in.") }
        return count == 1
            ? String(localized: "You’re offline. You’ll need a connection to sign back in, and the 1 offline recipe won’t be on this device until then.")
            : String(localized: "You’re offline. You’ll need a connection to sign back in, and the \(count) offline recipes won’t be on this device until then.")
    }

    private var bodyText: String {
        let count = Int(signOut.offlineCount)
        if count == 0 {
            return String(localized: "You’ll need to sign in again. OpenSimmer removes what it saved on this device for your account.")
        }
        let size = ExportedKotlinPackages.dev.juanrincon.opensimmer.offline.domain.formatBytes(bytes: signOut.offlineBytes)
        return count == 1
            ? String(localized: "You’ll need to sign in again. OpenSimmer removes what it saved on this device for your account, including 1 offline recipe (\(size)).")
            : String(localized: "You’ll need to sign in again. OpenSimmer removes what it saved on this device for your account, including \(count) offline recipes (\(size)).")
    }

    private func paragraph(_ text: String) -> some View {
        Text(text)
            .font(OpenSimmerFont.bodyMedium)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
}
