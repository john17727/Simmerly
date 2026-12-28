import SwiftUI
import Shared

/// The iPhone layout: the account hero, then every section in one scrolling column. The hero runs
/// edge to edge under the status bar, and a compact account bar replaces it once it scrolls away.
/// Mirrors profile/presentation/ProfileCompact.kt.
struct ProfileView: View {
    let state: ProfileState
    let onIntent: (ProfileIntent) -> Void
    let onWhatsNew: () -> Void

    @State private var scrollOffset: CGFloat = 0
    @State private var heroHeight: CGFloat = 0

    var body: some View {
        GeometryReader { proxy in
            let statusBar = proxy.safeAreaInsets.top
            let account = state.heroAccount
            let collapsed = account != nil && heroHeight > 0 && scrollOffset >= heroHeight - statusBar - 64
            ZStack(alignment: .top) {
                content(statusBar: statusBar)
                if let account, collapsed {
                    CollapsedProfileBar(account: account, topInset: statusBar)
                        .transition(.opacity)
                } else {
                    // Keeps the status bar legible over whatever is scrolling beneath it.
                    (account == nil ? OpenSimmerColor.background : OpenSimmerColor.primaryContainer)
                        .frame(height: statusBar)
                        .opacity(min(max(scrollOffset / max(statusBar, 1), 0), 1))
                        .allowsHitTesting(false)
                }
            }
            .animation(.easeInOut(duration: 0.2), value: collapsed)
            .ignoresSafeArea(edges: .top)
        }
        .background(OpenSimmerColor.background)
        // The title still names this screen on the back button of the screens pushed over it.
        .navigationTitle(state.account?.name ?? String(localized: "Profile"))
        .toolbarVisibility(.hidden, for: .navigationBar)
    }

    private func content(statusBar: CGFloat) -> some View {
        ScrollView {
            VStack(spacing: 28) {
                if let account = state.heroAccount {
                    ProfileHero(
                        account: account,
                        canEdit: state.isOnline,
                        onChangePhoto: { onIntent(ProfileIntent.OnEditProfileClicked.shared) },
                        topPadding: statusBar + 24
                    )
                    .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { heroHeight = $0 }
                } else {
                    ProfileTitle(loading: state.status == .Loading)
                        .padding(.horizontal, 16)
                        .padding(.top, statusBar + 12)
                }
                VStack(spacing: 28) {
                    ProfileSummary(state: state, onIntent: onIntent)
                    ForEach(state.sections, id: \.section) { entry in
                        VStack(alignment: .leading, spacing: 8) {
                            SectionHeader(section: entry.section, state: state)
                            SectionBody(
                                section: entry.section,
                                rows: entry.rowList,
                                state: state,
                                onIntent: onIntent,
                                onWhatsNew: onWhatsNew
                            )
                        }
                    }
                    Text(AppInfo.aboutLine)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.outline)
                        .frame(maxWidth: .infinity)
                }
                .padding(.horizontal, 16)
            }
            .padding(.bottom, 24)
        }
        .onScrollGeometryChange(for: CGFloat.self) { $0.contentOffset.y + $0.contentInsets.top } action: { _, offset in
            scrollOffset = offset
        }
    }
}
