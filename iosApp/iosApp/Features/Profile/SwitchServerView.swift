import SwiftUI
import Shared

/// The current server, the address of the next one and Continue; then "Switch to <host>?" in a
/// sheet. Mirrors SwitchServerScreen in profile/presentation/SwitchServerScreen.kt.
struct SwitchServerView: View {
    let state: SwitchServerState
    let onEvent: (SwitchServerIntent) -> Void
    let inSheet: Bool
    let onClose: () -> Void

    @FocusState private var addressFocused: Bool

    var body: some View {
        Group {
            if inSheet {
                NavigationStack {
                    form
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) {
                                Button(action: onClose) { Image(systemName: "xmark") }
                                    .accessibilityLabel(String(localized: "Close, stay on \(state.currentHost)"))
                            }
                        }
                }
                .presentationSizing(.form)
            } else {
                form
            }
        }
        .sheet(isPresented: Binding(
            get: { state.confirming },
            set: { if !$0 { onEvent(SwitchServerIntent.OnConfirmBack.shared) } }
        )) {
            SwitchConfirmSheet(state: state, onEvent: onEvent)
        }
    }

    private var form: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                CurrentServerCard(state: state)
                VStack(alignment: .leading, spacing: 8) {
                    Text("Which server next?")
                        .font(OpenSimmerFont.titleLarge)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                    Text("OpenSimmer uses one Mealie server at a time. You stay signed in to \(state.currentHost) until you’ve signed in to the new one.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.horizontal, 4)
                addressField
                SettingsNotice(
                    icon: "laptopcomputer.and.iphone",
                    body: String(localized: "When you switch, recipes and lists saved on this device for \(state.currentHost) are removed. Device settings like appearance and reminders stay.")
                )
                Button {
                    onEvent(SwitchServerIntent.OnContinue.shared)
                } label: {
                    Text(isChecking ? String(localized: "Checking…") : String(localized: "Continue"))
                }
                .buttonStyle(SignInButtonStyle(kind: .filled))
                .disabled(!state.canContinue)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 24)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(OpenSimmerColor.background)
        .navigationTitle("Switch server")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { if state.address.isEmpty { addressFocused = true } }
    }

    private var isChecking: Bool {
        if case .checking = state.phase.sealedType() { return true }
        return false
    }

    private var isError: Bool {
        switch state.phase.sealedType() {
        case .same, .unreachable: return true
        default: return false
        }
    }

    private var addressField: some View {
        VStack(alignment: .leading, spacing: 4) {
            SignInField(
                label: "Server Address",
                systemImage: "server.rack",
                isEmpty: state.address.isEmpty,
                isError: isError
            ) {
                TextField(
                    "recipes.example.com",
                    text: Binding(
                        get: { state.address },
                        set: { onEvent(SwitchServerIntent.OnAddressChanged(value: $0)) }
                    )
                )
                .textContentType(.URL)
                .keyboardType(.URL)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .focused($addressFocused)
                .submitLabel(.go)
                .onSubmit {
                    onEvent(state.canContinue ? SwitchServerIntent.OnContinue.shared : SwitchServerIntent.OnCheckNow.shared)
                }
            } trailing: {
                if isChecking {
                    ProgressView().controlSize(.small)
                }
            }
            addressHelp
                .font(OpenSimmerFont.bodySmall)
                .padding(.horizontal, 16)
                .accessibilityAddTraits(.updatesFrequently)
        }
    }

    @ViewBuilder
    private var addressHelp: some View {
        switch state.phase.sealedType() {
        case .start:
            Text("Your Mealie address, like recipes.example.com")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        case .checking:
            Text("Looking for Mealie…")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        case .found(let foundBox):
            Label("Mealie \(foundBox.value.server.version) found", systemImage: "checkmark.circle.fill")
                .foregroundStyle(SignInColor.sage)
        case .same:
            Label("You’re already signed in to this server", systemImage: "exclamationmark.circle.fill")
                .foregroundStyle(OpenSimmerColor.error)
        case .unreachable:
            Label("Can't reach Mealie at this address", systemImage: "exclamationmark.circle.fill")
                .foregroundStyle(OpenSimmerColor.error)
        }
    }
}

private struct CurrentServerCard: View {
    let state: SwitchServerState

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: "checkmark.icloud")
                .font(.system(size: 20))
                .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
                .frame(width: 44, height: 44)
                .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 12))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text("Signed in now")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text(state.currentHost)
                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                    .truncationMode(.middle)
                if let account {
                    Text(account)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(16)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        .accessibilityElement(children: .combine)
    }

    private var account: String? {
        if state.accountName.isEmpty { return nil }
        if state.householdName.isEmpty { return state.accountName }
        return String(localized: "\(state.accountName) · \(state.householdName) household")
    }
}

/// "Switch to <host>?": what this device drops once the new sign-in succeeds.
private struct SwitchConfirmSheet: View {
    let state: SwitchServerState
    let onEvent: (SwitchServerIntent) -> Void

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Image(systemName: "arrow.left.arrow.right")
                    .font(.system(size: 24))
                    .foregroundStyle(OpenSimmerColor.error)
                    .accessibilityHidden(true)
                Text("Switch to \(state.targetHost)?")
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .multilineTextAlignment(.center)
                VStack(alignment: .leading, spacing: 12) {
                    paragraph(String(localized: "Once you sign in there, OpenSimmer signs you out of \(state.currentHost) and removes what it saved on this device for it:"))
                    VStack(alignment: .leading, spacing: 6) {
                        if let saved = state.footprint, saved.count > 0 {
                            item("arrow.down.circle", offlineLine(saved))
                        }
                        item("clock.arrow.circlepath", String(localized: "Cached lists, meal plans and profile"))
                    }
                    .padding(.leading, 4)
                    paragraph(String(localized: "Nothing on either server changes. You can switch back any time."))
                }
                HStack(spacing: 8) {
                    Spacer()
                    Button("Cancel") { onEvent(SwitchServerIntent.OnConfirmBack.shared) }
                    Button("Go to sign in") { onEvent(SwitchServerIntent.OnGoToSignIn.shared) }
                        .buttonStyle(.borderedProminent)
                        .buttonBorderShape(.capsule)
                        .tint(OpenSimmerColor.primary)
                }
                .font(OpenSimmerFont.labelLarge)
            }
            .padding(24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(OpenSimmerColor.surfaceContainerLow)
        .presentationDetents([.medium, .large])
        .presentationSizing(.form)
    }

    private func offlineLine(_ saved: OfflineFootprint) -> String {
        let size = ExportedKotlinPackages.dev.juanrincon.opensimmer.offline.domain.formatBytes(bytes: saved.bytes)
        return saved.count == 1
            ? String(localized: "1 offline recipe, \(size)")
            : String(localized: "\(Int(saved.count)) offline recipes, \(size)")
    }

    private func paragraph(_ text: String) -> some View {
        Text(text)
            .font(OpenSimmerFont.bodyMedium)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func item(_ icon: String, _ text: String) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Image(systemName: icon)
                .font(.system(size: 16))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .accessibilityHidden(true)
            Text(text)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
    }
}
