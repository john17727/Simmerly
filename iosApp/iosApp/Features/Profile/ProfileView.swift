import SwiftUI
import Shared

/// The iPhone layout: the account, then every section in one scrolling column.
/// Mirrors profile/presentation/ProfileCompact.kt.
struct ProfileView: View {
    let state: ProfileState
    let onIntent: (ProfileIntent) -> Void
    let onWhatsNew: () -> Void

    var body: some View {
        ScrollView {
            VStack(spacing: 28) {
                ProfileTop(state: state, onIntent: onIntent)
                ForEach(state.sections, id: \.section) { entry in
                    VStack(alignment: .leading, spacing: 8) {
                        SectionHeader(section: entry.section, state: state)
                        SectionBody(
                            section: entry.section,
                            rows: entry.rows,
                            state: state,
                            onIntent: onIntent,
                            onWhatsNew: onWhatsNew
                        )
                    }
                }
                Text(AppInfo.aboutLine)
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.outline)
                    .frame(maxWidth: .infinity)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 24)
        }
        .background(SimmerlyColor.background)
        .navigationTitle(state.account?.name ?? String(localized: "Profile"))
        .navigationBarTitleDisplayMode(.large)
    }
}
