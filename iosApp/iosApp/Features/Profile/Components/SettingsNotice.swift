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
