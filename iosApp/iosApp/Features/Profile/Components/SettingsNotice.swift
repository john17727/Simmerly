import SwiftUI

/// A banner card for settings screens: neutral (offline, view only, SSO note) or error (save
/// failed), with an optional text action. Mirrors components/SettingsNotice.kt.
struct SettingsNotice: View {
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
                .foregroundStyle(isError ? OpenSimmerColor.error : OpenSimmerColor.onSurfaceVariant)
                .padding(.top, 2)
            VStack(alignment: .leading, spacing: 2) {
                if let title {
                    Text(title).font(OpenSimmerFont.bodyMedium.weight(.semibold)).foregroundStyle(OpenSimmerColor.onSurface)
                }
                Text(message)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(title != nil ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if let action {
                Button(action.0, action: action.1)
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(isError ? OpenSimmerColor.error : OpenSimmerColor.primary)
            }
        }
        .padding(EdgeInsets(top: 12, leading: 16, bottom: 12, trailing: action != nil ? 8 : 16))
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(isError ? OpenSimmerColor.errorContainer.opacity(0.5) : OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }
}
