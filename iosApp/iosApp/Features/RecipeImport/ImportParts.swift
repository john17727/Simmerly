import Shared
import SwiftUI

/// What an import is made from, in the two lines of its card. Mirrors ImportText.kt.
struct ImportSourceText {
    let icon: String
    let title: String
    let sub: String

    init(icon: String, title: String, sub: String) {
        self.icon = icon
        self.title = title
        self.sub = sub
    }

    init(link url: String) {
        let short = ImportLinks.shared.display(url: url)
        self.init(icon: "link", title: short.split(separator: "/").first.map(String.init) ?? short, sub: short)
    }

    init(file: ImportFile) {
        if file.isArchive {
            self.init(icon: "doc.zipper", title: file.name, sub: String(localized: "Exported from Mealie"))
        } else {
            let size = Int64(file.size).formatted(.byteCount(style: .file))
            self.init(
                icon: "doc.text",
                title: file.name,
                sub: [file.extension.uppercased(), size].filter { !$0.isEmpty }.joined(separator: ", ")
            )
        }
    }

    init(source: any ImportSource) {
        switch source.sealedType() {
        case .link(let box):
            self.init(link: box.value.url)
        case .page(let box):
            if let url = box.value.url {
                let link = ImportSourceText(link: url)
                self.init(icon: link.icon, title: link.title, sub: String(localized: "Page opened on this device"))
            } else {
                self.init(
                    icon: "chevron.left.forwardslash.chevron.right",
                    title: String(localized: "Page code"),
                    sub: String(localized: "HTML or JSON you copied from a site")
                )
            }
        case .ai(let box):
            let ai = box.value
            if !ai.photos.isEmpty {
                self.init(icon: "camera", title: importCount(ai.photos.count, "photo"), sub: String(localized: "Read together as one recipe"))
            } else if let document = ai.documents.first {
                self.init(file: document)
            } else {
                let line = ai.text.split(whereSeparator: \.isNewline).first.map(String.init) ?? ""
                self.init(icon: "text.alignleft", title: String(localized: "Pasted text"), sub: line)
            }
        case .archive(let box):
            self.init(file: box.value.file)
        case .several(let box):
            self.init(
                icon: "text.badge.plus",
                title: importCount(box.value.links.count, "link"),
                sub: String(localized: "Imported one after another")
            )
        }
    }
}

/// "1 photo", "3 photos".
func importCount(_ count: Int, _ one: String) -> String {
    count == 1 ? "1 \(one)" : "\(count) \(one)s"
}

/// The theme has no warning colour. The same amber as theme/Amber.kt.
enum ImportAmber {
    static let container = Color(light: Color(hex: 0xFFF3D6), dark: Color(hex: 0x4A3800))
    static let content = Color(light: Color(hex: 0x5C3D00), dark: Color(hex: 0xFFDEA6))
}

/// What is being imported: a link, a file, some photos.
struct ImportSourceCard<Action: View>: View {
    let source: ImportSourceText
    var container: Color = SimmerlyColor.surfaceContainer
    @ViewBuilder var action: Action

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: source.icon)
                .font(.system(size: 18))
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .frame(width: 24)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(source.title)
                    .font(SimmerlyFont.bodyMedium.weight(.semibold))
                    .foregroundStyle(SimmerlyColor.onSurface)
                Text(source.sub)
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            .lineLimit(1)
            .frame(maxWidth: .infinity, alignment: .leading)
            action
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(container, in: RoundedRectangle(cornerRadius: 12))
    }
}

extension ImportSourceCard where Action == EmptyView {
    init(source: ImportSourceText, container: Color = SimmerlyColor.surfaceContainer) {
        self.init(source: source, container: container) {}
    }
}

/// A message inside a form, with an optional action under it.
struct ImportBanner: View {
    let icon: String
    let text: String
    var container: Color = SimmerlyColor.surfaceContainer
    var content: Color = SimmerlyColor.onSurface
    var action: (label: String, run: () -> Void)?

    var body: some View {
        VStack(alignment: .trailing, spacing: 0) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: icon).font(.system(size: 17)).accessibilityHidden(true)
                Text(text)
                    .font(SimmerlyFont.bodyMedium)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            if let action {
                Button(action.label, action: action.run)
                    .font(SimmerlyFont.labelLarge)
                    .buttonStyle(.borderless)
                    .frame(minHeight: 44)
            }
        }
        .foregroundStyle(content)
        .tint(content)
        .padding(EdgeInsets(top: 12, leading: 16, bottom: action == nil ? 12 : 2, trailing: 16))
        .background(container, in: RoundedRectangle(cornerRadius: 12))
    }
}

/// The button that sends a form, above the bottom edge, with the small print that goes with it.
struct ImportFooter: View {
    var noteIcon: String?
    var note: String?
    let label: String
    var icon: String?
    var enabled = true
    var busy = false
    let action: () -> Void

    var body: some View {
        VStack(spacing: 10) {
            if let note { ImportFootnote(icon: noteIcon, text: note) }
            Button(action: action) {
                HStack(spacing: 8) {
                    if busy {
                        ProgressView().tint(SimmerlyColor.onPrimary)
                    } else if let icon {
                        Image(systemName: icon).accessibilityHidden(true)
                    }
                    Text(label)
                }
                .font(SimmerlyFont.labelLarge)
                .frame(maxWidth: .infinity, minHeight: 36)
            }
            .buttonStyle(.glassProminent)
            .tint(SimmerlyColor.primary)
            .foregroundStyle(enabled ? SimmerlyColor.onPrimary : SimmerlyColor.onSurfaceVariant)
            .disabled(!enabled)
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 12)
    }
}

struct ImportFootnote: View {
    let icon: String?
    let text: String

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            if let icon { Image(systemName: icon).accessibilityHidden(true) }
            Text(text).frame(maxWidth: .infinity, alignment: .leading)
        }
        .font(SimmerlyFont.bodySmall)
        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
    }
}

extension View {
    /// A form row that draws its own background. The form rounds the corners of every row, so the
    /// content keeps `margin` clear of them.
    func bareFormRow(margin: CGFloat = 0) -> some View {
        padding(margin)
            .listRowInsets(EdgeInsets())
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
    }
}

extension Color {
    /// What a form's own cards are filled with, to stand out from its background as they do.
    static let formCard = Color(uiColor: .secondarySystemGroupedBackground)
}

/// A copied link, whether the other app copied it as an address or as text.
struct CopiedText: Transferable {
    let text: String

    static var transferRepresentation: some TransferRepresentation {
        ProxyRepresentation(importing: { (url: URL) in CopiedText(text: url.absoluteString) })
        ProxyRepresentation(importing: { (text: String) in CopiedText(text: text) })
    }
}

/// The system's Paste button: it reads what was copied without iOS asking for permission first.
struct ImportPasteButton: View {
    let onPaste: (String) -> Void

    var body: some View {
        PasteButton(payloadType: CopiedText.self) { items in
            let text = items.first?.text ?? ""
            Task { @MainActor in onPaste(text) }
        }
        .buttonBorderShape(.capsule)
        .tint(SimmerlyColor.primary)
    }
}
