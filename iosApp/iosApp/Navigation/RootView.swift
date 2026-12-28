import Kingfisher
import SwiftUI
import Shared

@MainActor
@Observable
final class RootModel {
    private let vm: AuthNavigationViewModel
    private(set) var route: AuthRoute
    /// The server whose sign-in is open over the signed-in app, for Switch server.
    private(set) var switchTarget: ServerInfo?
    /// Counts finished switches. The session stays signed in across one, so the route doesn't
    /// change: this is what starts the app over with the new server's data.
    private(set) var sessionsReplaced = 0

    init() {
        vm = OpenSimmerViewModels.shared.authNavigation()
        route = vm.isAuthenticated.enumValue
        switchTarget = vm.switchTarget.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        let target = Task { [weak self] in
            guard let flow = self?.vm.switchTarget else { return }
            await observeFlow(flow) { [weak self] server in self?.switchTarget = server }
        }
        let replaced = Task { [weak self] in
            guard let flow = self?.vm.sessionReplaced else { return }
            await observeFlow(flow) { [weak self] _ in
                guard let self else { return }
                Self.clearImages()
                sessionsReplaced += 1
            }
        }
        await withTaskCancellationHandler {
            await observeFlow(vm.isAuthenticated) { [weak self] route in
                guard let self else { return }
                // Photos from the account that just left shouldn't show for the next one.
                if route == .Login && self.route != .Login { Self.clearImages() }
                self.route = route
            }
        } onCancel: {
            target.cancel()
            replaced.cancel()
        }
        target.cancel()
        replaced.cancel()
    }

    /// Closes the switch sign-in, leaving the app as it was.
    func cancelSwitch() {
        vm.cancelSwitch()
    }

    private static func clearImages() {
        KingfisherManager.shared.cache.clearMemoryCache()
        KingfisherManager.shared.cache.clearDiskCache()
    }
}

struct RootView: View {
    @State private var model = RootModel()
    // InitialLoad -> App isn't driven by AuthRoute (AuthNavigationViewModel maps Authenticated
    // to .initialLoad, never .app) — it's a one-shot transition triggered by InitialLoadViewModel
    // finishing, mirroring the onLoadComplete callback in the Compose nav graph.
    @State private var initialLoadComplete = false

    var body: some View {
        Group {
            switch model.route {
            case .Splash:
                SplashView()
            case .Login:
                WelcomeRoot()
            case .InitialLoad:
                if initialLoadComplete {
                    MainView()
                } else {
                    // A load can finish after its own failed requests ended the session; marking
                    // it complete then would skip the load on the next sign-in.
                    InitialLoadRoot(onLoadComplete: {
                        if model.route == .InitialLoad { initialLoadComplete = true }
                    })
                }
            case .App:
                MainView()
            }
        }
        // Switch server: the new server's sign-in opens over the app, which stays signed in to the
        // old one until that sign-in succeeds. Closing it (or a sign-out meanwhile) drops it again.
        .fullScreenCover(isPresented: Binding(
            get: { model.switchTarget != nil && model.route == .InitialLoad },
            set: { if !$0 { model.cancelSwitch() } }
        )) {
            WelcomeRoot()
        }
        .task { await model.activate() }
        .onChange(of: model.route) { _, newRoute in
            if newRoute != .InitialLoad {
                initialLoadComplete = false
            }
        }
        .onChange(of: model.sessionsReplaced) {
            // Signed in to the new server: load its data from the start.
            initialLoadComplete = false
        }
    }
}
