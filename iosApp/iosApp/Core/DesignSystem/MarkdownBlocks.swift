import SwiftUI

/// Markdown with its blocks laid out: paragraphs, headings, bulleted and numbered lists, quotes
/// and code. `MarkdownText` only styles text inside a line; this is for showing how a whole step
/// will look. Bold, italic, links and inline code work inside every block but code.
struct MarkdownBlocks: View {
    let markdown: String

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(Array(MarkdownBlock.parse(markdown).enumerated()), id: \.offset) { _, block in
                view(for: block)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder
    private func view(for block: MarkdownBlock) -> some View {
        switch block {
        case .paragraph(let text):
            MarkdownText(markdown: text)
        case .heading(let text):
            MarkdownText(markdown: text).font(OpenSimmerFont.titleMedium)
        case .item(let marker, let depth, let text):
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                Text(marker).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                MarkdownText(markdown: text)
            }
            .padding(.leading, CGFloat(depth) * 16)
        case .quote(let text):
            MarkdownText(markdown: text)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.leading, 12)
                .overlay(alignment: .leading) {
                    Rectangle().fill(OpenSimmerColor.outlineVariant).frame(width: 3)
                }
        case .code(let text):
            Text(text)
                .font(.system(.footnote, design: .monospaced))
                .padding(8)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 8))
        }
    }
}

enum MarkdownBlock: Equatable {
    case paragraph(String)
    case heading(String)
    /// `marker` is "•" or the item's number, `depth` how far it's nested.
    case item(marker: String, depth: Int, text: String)
    case quote(String)
    case code(String)

    static func parse(_ markdown: String) -> [MarkdownBlock] {
        var blocks: [MarkdownBlock] = []
        var paragraph: [String] = []
        var code: [String]?

        func endParagraph() {
            if !paragraph.isEmpty { blocks.append(.paragraph(paragraph.joined(separator: "\n"))) }
            paragraph = []
        }

        for line in markdown.components(separatedBy: .newlines) {
            let text = line.trimmingCharacters(in: .whitespaces)
            if text.hasPrefix("```") {
                if let lines = code {
                    blocks.append(.code(lines.joined(separator: "\n")))
                    code = nil
                } else {
                    endParagraph()
                    code = []
                }
            } else if code != nil {
                code?.append(line)
            } else if text.isEmpty {
                endParagraph()
            } else if let match = text.wholeMatch(of: /#{1,6}\s+(.+)/) {
                endParagraph()
                blocks.append(.heading(String(match.1)))
            } else if let match = text.wholeMatch(of: /[-*+]\s+(.+)/) {
                endParagraph()
                blocks.append(.item(marker: "•", depth: depth(of: line), text: String(match.1)))
            } else if let match = text.wholeMatch(of: /(\d+)[.)]\s+(.+)/) {
                endParagraph()
                blocks.append(.item(marker: "\(match.1).", depth: depth(of: line), text: String(match.2)))
            } else if let match = text.wholeMatch(of: />\s?(.*)/) {
                endParagraph()
                blocks.append(.quote(String(match.1)))
            } else {
                paragraph.append(text)
            }
        }
        // An unclosed fence still shows what's in it.
        if let code { blocks.append(.code(code.joined(separator: "\n"))) }
        endParagraph()
        return blocks
    }

    private static func depth(of line: String) -> Int {
        let indent = line.prefix { $0 == " " || $0 == "\t" }
        return indent.reduce(0) { $0 + ($1 == "\t" ? 4 : 1) } / 2
    }
}

#Preview {
    MarkdownBlocks(markdown: "## Prep\nHeat the oven to **425°F**.\n\n- Line a pan\n  - with *parchment*\n\n1. Season\n2. Rest\n\n> Keep it dry")
        .font(OpenSimmerFont.bodyMedium)
        .padding()
}
