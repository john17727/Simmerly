import SwiftUI
import Shared

extension ProfileState {
    /// The account to put in the hero; none while the first load runs or after it fails.
    var heroAccount: ProfileAccount? { status == .Error ? nil : account }
}

/// The pale step of the primary container: the middle of the hero gradient and the collapsed bar.
@MainActor private var heroTint: Color { OpenSimmerColor.primaryContainer.mix(with: OpenSimmerColor.background, by: 0.6) }

/// The account block that opens the Profile screen: a large photo with a change-photo button, the
/// name, the username line and the household, centered on a gradient that fades into `fadeTo`.
/// Mirrors profile/presentation/components/ProfileHero.kt.
struct ProfileHero: View {
    let account: ProfileAccount
    let canEdit: Bool
    let onChangePhoto: () -> Void
    var fadeTo: Color = OpenSimmerColor.background
    var topPadding: CGFloat = 48

    var body: some View {
        VStack(spacing: 12) {
            photo
            VStack(spacing: 2) {
                Text(account.name)
                    .font(OpenSimmerFont.headlineLarge)
                    .foregroundStyle(OpenSimmerColor.onBackground)
                    .lineLimit(1)
                    .accessibilityAddTraits(.isHeader)
                HandleLine(account: account)
            }
            if !account.householdName.isEmpty { HouseholdChip(name: account.householdName) }
        }
        .frame(maxWidth: .infinity)
        .padding(.top, topPadding)
        .padding(.horizontal, 16)
        .padding(.bottom, 24)
        .background(
            LinearGradient(
                stops: [
                    .init(color: OpenSimmerColor.primaryContainer, location: 0),
                    .init(color: heroTint, location: 0.55),
                    .init(color: fadeTo, location: 1),
                ],
                startPoint: .top,
                endPoint: .bottom
            )
        )
    }

    /// The 120pt photo in its ring, with the camera button on its lower corner.
    private var photo: some View {
        ProfileAvatar(account: account, size: 120)
            .padding(4)
            .background(OpenSimmerColor.background, in: Circle())
            .shadow(color: OpenSimmerColor.onPrimaryContainer.opacity(0.16), radius: 12, y: 8)
            .overlay(alignment: .bottomTrailing) {
                Button(action: onChangePhoto) {
                    Image(systemName: "camera.fill")
                        .font(.system(size: 13))
                        .foregroundStyle(OpenSimmerColor.onPrimary)
                        .frame(width: 30, height: 30)
                        .background(OpenSimmerColor.primary, in: Circle())
                        .padding(3)
                        .background(OpenSimmerColor.background, in: Circle())
                        // A 48pt target around the 36pt button.
                        .frame(width: 48, height: 48)
                        .contentShape(Circle())
                }
                .buttonStyle(.plain)
                .disabled(!canEdit)
                .offset(x: 2, y: 2)
                .accessibilityLabel("Change photo")
            }
    }
}

/// The compact account bar that takes the hero's place once it has scrolled away.
struct CollapsedProfileBar: View {
    let account: ProfileAccount
    /// Space above the account row, for the status bar when the bar runs under it.
    var topInset: CGFloat = 0
    var horizontalPadding: CGFloat = 16
    var cornerRadius: CGFloat = 0

    var body: some View {
        HStack(spacing: 12) {
            ProfileAvatar(account: account, size: 36)
                .padding(2)
                .background(OpenSimmerColor.background, in: Circle())
            VStack(alignment: .leading, spacing: 0) {
                Text(account.name)
                    .font(OpenSimmerFont.titleLarge)
                    .foregroundStyle(OpenSimmerColor.onBackground)
                    .lineLimit(1)
                HandleLine(account: account)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, horizontalPadding)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
        .padding(.top, topInset)
        .background {
            UnevenRoundedRectangle(bottomLeadingRadius: cornerRadius, bottomTrailingRadius: cornerRadius)
                .fill(heroTint)
                .shadow(color: .black.opacity(0.06), radius: 3, y: 2)
                // The phone's square bar fills past any side insets, as the hero behind it does.
                .ignoresSafeArea(edges: cornerRadius == 0 ? .horizontal : [])
        }
        .overlay(alignment: .bottom) {
            Rectangle()
                .fill(OpenSimmerColor.primaryContainer)
                .frame(height: 1)
                .padding(.horizontal, cornerRadius)
        }
        .accessibilityElement(children: .combine)
    }
}

/// The plain screen title that stands in for the hero when there is no account to show.
struct ProfileTitle: View {
    let loading: Bool

    var body: some View {
        HStack {
            Text("Profile")
                .font(OpenSimmerFont.headlineLarge)
                .accessibilityAddTraits(.isHeader)
            Spacer()
            if loading { ProgressView().accessibilityLabel("Loading your profile") }
        }
    }
}

private struct HandleLine: View {
    let account: ProfileAccount

    var body: some View {
        Text(account.isAdmin ? "\(account.handle) · \(String(localized: "Admin"))" : account.handle)
            .font(OpenSimmerFont.bodyMedium)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .lineLimit(1)
    }
}

private struct HouseholdChip: View {
    let name: String

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: ProfileSection.Household.icon).font(.system(size: 12))
            Text(name).font(OpenSimmerFont.labelMedium).lineLimit(1)
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 3)
        .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
        .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.tertiary, lineWidth: 1))
    }
}
