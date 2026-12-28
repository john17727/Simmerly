import SwiftUI
import Shared

/// An outlined text field with its label on the top border, an error state, a help or error
/// line under it, and optional `@` prefix, lock (managed elsewhere) and show/hide for passwords.
/// The iOS counterpart of the `OutlinedTextField`s in EditProfileScreen.kt.
///
/// Pass `supporting:` with its label, never as a trailing closure: the no-supporting initializer
/// below takes `onSubmit` last, so a trailing closure binds there and is silently never drawn.
struct OutlinedInput<Supporting: View>: View {
    let label: String
    @Binding var text: String
    var placeholder: String? = nil
    var prefix: String? = nil
    /// A unit after the text, like "kcal".
    var suffix: String? = nil
    /// Starts this many lines tall and grows with the text; nil for a single line.
    var minLines: Int? = nil
    var enabled = true
    /// Filled grey with a lock: the value belongs to the SSO or LDAP provider.
    var locked = false
    var secure = false
    var error: String? = nil
    /// Draws the error outline without an error line (the caller supplies its own).
    var isError = false
    var help: String? = nil
    var contentType: UITextContentType? = nil
    var keyboard: UIKeyboardType = .default
    var autocapitalize = true
    /// The fill behind the label, so it can sit on the border over any background.
    var fill: Color = OpenSimmerColor.background
    var onSubmit: () -> Void = {}
    @ViewBuilder var supporting: Supporting

    @State private var revealed = false

    var body: some View {
        let showError = error != nil || isError
        let border = showError ? OpenSimmerColor.error : (locked ? OpenSimmerColor.outlineVariant : OpenSimmerColor.outline)
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                if let prefix {
                    Text(prefix).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                field
                    .font(OpenSimmerFont.bodyLarge)
                    .foregroundStyle(locked ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
                    .textContentType(contentType)
                    .keyboardType(keyboard)
                    .textInputAutocapitalization(autocapitalize ? .sentences : .never)
                    .autocorrectionDisabled(!autocapitalize || secure)
                    .submitLabel(.done)
                    .onSubmit(onSubmit)
                if let suffix {
                    Text(suffix).font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                if showError {
                    Image(systemName: "exclamationmark.circle.fill").foregroundStyle(OpenSimmerColor.error)
                } else if locked {
                    Image(systemName: "lock.fill").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                if secure {
                    Button { revealed.toggle() } label: {
                        Image(systemName: revealed ? "eye.slash" : "eye")
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .frame(width: 32, height: 32)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(revealed ? "Hide password" : "Show password")
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, minLines == nil ? 0 : 16)
            .frame(minHeight: 56)
            .background(locked ? OpenSimmerColor.surfaceContainerHigh : Color.clear, in: RoundedRectangle(cornerRadius: 4))
            .overlay(RoundedRectangle(cornerRadius: 4).strokeBorder(border, lineWidth: showError ? 2 : 1))
            .overlay(alignment: .topLeading) {
                Text(label)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(showError ? OpenSimmerColor.error : OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
                    .background(fill)
                    .padding(.leading, 12)
                    .offset(y: -8)
            }
            .disabled(!enabled)
            .opacity(enabled || locked ? 1 : 0.6)
            Group {
                if let error {
                    Text(error).foregroundStyle(OpenSimmerColor.error)
                } else if let help {
                    Text(help).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .font(OpenSimmerFont.bodySmall)
            .padding(.horizontal, 16)
            supporting.padding(.horizontal, 16)
        }
        .padding(.top, 8)
    }

    @ViewBuilder
    private var field: some View {
        if secure && !revealed {
            SecureField(placeholder ?? "", text: $text)
        } else if let minLines {
            TextField(placeholder ?? "", text: $text, axis: .vertical).lineLimit(minLines...)
        } else {
            TextField(placeholder ?? "", text: $text)
        }
    }
}

extension OutlinedInput where Supporting == EmptyView {
    init(
        label: String,
        text: Binding<String>,
        placeholder: String? = nil,
        prefix: String? = nil,
        suffix: String? = nil,
        minLines: Int? = nil,
        enabled: Bool = true,
        locked: Bool = false,
        secure: Bool = false,
        error: String? = nil,
        isError: Bool = false,
        help: String? = nil,
        contentType: UITextContentType? = nil,
        keyboard: UIKeyboardType = .default,
        autocapitalize: Bool = true,
        fill: Color = OpenSimmerColor.background,
        onSubmit: @escaping () -> Void = {}
    ) {
        self.init(
            label: label, text: text, placeholder: placeholder, prefix: prefix, suffix: suffix, minLines: minLines, enabled: enabled,
            locked: locked, secure: secure, error: error, isError: isError, help: help,
            contentType: contentType, keyboard: keyboard, autocapitalize: autocapitalize,
            fill: fill, onSubmit: onSubmit, supporting: { EmptyView() }
        )
    }
}

/// An outlined pill button with an optional leading icon, or a spinner while `busy`.
struct OutlinedActionButton: View {
    let title: String
    var icon: String? = nil
    var busy = false
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if busy {
                    ProgressView().controlSize(.small)
                } else if let icon {
                    Image(systemName: icon).font(.system(size: 14, weight: .semibold))
                }
                Text(title).font(OpenSimmerFont.labelLarge)
            }
            .foregroundStyle(OpenSimmerColor.primary)
            .padding(.leading, icon != nil || busy ? 12 : 24)
            .padding(.trailing, icon != nil || busy ? 16 : 24)
            .frame(height: 40)
            .overlay(Capsule().strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.45)
    }
}

extension EditProfileState {
    /// The avatar's view of the form: the photo, or initials while there's none.
    var account: ProfileAccount {
        ProfileAccount(name: fullName, handle: username, initials: initials, image: image, isAdmin: false, householdName: "")
    }
}

extension SignInMethod {
    /// Who manages the account's username, email and password, as the managed-elsewhere notes name it.
    var providerLabel: String {
        switch self.sealedType() {
        case .mealie: return ""
        case .oidc(let oidcBox):
            let oidc = oidcBox.value
            return oidc.provider.isEmpty ? String(localized: "single sign-on") : String(localized: "\(oidc.provider) (OIDC)")
        case .ldap: return String(localized: "LDAP")
        case .reverseProxy: return String(localized: "your sign-in proxy")
        }
    }
}
