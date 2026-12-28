import Kingfisher
import Shared
import SwiftUI

/// The printed pages with the photo switch. Mirrors `RecipePrint.kt`. Printing itself starts once
/// this has closed, since the system's print screen can't open over it.
struct RecipePrintSheet: View {
    let recipe: RecipeDetailUi
    let onPrint: (RecipePrintout) -> Void
    let onClose: () -> Void
    @State private var photo = PrintPhoto.loading

    var body: some View {
        let withPhoto = AppSettings.shared.printPhoto
        RecipePrintView(
            title: recipe.title.localized,
            printout: RecipePrintout(recipe: recipe, photo: withPhoto ? photo.image : nil),
            withPhoto: withPhoto,
            photo: photo,
            onPhotoChange: { on in Task { try? await RecipeActionsIos.shared.setPrintPhoto(value: on) } },
            onPrint: onPrint,
            onClose: onClose
        )
        .task { photo = await PrintPhoto.load(recipe.image) }
        .presentationDetents([.large])
        .presentationSizing(.form)
        .presentationBackground(OpenSimmerColor.surface)
    }
}

enum PrintPhoto {
    case loading, missing
    case ready(CGImage)

    var image: CGImage? { if case .ready(let image) = self { image } else { nil } }
    var isLoading: Bool { if case .loading = self { true } else { false } }
    var isMissing: Bool { if case .missing = self { true } else { false } }

    /// Cropped to the frame it's printed in, at about 400 dots per inch.
    @MainActor
    static func load(_ url: String) async -> PrintPhoto {
        guard let source = recipeImageSource(url),
              let photo = try? await KingfisherManager.shared.retrieveImage(with: source).image,
              photo.size.width > 0, photo.size.height > 0
        else { return .missing }
        return crop(photo).map { .ready($0) } ?? .missing
    }

    @MainActor
    static func crop(_ photo: UIImage) -> CGImage? {
        let frame = PrintLayout.photoSize
        let zoom = max(frame.width / photo.size.width, frame.height / photo.size.height)
        let size = CGSize(width: photo.size.width * zoom, height: photo.size.height * zoom)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 4
        format.opaque = true
        return UIGraphicsImageRenderer(size: frame, format: format).image { _ in
            photo.draw(in: CGRect(
                x: (frame.width - size.width) / 2, y: (frame.height - size.height) / 2, width: size.width, height: size.height
            ))
        }.cgImage
    }
}

struct RecipePrintView: View {
    let title: String
    let printout: RecipePrintout
    let withPhoto: Bool
    let photo: PrintPhoto
    let onPhotoChange: (Bool) -> Void
    let onPrint: (RecipePrintout) -> Void
    let onClose: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            SheetHeader(title: "Print recipe", subtitle: title, onClose: onClose)
            ScrollView {
                VStack(spacing: 16) {
                    PrintPreview(layout: printout.layout(paper: usualPaper))
                    SettingsCard {
                        SwitchRow(
                            icon: "photo",
                            title: String(localized: "Print the photo"),
                            subtitle: withPhoto && photo.isMissing
                                ? String(localized: "Couldn't load the photo, so it's left out")
                                : String(localized: "Takes more ink and space"),
                            isOn: Binding(get: { withPhoto }, set: { onPhotoChange($0) })
                        )
                    }
                    // Not before the photo is there, or it would be left out without a word.
                    FilledButton(
                        title: String(localized: "Print"), icon: "printer.fill",
                        enabled: !(withPhoto && photo.isLoading),
                        action: { onPrint(printout) }
                    )
                }
                .padding(EdgeInsets(top: 0, leading: 16, bottom: 24, trailing: 16))
            }
            .scrollBounceBehavior(.basedOnSize)
        }
    }
}

/// Letter where that's the usual paper, A4 everywhere else, in points. The same list as `usualPaper`
/// in RecipePrint.kt.
private var usualPaper: CGSize {
    let letter: Set = ["US", "CA", "MX", "PH", "PR", "CL", "CO", "VE", "CR", "GT", "NI", "PA", "SV", "DO"]
    return letter.contains(Locale.current.region?.identifier ?? "") ? CGSize(width: 612, height: 792) : CGSize(width: 595, height: 842)
}

/// The first two pages, and how many there are on the paper that's usual here.
private struct PrintPreview: View {
    let layout: PrintLayout

    var body: some View {
        let shown = min(layout.pageCount, 2)
        let ratio = usualPaper.width / usualPaper.height
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                ForEach(0..<shown, id: \.self) { index in
                    Canvas { context, size in
                        context.withCGContext { layout.draw(page: index, in: $0, rect: CGRect(origin: .zero, size: size)) }
                    }
                    .aspectRatio(ratio, contentMode: .fit)
                    .frame(maxWidth: 240 * ratio)
                    .shadow(color: .black.opacity(0.24), radius: 2, y: 1)
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityAddTraits(.isImage)
            .accessibilityLabel(shown == 1 ? "Preview of the printed page" : "Preview of the first two printed pages")
            Text(layout.pageCount == 1 ? String(localized: "1 page") : String(localized: "\(layout.pageCount) pages"))
                .font(OpenSimmerFont.bodyMedium.weight(.medium))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        .padding(EdgeInsets(top: 16, leading: 8, bottom: 12, trailing: 8))
        .frame(maxWidth: .infinity)
        .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 16))
    }
}
