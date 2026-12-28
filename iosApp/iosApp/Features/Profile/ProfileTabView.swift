import SwiftUI
import Shared

/// Profile tab shell, replacing the Compose layouts in profile/presentation/ProfileContent.kt.
/// iPhone: one scrolling column in a NavigationStack with sub-screens pushed on top.
/// iPad: NavigationSplitView with the account and section list beside the selected section.
struct ProfileTabView: View {
    /// A row to open, asked for from another tab. Cleared through `onRequestHandled`.
    var request: ProfileRow?
    var onRequestHandled: () -> Void = {}
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.openURL) private var openURL
    @State private var model = ProfileModel()
    @State private var path: [ProfileRow] = []
    @State private var selectedSection: ProfileSection? = .Device
    /// Invite opens over the profile, as a sheet, rather than being pushed like the other rows.
    @State private var showInvite = false
    /// Switch server is a sheet on iPad and a pushed screen on iPhone, as in the Compose layouts.
    @State private var showSwitchServer = false
    /// Send feedback is a sheet on iPhone and pushed in the detail column on iPad, as in the
    /// Compose layouts (a full-window screen on phones, the pane on tablets).
    @State private var showFeedback = false

    var body: some View {
        Group {
            if horizontalSizeClass == .regular {
                ProfileSplitView(model: model, path: $path, selectedSection: $selectedSection)
            } else {
                ProfileStackView(model: model, path: $path)
            }
        }
        .task { await model.activate() }
        .onChange(of: request, initial: true) { _, row in
            guard let row else { return }
            onRequestHandled()
            model.rowToOpen = row
        }
        .onChange(of: model.rowToOpen) { _, row in
            guard let row else { return }
            model.rowToOpen = nil
            if row == .Invite {
                showInvite = true
                return
            }
            if row == .SwitchServer && horizontalSizeClass == .regular {
                showSwitchServer = true
                return
            }
            if row == .SendFeedback && horizontalSizeClass != .regular {
                showFeedback = true
                return
            }
            // Replace whatever is open rather than stacking on it.
            path = [row]
            if row != .EditProfile && row != .Invite { selectedSection = row.section }
        }
        .onChange(of: model.webToOpen) { _, webPath in
            guard let webPath else { return }
            model.webToOpen = nil
            if let url = model.webURL(for: webPath) { openURL(url) }
        }
        // A new model each time it's presented, so every opening starts over at setup.
        .sheet(isPresented: $showInvite) {
            InviteRoot(onClose: { showInvite = false })
        }
        .sheet(isPresented: $showSwitchServer) {
            SwitchServerRoot(inSheet: true, onClose: { showSwitchServer = false })
        }
        .sheet(isPresented: $showFeedback) {
            FeedbackRoot(onClose: { showFeedback = false })
        }
        .sheet(isPresented: Binding(
            get: { model.state.confirmSignOut },
            set: { if !$0 { model.send(ProfileIntent.OnSignOutDismissed.shared) } }
        )) {
            if let signOut = model.state.signOut {
                SignOutSheet(
                    signOut: signOut,
                    onConfirm: { model.send(ProfileIntent.OnSignOutConfirmed.shared) },
                    onDismiss: { model.send(ProfileIntent.OnSignOutDismissed.shared) },
                    // On iPad the API-token note links to Edit profile, where tokens are deleted.
                    onEditProfile: horizontalSizeClass == .regular ? {
                        model.send(ProfileIntent.OnSignOutDismissed.shared)
                        model.send(ProfileIntent.OnEditProfileClicked.shared)
                    } : nil
                )
            }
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
                ProfileSubScreen(row: row, model: model)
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
        GeometryReader { proxy in
            // The same break as the Compose layouts: desktop-sized windows tint the list pane.
            splitView(state: state, sections: sections, wide: proxy.size.width >= 1000)
        }
    }

    private func splitView(state: ProfileState, sections: [ProfileSectionUi], wide: Bool) -> some View {
        NavigationSplitView {
            ProfileListPane(
                state: state,
                sections: sections,
                selected: selectedSection ?? sections.first?.section,
                tinted: wide,
                onSelect: {
                    selectedSection = $0
                    path = []
                },
                onIntent: model.send
            )
            .navigationSplitViewColumnWidth(min: 340, ideal: wide ? 440 : 400, max: 440)
        } detail: {
            NavigationStack(path: $path) {
                let current = sections.first { $0.section == selectedSection } ?? sections.first
                ScrollView {
                    if let current {
                        VStack(alignment: .leading, spacing: 16) {
                            SectionHeader(section: current.section, state: state, prominent: true)
                            SectionBody(
                                section: current.section,
                                rows: current.rowList,
                                state: state,
                                onIntent: model.send,
                                onWhatsNew: { if let url = model.whatsNewURL { openURL(url) } }
                            )
                        }
                        .padding(24)
                    }
                }
                .background(OpenSimmerColor.background)
                .navigationDestination(for: ProfileRow.self) { row in
                    ProfileSubScreen(row: row, model: model)
                }
            }
        }
    }
}

/// The iPad and unfolded list column: the hero card, account actions and section list, with the
/// compact account bar once the hero scrolls away.
private struct ProfileListPane: View {
    let state: ProfileState
    let sections: [ProfileSectionUi]
    let selected: ProfileSection?
    let tinted: Bool
    let onSelect: (ProfileSection) -> Void
    let onIntent: (ProfileIntent) -> Void

    @State private var scrollOffset: CGFloat = 0
    @State private var heroHeight: CGFloat = 0

    var body: some View {
        let fill = tinted ? OpenSimmerColor.surfaceContainerLow : OpenSimmerColor.background
        let account = state.heroAccount
        let collapsed = account != nil && heroHeight > 0 && scrollOffset >= heroHeight - 64
        GeometryReader { proxy in
            list(account: account, fill: fill)
                // Runs up under the navigation bar so nothing shows above it as the list scrolls.
                .overlay(alignment: .top) {
                    if let account, collapsed {
                        CollapsedProfileBar(account: account, topInset: proxy.safeAreaInsets.top, cornerRadius: 16)
                            .padding(.horizontal, tinted ? 0 : 16)
                            .ignoresSafeArea(edges: .top)
                            .transition(.opacity)
                    }
                }
        }
        .animation(.easeInOut(duration: 0.2), value: collapsed)
        .background(fill)
        // The hero names the screen; the bar stays for the sidebar button.
        .navigationTitle("")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func list(account: ProfileAccount?, fill: Color) -> some View {
        ScrollView {
            VStack(spacing: 20) {
                if let account {
                    ProfileHero(
                        account: account,
                        canEdit: state.isOnline,
                        onChangePhoto: { onIntent(ProfileIntent.OnEditProfileClicked.shared) },
                        fadeTo: fill
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 24))
                    .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { heroHeight = $0 }
                } else {
                    ProfileTitle(loading: state.status == .Loading)
                }
                ProfileSummary(state: state, onIntent: onIntent)
                Rectangle().fill(OpenSimmerColor.outlineVariant).frame(height: 1)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Settings")
                        .font(OpenSimmerFont.labelMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.leading, 4)
                        .padding(.bottom, 4)
                    ForEach(sections, id: \.section) { entry in
                        SectionListItem(
                            section: entry.section,
                            state: state,
                            selected: entry.section == selected,
                            action: { onSelect(entry.section) }
                        )
                    }
                }
                Text(AppInfo.aboutLine)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.outline)
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 16)
        }
        .onScrollGeometryChange(for: CGFloat.self) { $0.contentOffset.y + $0.contentInsets.top } action: { _, offset in
            scrollOffset = offset
        }
    }
}

/// A screen opened from a row. Rows whose screen isn't built yet say it's coming.
struct ProfileSubScreen: View {
    let row: ProfileRow
    let model: ProfileModel

    var body: some View {
        let state = model.state
        switch row {
        case .Appearance:
            AppearanceRoot()
        case .Amounts:
            AmountsRoot()
        case .StartScreen:
            StartScreenRoot()
        case .EditProfile:
            EditProfileRoot()
        case .Reminders:
            RemindersRoot()
        case .OfflineRecipes:
            OfflineRecipesRoot()
        case .HouseholdSettings:
            HouseholdSettingsRoot()
        case .GroupSettings:
            GroupSettingsRoot()
        case .ServerStatus:
            // Switch server opens the way it does from its own row.
            ServerDetailsRoot(onSwitchServer: { model.rowToOpen = .SwitchServer })
        case .SwitchServer:
            PoppingSwitchServer()
        case .SendFeedback:
            FeedbackRoot()
        case .Licenses:
            LicensesRoot()
        case .Members:
            // Invite and the Mealie website open the way they do from the Profile rows.
            MembersRoot(
                onInvite: { model.rowToOpen = .Invite },
                onOpenWeb: { model.webToOpen = $0 }
            )
        default:
            ComingSoonView()
                .navigationTitle(row.title(state))
                .navigationBarTitleDisplayMode(.large)
        }
    }
}

/// Switch server pushed on a stack: closing it pops back to the profile.
private struct PoppingSwitchServer: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        SwitchServerRoot(onClose: { dismiss() })
    }
}

struct ComingSoonView: View {
    var body: some View {
        VStack(spacing: 8) {
            Text("Coming soon").font(OpenSimmerFont.titleMedium)
            Text("This screen isn’t ready yet. It will open here when it’s designed.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        .padding(16)
        .background(OpenSimmerColor.background)
    }
}
