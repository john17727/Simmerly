import SwiftUI
import Shared

/// Profile tab shell, replacing the Compose layouts in profile/presentation/ProfileContent.kt.
/// iPhone: one scrolling column in a NavigationStack with sub-screens pushed on top.
/// iPad: NavigationSplitView with the account and section list beside the selected section.
struct ProfileTabView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.openURL) private var openURL
    @State private var model = ProfileModel()
    @State private var path: [ProfileRow] = []
    @State private var selectedSection: ProfileSection? = .device

    var body: some View {
        Group {
            if horizontalSizeClass == .regular {
                ProfileSplitView(model: model, path: $path, selectedSection: $selectedSection)
            } else {
                ProfileStackView(model: model, path: $path)
            }
        }
        .task { await model.activate() }
        .onChange(of: model.rowToOpen) { _, row in
            guard let row else { return }
            model.rowToOpen = nil
            // Replace whatever is open rather than stacking on it.
            path = [row]
            if row != .editProfile && row != .invite { selectedSection = row.section }
        }
        .onChange(of: model.webToOpen) { _, webPath in
            guard let webPath else { return }
            model.webToOpen = nil
            if let url = model.webURL(for: webPath) { openURL(url) }
        }
        .alert(
            "Sign out?",
            isPresented: Binding(
                get: { model.state.confirmSignOut },
                set: { if !$0 { model.send(ProfileIntentOnSignOutDismissed.shared) } }
            )
        ) {
            Button("Sign out", role: .destructive) { model.send(ProfileIntentOnSignOutConfirmed.shared) }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("You’ll need to sign in again. Anything saved on this device for this account is removed.")
        }
    }
}

private struct ProfileStackView: View {
    let model: ProfileModel
    @Binding var path: [ProfileRow]
    @Environment(\.openURL) private var openURL

    var body: some View {
        NavigationStack(path: $path) {
            ProfileView(
                state: model.state,
                onIntent: model.send,
                onWhatsNew: { if let url = model.whatsNewURL { openURL(url) } }
            )
            .navigationDestination(for: ProfileRow.self) { row in
                ProfileSubScreen(row: row, state: model.state)
            }
        }
    }
}

private struct ProfileSplitView: View {
    let model: ProfileModel
    @Binding var path: [ProfileRow]
    @Binding var selectedSection: ProfileSection?
    @Environment(\.openURL) private var openURL

    var body: some View {
        let state = model.state
        let sections = state.sections
        NavigationSplitView {
            ScrollView {
                VStack(spacing: 20) {
                    ProfileTop(state: state, onIntent: model.send)
                    VStack(spacing: 4) {
                        ForEach(sections, id: \.section) { entry in
                            SectionListItem(
                                section: entry.section,
                                state: state,
                                selected: entry.section == (selectedSection ?? sections.first?.section),
                                action: {
                                    selectedSection = entry.section
                                    path = []
                                }
                            )
                        }
                    }
                    Text(AppInfo.aboutLine)
                        .font(SimmerlyFont.bodySmall)
                        .foregroundStyle(SimmerlyColor.outline)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 16)
            }
            .background(SimmerlyColor.background)
            .navigationTitle(state.account?.name ?? String(localized: "Profile"))
            .navigationSplitViewColumnWidth(min: 340, ideal: 400, max: 440)
        } detail: {
            NavigationStack(path: $path) {
                let current = sections.first { $0.section == selectedSection } ?? sections.first
                ScrollView {
                    if let current {
                        VStack(alignment: .leading, spacing: 16) {
                            SectionHeader(section: current.section, state: state, prominent: true)
                            SectionBody(
                                section: current.section,
                                rows: current.rows,
                                state: state,
                                onIntent: model.send,
                                onWhatsNew: { if let url = model.whatsNewURL { openURL(url) } }
                            )
                        }
                        .padding(24)
                    }
                }
                .background(SimmerlyColor.background)
                .navigationDestination(for: ProfileRow.self) { row in
                    ProfileSubScreen(row: row, state: model.state)
                }
            }
        }
    }
}

/// A screen opened from a row. Only Appearance is built; the rest say they're coming.
struct ProfileSubScreen: View {
    let row: ProfileRow
    let state: ProfileState

    var body: some View {
        if row == .appearance {
            AppearanceRoot()
        } else {
            ComingSoonView()
                .navigationTitle(row.title(state))
                .navigationBarTitleDisplayMode(.large)
        }
    }
}

struct ComingSoonView: View {
    var body: some View {
        VStack(spacing: 8) {
            Text("Coming soon").font(SimmerlyFont.titleMedium)
            Text("This screen isn’t ready yet. It will open here when it’s designed.")
                .font(SimmerlyFont.bodyMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
        .padding(16)
        .background(SimmerlyColor.background)
    }
}
