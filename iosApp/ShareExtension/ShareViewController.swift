import Shared
import SwiftUI
import UniformTypeIdentifiers

/// OpenSimmer in the share sheet: reads the link that was shared and shows `ShareImportRoot` over the
/// other app. The counterpart of Android's `ShareImportActivity`. Nothing is imported without a tap.
final class ShareViewController: UIViewController {
    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(OpenSimmerColor.surface)
        Task {
            let shared = await SharedPage(items: extensionContext?.inputItems as? [NSExtensionItem] ?? [])
            // Starts the shared code, or refreshes what it knows of the account.
            try? await ShareExtension.shared.prepare()
            show(shared)
        }
    }

    private func show(_ page: SharedPage) {
        let root = ShareImportRoot(
            page: page,
            onClose: { [weak self] in self?.finish() },
            onOpenApp: { [weak self] destination, value in self?.openApp(destination, value) }
        )
        let host = UIHostingController(rootView: ThemedRoot { root })
        addChild(host)
        host.view.frame = view.bounds
        host.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(host.view)
        host.didMove(toParent: self)
    }

    private func finish() {
        extensionContext?.completeRequest(returningItems: nil)
    }

    /// iOS has no call for a share extension to open its app, so this asks the application object
    /// at the end of the responder chain. Where to go waits in the app group: if this ever stops
    /// working, opening OpenSimmer by hand soon after still leads there.
    private func openApp(_ destination: ShareDestination, _ value: String) {
        ShareOpenRequests.shared.put(destination: destination, value: value)
        var responder: UIResponder? = self
        while let current = responder {
            if let application = current as? UIApplication, let url = URL(string: "opensimmer://open") {
                application.open(url, options: [:], completionHandler: nil)
                break
            }
            responder = current.next
        }
        finish()
    }
}

/// What the other app shared: a link, or text with one in it, and the page's title when it said.
struct SharedPage {
    var text: String?
    var title: String?

    @MainActor
    init(items: [NSExtensionItem]) async {
        for item in items {
            let written = item.attributedContentText?.string
            for provider in item.attachments ?? [] {
                if let url = await provider.webAddress() {
                    text = url
                    // Next to a link, the text is what the browser calls the page.
                    title = item.attributedTitle?.string ?? (written?.contains("://") == true ? nil : written)
                    return
                }
            }
            for provider in item.attachments ?? [] where text == nil { text = await provider.plainText() }
            text = text ?? written
        }
    }
}

private extension NSItemProvider {
    @MainActor
    func webAddress() async -> String? {
        guard hasItemConformingToTypeIdentifier(UTType.url.identifier) else { return nil }
        return await withCheckedContinuation { continuation in
            _ = loadObject(ofClass: URL.self) { url, _ in
                continuation.resume(returning: url.flatMap { $0.isFileURL ? nil : $0.absoluteString })
            }
        }
    }

    @MainActor
    func plainText() async -> String? {
        guard canLoadObject(ofClass: String.self) else { return nil }
        return await withCheckedContinuation { continuation in
            _ = loadObject(ofClass: String.self) { text, _ in continuation.resume(returning: text) }
        }
    }
}
