import Shared
import SwiftUI

/// The import being watched, step by step in the server's own words.
struct ImportProgressView: View {
    let job: ImportJob
    let onHide: () -> Void

    private var finished: [String] {
        if case .running(let box) = job.phase.sealedType() { box.value.finished } else { [] }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                Text("Importing your recipe")
                    .font(OpenSimmerFont.headlineMedium)
                    .accessibilityAddTraits(.isHeader)
                ImportSourceCard(source: ImportSourceText(source: job.source))
                VStack(alignment: .leading, spacing: 4) {
                    ForEach(Array(finished.enumerated()), id: \.offset) { _, step in row(step, done: true) }
                    row(ImportText.shared.progress(phase: job.phase).localized, done: false)
                }
                .padding(.horizontal, 4)
            }
            .padding(24)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .safeAreaBar(edge: .bottom) {
            VStack(spacing: 10) {
                ImportFootnote(
                    icon: "checkmark.icloud",
                    text: String(localized: "You can leave. Your server finishes the import even if you close OpenSimmer.")
                )
                Button(action: onHide) {
                    Text("Back to recipes").font(OpenSimmerFont.labelLarge).frame(maxWidth: .infinity, minHeight: 36)
                }
                .buttonStyle(.glass)
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 12)
        }
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Hide, the import keeps going", systemImage: "xmark", action: onHide)
            }
        }
    }

    private func row(_ label: String, done: Bool) -> some View {
        HStack(spacing: 16) {
            Group {
                if done {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 20))
                        .foregroundStyle(OpenSimmerColor.tertiary)
                        .accessibilityLabel("Done")
                } else {
                    ProgressView()
                }
            }
            .frame(width: 24)
            Text(label)
                .font(OpenSimmerFont.bodyLarge.weight(done ? .regular : .semibold))
                .foregroundStyle(done ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
        }
        .frame(minHeight: 40)
        .accessibilityElement(children: .combine)
    }
}

/// A link that gave no recipe, with the other ways to get at it.
struct LinkFailureView: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void
    let onClose: () -> Void
    let onOpenPage: () -> Void

    /// The site is what got in the way, so another way in may help.
    private var siteFailed: Bool {
        switch state.error?.sealedType() {
        case .noRecipe, .siteUnreachable, .rejected: true
        default: false
        }
    }

    private var headline: String {
        if siteFailed { return String(localized: "No recipe came back") }
        if case .lost = state.error?.sealedType() { return String(localized: "No recipe came back") }
        return String(localized: "This link wasn’t imported")
    }

    var body: some View {
        ThemedForm {
            if let url = state.parsedUrl {
                Section { ImportSourceCard(source: ImportSourceText(link: url), container: .formCard).bareFormRow() }
            }
            Section {
                VStack(alignment: .leading, spacing: 8) {
                    Text(headline).font(OpenSimmerFont.headlineSmall).accessibilityAddTraits(.isHeader)
                    Text(message).font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    if case .rejected(let box) = state.error?.sealedType(), let said = box.value.message {
                        Text("Your server said: \(said)").font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
                .padding(.horizontal, 20)
                .bareFormRow()
            }
            if siteFailed {
                Section(themed: "Other ways in") {
                    if state.ai.enabled {
                        way(.Text, "Paste the recipe’s text", "Copy it from the page, and AI sorts it out", icon: "text.alignleft")
                    } else {
                        way(.Text, "Paste the page’s code", "Its HTML, or the recipe’s JSON", icon: "chevron.left.forwardslash.chevron.right")
                    }
                    if state.ai.canReadPhotos {
                        way(.Photos, "Use screenshots", "AI reads them together as one recipe", icon: "camera.viewfinder")
                    }
                }
            }
        }
        .safeAreaBar(edge: .bottom) {
            if siteFailed {
                ImportFooter(label: String(localized: "Open the page here"), icon: "safari", action: onOpenPage)
            } else {
                ImportFooter(label: String(localized: "Try again"), enabled: state.canImport) {
                    onEvent(RecipeImportIntent.ImportClicked.shared)
                }
            }
        }
        .navigationTitle("Import from a link")
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button("Back to the link", systemImage: "chevron.backward") { onEvent(RecipeImportIntent.ErrorDismissed.shared) }
            }
            ToolbarItem(placement: .topBarTrailing) {
                Button("Close", systemImage: "xmark", action: onClose)
            }
        }
    }

    private var message: String {
        if siteFailed {
            return String(localized: "Some sites block servers like yours but open fine on your own device. Open the page here and OpenSimmer sends your server what you see.")
        }
        return state.error.map { ImportText.shared.error(error: $0, way: .Link).localized } ?? ""
    }

    private func way(_ way: ImportWay, _ title: LocalizedStringKey, _ sub: LocalizedStringKey, icon: String) -> some View {
        Button { onEvent(RecipeImportIntent.WayChanged(way: way)) } label: {
            HStack(spacing: 16) {
                Image(systemName: icon).foregroundStyle(OpenSimmerColor.onSurfaceVariant).frame(width: 24).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(OpenSimmerFont.bodyLarge.weight(.medium)).foregroundStyle(OpenSimmerColor.onSurface)
                    Text(sub).font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.outline)
                    .accessibilityHidden(true)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
