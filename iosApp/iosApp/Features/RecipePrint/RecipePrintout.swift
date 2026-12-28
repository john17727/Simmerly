import CoreText
import Shared
import UIKit

/// A recipe ready to print, on whatever paper the printer turns out to have. The preview and the
/// printer draw with the same code, always in black on white. Mirrors `RecipePrintout.kt`; where the
/// pages break is decided by the shared `paginate()`.
///
/// Laying out and drawing aren't tied to the main actor: UIKit may ask for the pages on another thread.
struct RecipePrintout {
    let document: PrintDocument
    /// Already cropped to `PrintLayout.photoSize`.
    let photo: CGImage?

    @MainActor
    init(recipe: RecipeDetailUi, photo: CGImage?) {
        document = RecipeActionsIos.shared.document(recipe: recipe, format: AppSettings.shared.amountFormat)
        self.photo = photo
    }

    /// Lays the recipe out on paper of this size, in points.
    func layout(paper: CGSize) -> PrintLayout {
        // Measured in 1/96 inch, like the design. Small paper, like A5, gets the same page made
        // smaller instead of very narrow columns.
        let width = paper.width * 96 / 72
        let height = paper.height * 96 / 72
        let shrink = min(width / 700, 1)
        let size = CGSize(width: width / shrink, height: height / shrink)
        let regular = PrintLayout(document: document, photo: photo, page: size, body: .regular)
        guard regular.pageCount > 1 else { return regular }
        // Slightly smaller text, but only where it saves a page.
        let small = PrintLayout(document: document, photo: photo, page: size, body: .small)
        return small.pageCount < regular.pageCount ? small : regular
    }
}

final class PrintLayout {
    static let photoSize = CGSize(width: 188, height: 136)

    /// Steps and notes: about 11 or 10.5 points.
    struct Body {
        let font: CGFloat
        let line: CGFloat
        let gap: CGFloat
        static let regular = Body(font: 15, line: 21, gap: 11)
        static let small = Body(font: 14, line: 19, gap: 7)
    }

    private enum Metrics {
        static let side: CGFloat = 60
        static let top: CGFloat = 52
        static let bottom: CGFloat = 72
        static let ingredients: CGFloat = 228
        static let columnGap: CGFloat = 32
        static let stepIndent: CGFloat = 32
    }

    private enum Ink {
        static let black = CGColor(red: 0x17 / 255, green: 0x19 / 255, blue: 0x1C / 255, alpha: 1)
        static let dark = CGColor(red: 0x40 / 255, green: 0x43 / 255, blue: 0x47 / 255, alpha: 1)
        static let gray = CGColor(red: 0x5F / 255, green: 0x62 / 255, blue: 0x69 / 255, alpha: 1)
        static let light = CGColor(red: 0xC8 / 255, green: 0xC9 / 255, blue: 0xCE / 255, alpha: 1)
    }

    private let document: PrintDocument
    private let photo: CGImage?
    private let page: CGSize
    private let title: PrintText
    private let facts: [(text: PrintText, at: CGPoint)]
    private let headerHeight: CGFloat
    private let firstTop: CGFloat
    private let laterTop: CGFloat
    private let ingredients: [Item]
    private let mainNarrow: [Item]
    private let mainWide: [Item]
    private let pages: [PrintPage]

    var pageCount: Int { pages.count }

    init(document: PrintDocument, photo: CGImage?, page: CGSize, body: Body) {
        self.document = document
        self.photo = photo
        self.page = page
        let content = page.width - 2 * Metrics.side
        let titleWidth = content - (photo == nil ? 0 : Self.photoSize.width + 28)
        title = PrintText([.init(document.title, .title(36))], line: 42, width: titleWidth)

        var x: CGFloat = 0
        var y: CGFloat = 0
        var facts: [(text: PrintText, at: CGPoint)] = []
        for fact in document.facts {
            let text = PrintText(
                [.init(fact.label.localized + " ", .body(14), Ink.gray), .init(fact.value, .body(14, weight: 600))], line: 20, width: titleWidth
            )
            if x > 0, x + text.usedWidth > titleWidth {
                x = 0
                y += 24
            }
            facts.append((text, CGPoint(x: x, y: y)))
            x += text.usedWidth + 20
        }
        self.facts = facts
        let factsHeight = facts.last.map { 10 + $0.at.y + 20 } ?? 0
        headerHeight = max(title.height + factsHeight, photo == nil ? 0 : Self.photoSize.height) + 14
        firstTop = Metrics.top + headerHeight + 14
        laterTop = Metrics.top + 50

        ingredients = Self.ingredientItems(document)
        let narrow = content - (ingredients.isEmpty ? 0 : Metrics.ingredients + Metrics.columnGap)
        mainNarrow = Self.mainItems(document, width: narrow, body: body)
        mainWide = ingredients.isEmpty ? mainNarrow : Self.mainItems(document, width: content, body: body)
        pages = RecipeActionsIos.shared.pages(
            ingredients: ingredients.map(\.block),
            mainNarrow: mainNarrow.map(\.block),
            mainWide: mainWide.map(\.block),
            firstPageHeight: Float(page.height - Metrics.bottom - firstTop),
            laterPageHeight: Float(page.height - Metrics.bottom - laterTop)
        )
    }

    /// Draws a page into `rect`, in a context whose origin is at the top left.
    func draw(page index: Int, in context: CGContext, rect: CGRect) {
        context.saveGState()
        defer { context.restoreGState() }
        context.setFillColor(CGColor(gray: 1, alpha: 1))
        context.fill(rect)
        context.translateBy(x: rect.minX, y: rect.minY)
        context.scaleBy(x: rect.width / page.width, y: rect.width / page.width)

        let content = pages[index]
        if index == 0 { drawHeader(context) } else { drawContinuedHeader(content, context) }
        let top = index == 0 ? firstTop : laterTop
        for slice in content.ingredients {
            ingredients[Int(slice.block)].draw(slice, x: Metrics.side, top: top, in: context)
        }
        let main = content.twoColumns ? mainNarrow : mainWide
        let x = Metrics.side + (content.twoColumns ? Metrics.ingredients + Metrics.columnGap : 0)
        for slice in content.main {
            main[Int(slice.block)].draw(slice, x: x, top: top, in: context)
        }
        drawFooter(index, context)
    }

    // MARK: Header and footer

    private var contentWidth: CGFloat { page.width - 2 * Metrics.side }

    private func fill(_ context: CGContext, _ color: CGColor, _ x: CGFloat, _ y: CGFloat, _ width: CGFloat, _ height: CGFloat) {
        context.setFillColor(color)
        context.fill(CGRect(x: x, y: y, width: width, height: height))
    }

    private func drawHeader(_ context: CGContext) {
        title.draw(at: CGPoint(x: Metrics.side, y: Metrics.top), in: context)
        for fact in facts {
            fact.text.draw(at: CGPoint(x: Metrics.side + fact.at.x, y: Metrics.top + title.height + 10 + fact.at.y), in: context)
        }
        if let photo {
            let frame = CGRect(origin: CGPoint(x: page.width - Metrics.side - Self.photoSize.width, y: Metrics.top), size: Self.photoSize)
            context.saveGState()
            context.addPath(CGPath(roundedRect: frame, cornerWidth: 8, cornerHeight: 8, transform: nil))
            context.clip()
            // Core Graphics draws pictures from the bottom up.
            context.translateBy(x: frame.minX, y: frame.maxY)
            context.scaleBy(x: 1, y: -1)
            context.interpolationQuality = .high
            context.draw(photo, in: CGRect(origin: .zero, size: frame.size))
            context.restoreGState()
        }
        fill(context, Ink.black, Metrics.side, Metrics.top + headerHeight - 2, contentWidth, 2)
    }

    private func drawContinuedHeader(_ page: PrintPage, _ context: CGContext) {
        let label = PrintText([.init(contents(of: page), .body(14), Ink.dark)], line: 20, width: contentWidth)
        let name = PrintText(
            [.init(document.title, .body(14, weight: 700))], line: 20, width: contentWidth - label.usedWidth - 24, singleLine: true
        )
        name.draw(at: CGPoint(x: Metrics.side, y: Metrics.top), in: context)
        label.draw(at: CGPoint(x: self.page.width - Metrics.side - label.usedWidth, y: Metrics.top), in: context)
        fill(context, Ink.black, Metrics.side, Metrics.top + 30, contentWidth, 2)
    }

    /// "Steps, continued", or whatever else a page after the first starts with.
    private func contents(of page: PrintPage) -> String {
        guard let first = page.main.first.map({ mainWide[Int($0.block)] }) else {
            return String(localized: "Ingredients, continued")
        }
        switch (page.ingredients.isEmpty, first.part) {
        case (false, .notes): return String(localized: "Ingredients and notes, continued")
        case (false, _): return String(localized: "Ingredients and steps, continued")
        case (true, .notes): return first.isTitle ? String(localized: "Notes") : String(localized: "Notes, continued")
        case (true, _): return first.isTitle ? String(localized: "Steps") : String(localized: "Steps, continued")
        }
    }

    private func drawFooter(_ index: Int, _ context: CGContext) {
        let bottom = page.height - 40
        fill(context, Ink.light, Metrics.side, bottom - 25, contentWidth, 1)
        var room = contentWidth
        if pages.count > 1 {
            let number = PrintText(
                [.init(String(localized: "Page \(index + 1) of \(pages.count)"), .body(12), Ink.dark)], line: 16, width: contentWidth
            )
            number.draw(at: CGPoint(x: page.width - Metrics.side - number.usedWidth, y: bottom - 16), in: context)
            room -= number.usedWidth + 24
        }
        if let source = document.source {
            PrintText([.init(source, .body(12), Ink.dark)], line: 16, width: room, singleLine: true)
                .draw(at: CGPoint(x: Metrics.side, y: bottom - 16), in: context)
        }
    }

    // MARK: Blocks

    private enum Part { case ingredients, steps, notes }

    private enum Kind {
        case title
        case section(rule: CGFloat?)
        case ingredient
        case step(number: PrintText)
        case note
    }

    /// Something in a column.
    private struct Item {
        let text: PrintText
        let kind: Kind
        let part: Part
        let before: CGFloat

        var isTitle: Bool { if case .title = kind { true } else { false } }
        var isSection: Bool { if case .section = kind { true } else { false } }

        var block: PrintBlock {
            let after: CGFloat = switch kind {
            case .title: 8
            case .section(let rule): rule == nil ? 0 : 3
            default: 0
            }
            return PrintBlock(
                lines: Int32(text.lines.count), lineHeight: Float(text.lineHeight), spaceBefore: Float(before),
                keepWithNext: isTitle || isSection, spaceAfter: Float(after)
            )
        }

        func draw(_ slice: PrintSlice, x: CGFloat, top: CGFloat, in context: CGContext) {
            let y = top + CGFloat(slice.y)
            // Only the lines in the slice, since a long step can go on over the page.
            let lines = Int(slice.fromLine)..<Int(slice.toLine)
            let starts = slice.fromLine == 0
            switch kind {
            case .title, .note:
                text.draw(at: CGPoint(x: x, y: y), lines: lines, in: context)
            case .section(let rule):
                text.draw(at: CGPoint(x: x, y: y), lines: lines, in: context)
                if let rule {
                    context.setFillColor(Ink.light)
                    context.fill(CGRect(x: x, y: y + text.height + 2, width: rule, height: 1))
                }
            case .ingredient:
                if starts {
                    context.setStrokeColor(Ink.gray)
                    context.setLineWidth(1)
                    let box = CGRect(x: x + 0.5, y: y + 4, width: 11, height: 11)
                    context.addPath(CGPath(roundedRect: box, cornerWidth: 2, cornerHeight: 2, transform: nil))
                    context.strokePath()
                }
                text.draw(at: CGPoint(x: x + 21, y: y), lines: lines, in: context)
            case .step(let number):
                if starts { number.draw(at: CGPoint(x: x + 20 - number.usedWidth, y: y), in: context) }
                text.draw(at: CGPoint(x: x + Metrics.stepIndent, y: y), lines: lines, in: context)
            }
        }
    }

    private static func title(_ text: String, _ part: Part, width: CGFloat, before: CGFloat) -> Item {
        Item(text: PrintText([.init(text, .title(22))], line: 28, width: width), kind: .title, part: part, before: before)
    }

    private static func ingredientItems(_ document: PrintDocument) -> [Item] {
        guard document.ingredients.contains(where: { !$0.items.isEmpty }) else { return [] }
        let width = Metrics.ingredients
        var items = [title(String(localized: "Ingredients"), .ingredients, width: width, before: 0)]
        for (index, section) in document.ingredients.enumerated() {
            if let name = section.title {
                let text = PrintText([.init(name, .body(14, weight: 700))], line: 20, width: width)
                items.append(Item(text: text, kind: .section(rule: nil), part: .ingredients, before: index == 0 ? 2 : 14))
            }
            for (position, ingredient) in section.items.enumerated() {
                var runs: [PrintText.Run] = []
                if let amount = ingredient.amount { runs.append(.init(amount + " ", .body(14, weight: 700))) }
                runs.append(.init(ingredient.name.localized, .body(14)))
                let text = PrintText(runs, line: 19, width: width - 21)
                let followsIngredient = position > 0 || (section.title == nil && index > 0)
                items.append(Item(text: text, kind: .ingredient, part: .ingredients, before: followsIngredient ? 8 : 4))
            }
        }
        return items
    }

    private static func mainItems(_ document: PrintDocument, width: CGFloat, body: Body) -> [Item] {
        var items: [Item] = []
        if !document.steps.isEmpty { items.append(title(String(localized: "Steps"), .steps, width: width, before: 0)) }
        for step in document.steps {
            if let section = step.section {
                let text = PrintText([.init(section, .body(14, weight: 700))], line: 20, width: width)
                let before = items.last?.isTitle == true ? 0 : body.gap + 4
                items.append(Item(text: text, kind: .section(rule: width), part: .steps, before: before))
            }
            let before: CGFloat = items.last?.isTitle == true ? 0 : items.last?.isSection == true ? 6 : body.gap
            let number = PrintText([.init("\(step.number)", .body(body.font, weight: 700))], line: body.line, width: width)
            let text = paragraph(lead: step.summary, step.text, width: width - Metrics.stepIndent, body: body)
            items.append(Item(text: text, kind: .step(number: number), part: .steps, before: before))
        }
        if !document.notes.isEmpty { items.append(title(String(localized: "Notes"), .notes, width: width, before: 26)) }
        for note in document.notes {
            let text = paragraph(lead: note.title, note.text, width: width, body: body)
            items.append(Item(text: text, kind: .note, part: .notes, before: items.last?.isTitle == true ? 0 : 8))
        }
        return items
    }

    private static func paragraph(lead: String?, _ text: String, width: CGFloat, body: Body) -> PrintText {
        var runs: [PrintText.Run] = []
        if let lead { runs.append(.init(lead + " ", .body(body.font, weight: 700))) }
        runs.append(.init(text, .body(body.font)))
        return PrintText(runs, line: body.line, width: width)
    }
}

/// Text broken into lines for one width, each exactly `lineHeight` tall so they can be counted into pages.
struct PrintText {
    struct Run {
        let text: String
        let font: CTFont
        let color: CGColor

        init(_ text: String, _ font: CTFont, _ color: CGColor = CGColor(red: 0x17 / 255, green: 0x19 / 255, blue: 0x1C / 255, alpha: 1)) {
            self.text = text
            self.font = font
            self.color = color
        }
    }

    let lines: [CTLine]
    let lineHeight: CGFloat
    /// From the top of a line to the baseline, with the letters centred in the line's height.
    private let baseline: CGFloat

    var height: CGFloat { CGFloat(lines.count) * lineHeight }

    /// How wide the first line really is.
    var usedWidth: CGFloat { lines.first.map { ceil(CTLineGetTypographicBounds($0, nil, nil, nil)) } ?? 0 }

    init(_ runs: [Run], line: CGFloat, width: CGFloat, singleLine: Bool = false) {
        let text = NSMutableAttributedString()
        for run in runs {
            text.append(NSAttributedString(string: run.text, attributes: [
                NSAttributedString.Key(kCTFontAttributeName as String): run.font,
                NSAttributedString.Key(kCTForegroundColorAttributeName as String): run.color,
            ]))
        }
        lineHeight = line
        let font = runs[0].font
        baseline = (line + CTFontGetAscent(font) - CTFontGetDescent(font)) / 2
        if singleLine {
            let whole = CTLineCreateWithAttributedString(text)
            let dots = CTLineCreateWithAttributedString(NSAttributedString(
                string: "…", attributes: text.length > 0 ? text.attributes(at: 0, effectiveRange: nil) : [:]
            ))
            lines = [CTLineCreateTruncatedLine(whole, Double(max(width, 1)), .end, dots) ?? whole]
        } else {
            let setter = CTFramesetterCreateWithAttributedString(text)
            let path = CGPath(rect: CGRect(x: 0, y: 0, width: max(width, 1), height: 1_000_000), transform: nil)
            let frame = CTFramesetterCreateFrame(setter, CFRange(location: 0, length: 0), path, nil)
            let broken = CTFrameGetLines(frame) as? [CTLine] ?? []
            // An empty text still takes up a line.
            lines = broken.isEmpty ? [CTLineCreateWithAttributedString(text)] : broken
        }
    }

    func draw(at point: CGPoint, lines range: Range<Int>? = nil, in context: CGContext) {
        let range = range ?? lines.indices
        // The page's origin is at the top left; letters are drawn upwards.
        context.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
        for (row, index) in range.enumerated() {
            context.textPosition = CGPoint(x: point.x, y: point.y + CGFloat(row) * lineHeight + baseline)
            CTLineDraw(lines[index], context)
        }
    }
}

extension CTFont {
    static func title(_ size: CGFloat) -> CTFont { CTFontCreateWithName(OpenSimmerFont.displayFamily as CFString, size, nil) }

    /// DM Sans is one variable font, so its weight is a number on the `wght` axis.
    static func body(_ size: CGFloat, weight: Int = 400) -> CTFont {
        let weightAxis = 0x7767_6874
        let attributes: [CFString: Any] = [
            kCTFontFamilyNameAttribute: "DM Sans",
            kCTFontVariationAttribute: [weightAxis: weight],
        ]
        return CTFontCreateWithFontDescriptor(CTFontDescriptorCreateWithAttributes(attributes as CFDictionary), size, nil)
    }
}
