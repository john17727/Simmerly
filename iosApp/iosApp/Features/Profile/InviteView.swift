import SwiftUI
import CoreImage.CIFilterBuiltins
import Shared

/// Pick a household and number of uses, make a link, then share, copy or email it. Mirrors
/// `InviteContent` in profile/presentation/InviteScreen.kt.
struct InviteView: View {
    let state: InviteState
    let onEvent: (InviteIntent) -> Void
    let onClose: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            header
            if state.loading {
                ProgressView().progressViewStyle(.linear).padding(.horizontal, 16)
            }
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if let invite = state.invite {
                        ReadyStep(state: state, invite: invite, onEvent: onEvent)
                    } else {
                        SetupStep(state: state, onEvent: onEvent)
                    }
                }
                .padding(EdgeInsets(top: state.loading ? 12 : 0, leading: 16, bottom: 24, trailing: 16))
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
        }
    }

    private var header: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Invite someone").font(OpenSimmerFont.headlineSmall).foregroundStyle(OpenSimmerColor.onSurface)
                Text("They'll make their own Mealie account and share your recipes, meal plan and lists.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Button(action: onClose) {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Close")
        }
        .padding(EdgeInsets(top: 20, leading: 24, bottom: 12, trailing: 8))
    }
}

// MARK: - Setup

private struct SetupStep: View {
    let state: InviteState
    let onEvent: (InviteIntent) -> Void

    var body: some View {
        SettingsCard {
            HouseholdRow(state: state, onEvent: onEvent)
            RowDivider()
            UsesRow(state: state, onEvent: onEvent)
        }
        if let latest = state.latestOpenInvite {
            VStack(alignment: .leading, spacing: 6) {
                OpenInvitesRow(count: state.openInvites.count, latest: latest) {
                    onEvent(InviteIntent.OpenExistingClicked.shared)
                }
                Text("Open invites can't be cancelled. Each one stops working once all its uses are taken.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
            }
        }
        VStack(alignment: .leading, spacing: 8) {
            FilledButton(
                title: String(localized: "Create invite link"),
                icon: "link.badge.plus",
                busy: state.creating,
                enabled: !state.creating,
                action: { onEvent(InviteIntent.CreateClicked.shared) }
            )
            if state.createFailed {
                StatusLine(
                    icon: "exclamationmark.circle.fill",
                    text: String(localized: "Couldn't create the invite. Check your connection and try again."),
                    color: OpenSimmerColor.error
                )
                .padding(.horizontal, 4)
            }
        }
    }
}

private struct HouseholdRow: View {
    let state: InviteState
    let onEvent: (InviteIntent) -> Void

    var body: some View {
        if state.canPickHousehold {
            Menu {
                ForEach(state.households, id: \.id) { household in
                    Button {
                        if household.name != state.selectedHouseholdName { AppHaptics.tick() }
                        // The user's own household is sent as "none", which Mealie reads as theirs.
                        let own = household.name == state.ownHouseholdName
                        onEvent(InviteIntent.HouseholdSelected(id: own ? nil : household.id))
                    } label: {
                        if household.name == state.selectedHouseholdName {
                            Label(householdLabel(household.name), systemImage: "checkmark")
                        } else {
                            Text(householdLabel(household.name))
                        }
                    }
                }
            } label: {
                content(pickable: true)
            }
            .accessibilityHint("Choose a household")
        } else {
            content(pickable: false)
        }
    }

    private func content(pickable: Bool) -> some View {
        HStack(spacing: 16) {
            Image(systemName: "house")
                .font(.system(size: 20))
                .frame(width: 24)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            VStack(alignment: .leading, spacing: 0) {
                Text("Joins").font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text(householdLabel(state.selectedHouseholdName))
                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if pickable {
                Image(systemName: "chevron.up.chevron.down")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.outline)
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 12)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
        .contentShape(Rectangle())
    }
}

private struct UsesRow: View {
    let state: InviteState
    let onEvent: (InviteIntent) -> Void

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: "person.2.badge.plus")
                .font(.system(size: 18))
                .frame(width: 24)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            VStack(alignment: .leading, spacing: 0) {
                Text("Can be used").font(OpenSimmerFont.bodyLarge.weight(.medium)).foregroundStyle(OpenSimmerColor.onSurface)
                Text("Up to 20. The link stops working after this.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            StepperPill(
                label: usesText(Int(state.uses)),
                canDecrease: state.canDecreaseUses,
                canIncrease: state.canIncreaseUses,
                decreaseLabel: String(localized: "Fewer uses"),
                increaseLabel: String(localized: "More uses"),
                labelMinWidth: 60,
                onDecrease: {
                    AppHaptics.tick()
                    onEvent(InviteIntent.DecreaseUses.shared)
                },
                onIncrease: {
                    AppHaptics.tick()
                    onEvent(InviteIntent.IncreaseUses.shared)
                }
            )
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
    }
}

private struct OpenInvitesRow: View {
    let count: Int
    let latest: Invite
    let action: () -> Void

    var body: some View {
        let left = usesLeftText(Int(latest.usesLeft))
        Button(action: action) {
            HStack(spacing: 16) {
                Image(systemName: "link")
                    .font(.system(size: 18))
                    .frame(width: 24)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                VStack(alignment: .leading, spacing: 0) {
                    Text(count == 1 ? String(localized: "1 invite still open") : String(localized: "\(count) invites still open"))
                        .font(OpenSimmerFont.bodyMedium.weight(.medium))
                        .foregroundStyle(OpenSimmerColor.onSurface)
                    Text(count == 1 ? String(localized: "\(left) · tap to share it again") : String(localized: "Newest: \(left) · tap to share it again"))
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.outline)
            }
            .padding(.leading, 16)
            .padding(.trailing, 12)
            .padding(.vertical, 8)
            .frame(minHeight: 56)
            .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
            .contentShape(RoundedRectangle(cornerRadius: 12))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Ready

private struct ReadyStep: View {
    let state: InviteState
    let invite: Invite
    let onEvent: (InviteIntent) -> Void

    var body: some View {
        VStack(spacing: 12) {
            // White behind the code in every theme: cameras need the contrast.
            QRCodeImage(text: invite.link)
                .padding(12)
                .frame(width: 168, height: 168)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 12))
                .accessibilityLabel("QR code for the invite link")
            Text("Scan with a phone camera to join in person")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
        }
        .padding(16)
        .frame(maxWidth: .infinity)
        .background(OpenSimmerColor.primaryContainer.opacity(0.35), in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(OpenSimmerColor.primaryContainer, lineWidth: 1))

        let uses = state.inviteIsExisting ? usesLeftText(Int(invite.usesLeft)) : usesText(Int(invite.usesLeft))
        LinkCopyRow(meta: String(localized: "Joins \(householdLabel(state.inviteHouseholdName)) · \(uses)"), link: invite.link)

        if let url = URL(string: invite.link) {
            ShareLink(item: url, subject: Text("Share invite link")) {
                Label("Share link", systemImage: "square.and.arrow.up")
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.onPrimary)
                    .frame(maxWidth: .infinity)
                    .frame(minHeight: 48)
                    .background(OpenSimmerColor.primary, in: Capsule())
            }
            .buttonStyle(.plain)
        }

        if state.canEmail { EmailSection(state: state, onEvent: onEvent) }
    }
}

struct LinkCopyRow: View {
    let meta: String
    let link: String
    @State private var copied = false

    var body: some View {
        HStack(spacing: 8) {
            VStack(alignment: .leading, spacing: 0) {
                Text(meta).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text(displayLink(link))
                    .font(.system(size: 12, design: .monospaced))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                    .truncationMode(.tail)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Button {
                UIPasteboard.general.string = link
                AppHaptics.confirm()
                copied = true
            } label: {
                Label(copied ? String(localized: "Copied") : String(localized: "Copy"), systemImage: copied ? "checkmark" : "doc.on.doc")
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(copied ? OpenSimmerColor.onTertiaryContainer : OpenSimmerColor.onPrimaryContainer)
                    .padding(.leading, 10)
                    .padding(.trailing, 14)
                    .frame(height: 40)
                    .background(copied ? OpenSimmerColor.tertiaryContainer : OpenSimmerColor.primaryContainer, in: Capsule())
            }
            .buttonStyle(.plain)
        }
        .padding(EdgeInsets(top: 4, leading: 16, bottom: 4, trailing: 4))
        .frame(minHeight: 56)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        .task(id: copied) {
            guard copied else { return }
            try? await Task.sleep(for: .seconds(2))
            copied = false
        }
    }
}

private struct EmailSection: View {
    let state: InviteState
    let onEvent: (InviteIntent) -> Void

    var body: some View {
        let failed = state.emailStatus is EmailStatus.Failed
        VStack(alignment: .leading, spacing: 8) {
            Text("Or send it by email")
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            HStack(alignment: .top, spacing: 8) {
                OutlinedInput(
                    label: String(localized: "Email"),
                    text: Binding(get: { state.email }, set: { onEvent(InviteIntent.EmailChanged(value: $0)) }),
                    placeholder: String(localized: "name@example.com"),
                    enabled: !state.sending,
                    isError: failed,
                    contentType: .emailAddress,
                    keyboard: .emailAddress,
                    autocapitalize: false,
                    fill: OpenSimmerColor.surface,
                    onSubmit: { if state.canSendEmail { onEvent(InviteIntent.SendEmailClicked.shared) } }
                )
                OutlinedActionButton(
                    title: String(localized: "Send"),
                    busy: state.sending,
                    enabled: state.canSendEmail,
                    action: { onEvent(InviteIntent.SendEmailClicked.shared) }
                )
                .frame(minHeight: 56)
                .padding(.top, 8)
            }
            if let status = state.emailStatus {
                switch status.sealedType() {
                case .sent(let sentBox):
                    let sent = sentBox.value
                    StatusLine(icon: "checkmark.circle.fill", text: String(localized: "Invite sent to \(sent.to)"), color: OpenSimmerColor.tertiary)
                        .padding(.horizontal, 4)
                case .failed(let failureBox):
                    let failure = failureBox.value
                    let reason = failure.reason?.trimmingCharacters(in: CharacterSet(charactersIn: ". "))
                    StatusLine(
                        icon: "exclamationmark.circle.fill",
                        text: reason.map { String(localized: "Couldn't send the email. Mealie said: \($0). You can still share the link.") }
                            ?? String(localized: "Couldn't send the email. You can still share the link."),
                        color: OpenSimmerColor.error
                    )
                    .padding(.horizontal, 4)
                }
            }
        }
        .padding(.top, 4)
    }
}

// MARK: - Pieces

/// A sharp QR code drawn with CoreImage, black on white, scaled without smoothing.
struct QRCodeImage: View {
    let text: String

    var body: some View {
        if let image = Self.render(text) {
            Image(uiImage: image)
                .interpolation(.none)
                .resizable()
                .scaledToFit()
        } else {
            Color.white
        }
    }

    private static let context = CIContext()

    private static func render(_ text: String) -> UIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage,
              let cgImage = context.createCGImage(output, from: output.extent)
        else { return nil }
        return UIImage(cgImage: cgImage)
    }
}

struct FilledButton: View {
    let title: String
    let icon: String
    var busy = false
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if busy {
                    ProgressView().controlSize(.small).tint(OpenSimmerColor.onPrimary)
                } else {
                    Image(systemName: icon).font(.system(size: 15, weight: .semibold))
                }
                Text(title).font(OpenSimmerFont.labelLarge)
            }
            .foregroundStyle(OpenSimmerColor.onPrimary)
            .frame(maxWidth: .infinity)
            .frame(minHeight: 48)
            .background(OpenSimmerColor.primary, in: Capsule())
            .opacity(enabled || busy ? 1 : 0.45)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }
}

/// "Home household"; a name that already says "household" is left alone.
private func householdLabel(_ name: String) -> String {
    name.lowercased().hasSuffix("household") ? name : String(localized: "\(name) household")
}

private func usesText(_ count: Int) -> String {
    count == 1 ? String(localized: "1 use") : String(localized: "\(count) uses")
}

private func usesLeftText(_ count: Int) -> String {
    count == 1 ? String(localized: "1 use left") : String(localized: "\(count) uses left")
}

/// The link without its scheme and with the token shortened, as `displayLink` in InviteScreen.kt:
/// `mealie.home.lan/register?token=8f3a…c21d`.
func displayLink(_ link: String) -> String {
    let bare = link.range(of: "://").map { String(link[$0.upperBound...]) } ?? link
    guard let marker = bare.range(of: "token=") else {
        // A shared recipe's id is the end of the path instead.
        let id = bare.split(separator: "/").last ?? ""
        return id.count > 12 ? "\(bare.dropLast(id.count))\(id.prefix(4))…\(id.suffix(4))" : bare
    }
    let token = bare[marker.upperBound...]
    let short = token.count > 12 ? "\(token.prefix(4))…\(token.suffix(4))" : String(token)
    return bare[..<marker.upperBound] + short
}
