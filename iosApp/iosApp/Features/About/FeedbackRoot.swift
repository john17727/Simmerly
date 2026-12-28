import SwiftUI
import Shared

/// Bridges `FeedbackViewModel` into SwiftUI, mirroring profile/presentation/SendFeedbackScreen.kt.
@MainActor
@Observable
final class FeedbackModel {
    private let vm: FeedbackViewModel
    private(set) var state: FeedbackState
    /// The note after sending or copying, built from `state.notice`.
    var snackbar: SnackbarMessage?

    init() {
        vm = OpenSimmerViewModels.shared.feedback()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.stateFlow) { [weak self] newState in
            guard let self else { return }
            let notice = newState.notice
            let changed = notice != state.notice
            state = newState
            if changed { showNotice(notice) }
        }
    }

    func send(_ intent: FeedbackIntent) {
        vm.onEvent(event: intent)
    }

    /// What "Include app and device details" adds, from this device and the synced server.
    var details: FeedbackDetails {
        FeedbackDetails(
            appVersion: AppInfo.version,
            appBuild: AppInfo.build,
            os: DeviceInfo.os,
            device: DeviceInfo.model,
            mealieVersion: state.mealieVersion,
            language: DeviceInfo.language,
            // iOS has no dynamic color, so the accent is always the one in use.
            theme: ExportedKotlinPackages.dev.juanrincon.opensimmer.about.domain.feedbackThemeLine(
                settings: state.settings,
                dynamicColorOffered: false
            )
        )
    }

    private var includedDetails: FeedbackDetails? { state.includeDetails ? details : nil }

    /// The GitHub new-issue link, prefilled with the message (and the details when included).
    var issueURL: URL? {
        URL(string: ExportedKotlinPackages.dev.juanrincon.opensimmer.about.domain.githubIssueUrl(
            kind: state.kind,
            text: state.text,
            details: includedDetails
        ))
    }

    func copy() {
        guard state.canSend else { return }
        UIPasteboard.general.string = ExportedKotlinPackages.dev.juanrincon.opensimmer.about.domain.feedbackCopyText(
            kind: state.kind,
            text: state.text,
            details: includedDetails
        )
        send(FeedbackIntent.Copied.shared)
    }

    /// The snackbar closed: by its action, or by timing out.
    func snackbarClosed() {
        if state.notice != nil { send(FeedbackIntent.NoticeDismissed.shared) }
    }

    private func showNotice(_ notice: FeedbackNotice?) {
        switch notice {
        case .Opened:
            snackbar = SnackbarMessage(
                text: String(localized: "Opened on GitHub. Your draft stays here in case you didn’t submit it."),
                actionLabel: String(localized: "Clear"),
                action: { [weak self] in self?.send(FeedbackIntent.NoticeAction.shared) }
            )
        case .Copied:
            snackbar = SnackbarMessage(
                text: String(localized: "Message and details copied. Paste them wherever you like."),
                actionLabel: String(localized: "OK"),
                action: { [weak self] in self?.send(FeedbackIntent.NoticeAction.shared) }
            )
        default:
            snackbar = nil
        }
    }
}

/// Send feedback. On iPhone a sheet closed with ×, its buttons pinned to the bottom, like the
/// Compose phone screen; on iPad pushed in the detail column, the buttons ending the content,
/// like the Compose pane.
struct FeedbackRoot: View {
    /// Set when shown as a sheet: closes it.
    var onClose: (() -> Void)? = nil
    @State private var model = FeedbackModel()
    @Environment(\.openURL) private var openURL

    var body: some View {
        Group {
            if let onClose {
                NavigationStack {
                    view(pinned: true)
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) {
                                Button(action: onClose) { Image(systemName: "xmark") }
                                    .accessibilityLabel(String(localized: "Close"))
                            }
                        }
                }
                .presentationDetents([.large])
                .presentationBackground(OpenSimmerColor.background)
            } else {
                view(pinned: false)
            }
        }
        .task { await model.activate() }
    }

    private func view(pinned: Bool) -> some View {
        FeedbackView(
            state: model.state,
            details: model.details,
            pinnedButtons: pinned,
            onEvent: model.send,
            onCopy: model.copy,
            onSend: send
        )
        .snackbar(Binding(
            get: { model.snackbar },
            set: { message in
                model.snackbar = message
                if message == nil { model.snackbarClosed() }
            }
        ))
    }

    private func send() {
        guard model.state.canSend, let url = model.issueURL else { return }
        openURL(url) { accepted in
            if accepted { model.send(FeedbackIntent.Sent.shared) }
        }
    }
}

/// What the device says about itself, for feedback reports. The iOS counterpart of
/// `rememberPlatformDetails` in core/presentation/PlatformDetails.kt.
enum DeviceInfo {
    /// "iOS 26.1" or "iPadOS 26.1".
    @MainActor static var os: String {
        "\(UIDevice.current.systemName) \(UIDevice.current.systemVersion)"
    }

    /// The hardware model, e.g. "iPhone17,1"; the simulated one in the simulator.
    static var model: String {
        if let simulated = ProcessInfo.processInfo.environment["SIMULATOR_MODEL_IDENTIFIER"] {
            return simulated
        }
        var info = utsname()
        uname(&info)
        return withUnsafeBytes(of: &info.machine) { buffer in
            String(decoding: buffer.prefix(while: { $0 != 0 }), as: UTF8.self)
        }
    }

    /// The device language in English, e.g. "English (United States)", like the rest of the report.
    static var language: String {
        let identifier = Locale.preferredLanguages.first ?? Locale.current.identifier
        return Locale(identifier: "en_US").localizedString(forIdentifier: identifier) ?? identifier
    }
}
