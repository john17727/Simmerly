import UIKit

/// Hands a recipe to the system's print screen, where the printer, the paper and saving as a PDF
/// are chosen.
@MainActor
enum RecipePrinter {
    /// `onFailure` runs if it couldn't be printed; cancelling isn't a failure.
    static func present(_ printout: RecipePrintout, onFailure: @escaping () -> Void) {
        let controller = UIPrintInteractionController.shared
        let info = UIPrintInfo(dictionary: nil)
        info.jobName = printout.document.title
        info.outputType = .general
        controller.printInfo = info
        controller.printPageRenderer = RecipePageRenderer(printout: printout)
        let completion: UIPrintInteractionController.CompletionHandler = { _, _, error in
            if error != nil { onFailure() }
        }
        let shown: Bool
        if UIDevice.current.userInterfaceIdiom == .pad, let view = keyWindow {
            // On iPad it's a popover, which needs somewhere to point: the menu, at the top right.
            let anchor = CGRect(x: view.bounds.maxX - 60, y: view.safeAreaInsets.top, width: 44, height: 44)
            shown = controller.present(from: anchor, in: view, animated: true, completionHandler: completion)
        } else {
            shown = controller.present(animated: true, completionHandler: completion)
        }
        if !shown { onFailure() }
    }

    private static var keyWindow: UIWindow? {
        UIApplication.shared.connectedScenes
            .compactMap { ($0 as? UIWindowScene)?.keyWindow }
            .first
    }
}

/// Lays the recipe out again for each paper size picked, and draws it as real text.
final class RecipePageRenderer: UIPrintPageRenderer {
    private let printout: RecipePrintout
    private var layout: PrintLayout?
    private var layoutSize = CGSize.zero

    init(printout: RecipePrintout) {
        self.printout = printout
        super.init()
    }

    private func currentLayout() -> PrintLayout {
        if let layout, layoutSize == paperRect.size { return layout }
        let new = printout.layout(paper: paperRect.size)
        layout = new
        layoutSize = paperRect.size
        return new
    }

    override var numberOfPages: Int {
        paperRect.isEmpty ? 1 : currentLayout().pageCount
    }

    override func drawPage(at pageIndex: Int, in printableRect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let layout = currentLayout()
        guard pageIndex < layout.pageCount else { return }
        // The page has its own margins, wide enough for any printer.
        layout.draw(page: pageIndex, in: context, rect: paperRect)
    }
}
