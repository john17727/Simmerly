import Shared
import SwiftUI
import WebKit

/// The recipe's page, opened on this device. Importing sends the server what is on screen.
///
/// The page gets no way into the app, and only web addresses open. Its HTML is read when the
/// person asks for it. Mirrors ImportBrowserScreen.kt.
struct ImportBrowserView: View {
    let url: String
    let canImport: Bool
    let onImport: (_ html: String, _ url: String) -> Void
    let onClose: () -> Void

    @State private var page: WebPage
    @State private var isCapturing = false
    @State private var snackbar: SnackbarMessage?
    @Environment(\.horizontalSizeClass) private var sizeClass

    init(url: String, canImport: Bool, onImport: @escaping (String, String) -> Void, onClose: @escaping () -> Void) {
        self.url = url
        self.canImport = canImport
        self.onImport = onImport
        self.onClose = onClose
        let opener = SamePageDecider()
        let page = WebPage(navigationDecider: opener)
        opener.page = page
        _page = State(initialValue: page)
    }

    private var address: String { page.url?.absoluteString ?? url }
    private var hint: String {
        String(localized: "Sign in or close pop-ups first if the site asks. Import when you can see the recipe.")
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if sizeClass == .regular {
                    ImportFootnote(icon: "info.circle", text: hint)
                        .padding(.horizontal, 20)
                        .padding(.vertical, 10)
                        .background(OpenSimmerColor.surfaceContainer)
                }
                WebView(page)
                    .webViewBackForwardNavigationGestures(.enabled)
                    .overlay(alignment: .top) {
                        if page.isLoading {
                            ProgressView(value: page.estimatedProgress).progressViewStyle(.linear)
                        }
                    }
            }
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if sizeClass != .regular {
                    ImportFooter(
                        note: hint,
                        label: String(localized: "Import this page"),
                        icon: "square.and.arrow.down",
                        enabled: canImport && !isCapturing,
                        action: capture
                    )
                    .padding(.top, 12)
                    .background(OpenSimmerColor.surface)
                }
            }
            .navigationTitle(ImportSourceText(link: address).title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close page", systemImage: "xmark", action: onClose)
                }
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button("Go back", systemImage: "chevron.backward") {
                        if let item = page.backForwardList.backList.last { page.load(item) }
                    }
                    .disabled(page.backForwardList.backList.isEmpty)
                    Button("Reload page", systemImage: "arrow.clockwise") {
                        // Nothing to reload when the first load failed.
                        if page.url == nil { load() } else { page.reload() }
                    }
                }
                if sizeClass == .regular {
                    ToolbarSpacer(.fixed, placement: .topBarTrailing)
                    ToolbarItem(placement: .topBarTrailing) {
                        Button("Import this page", action: capture)
                            .buttonStyle(.glassProminent)
                            .disabled(!canImport || isCapturing)
                    }
                }
            }
            .snackbar($snackbar)
        }
        .tint(OpenSimmerColor.primary)
        .onAppear { if page.url == nil { load() } }
    }

    private func load() {
        // Nearly every site answers on https too, so a plain http link is opened securely.
        var secure = url
        if let range = secure.range(of: "http://", options: [.anchored, .caseInsensitive]) {
            secure.replaceSubrange(range, with: "https://")
        }
        if let target = URL(string: secure) { page.load(URLRequest(url: target)) }
    }

    private func capture() {
        isCapturing = true
        Task {
            let html = try? await page.callJavaScript("return document.documentElement.outerHTML") as? String
            isCapturing = false
            if let html, !html.isEmpty {
                onImport(html, address)
            } else {
                snackbar = SnackbarMessage(text: String(localized: "Couldn’t read this page. Reload it and try again."))
            }
        }
    }
}

/// Keeps links that want a new window in this one, and links into other apps closed.
@MainActor
private final class SamePageDecider: WebPage.NavigationDeciding {
    weak var page: WebPage?

    func decidePolicy(
        for action: WebPage.NavigationAction,
        preferences: inout WebPage.NavigationPreferences
    ) async -> WKNavigationActionPolicy {
        let scheme = action.request.url?.scheme?.lowercased()
        if action.target == nil {
            if scheme == "http" || scheme == "https" { page?.load(action.request) }
            return .cancel
        }
        // Frames inside a page use about: and data: addresses of their own.
        if action.target?.isMainFrame == false { return .allow }
        return scheme == "http" || scheme == "https" || scheme == "about" ? .allow : .cancel
    }
}
