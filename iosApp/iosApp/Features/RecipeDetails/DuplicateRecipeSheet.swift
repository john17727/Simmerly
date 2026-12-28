import SwiftUI
import Shared

/// Names the copy before it's made. Mirrors `DuplicateRecipeDialog.kt`.
struct DuplicateRecipeSheet: View {
    let state: DuplicateState
    let onEvent: (RecipeDetailsIntent) -> Void

    var body: some View {
        VStack(spacing: 0) {
            SheetHeader(title: "Duplicate recipe", subtitle: nil, onClose: { onEvent(RecipeDetailsIntent.DismissDuplicate.shared) })
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    OutlinedInput(
                        label: String(localized: "Name"),
                        text: Binding(get: { state.name }, set: { onEvent(RecipeDetailsIntent.DuplicateNameChanged(name: $0)) }),
                        enabled: !state.isSubmitting,
                        error: state.isNameMissing ? String(localized: "Give the copy a name") : nil,
                        help: String(localized: "You can change this later"),
                        fill: OpenSimmerColor.surface,
                        onSubmit: submit
                    )
                    Text("The copy keeps the photo, ingredients, steps, tags and notes. Comments and the timeline stay with the original.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    if state.failed {
                        StatusLine(
                            icon: "exclamationmark.circle.fill",
                            text: String(localized: "Couldn't duplicate the recipe. Your server didn't answer."),
                            color: OpenSimmerColor.error
                        )
                    }
                    FilledButton(
                        title: state.isSubmitting ? String(localized: "Duplicating…")
                            : state.failed ? String(localized: "Try again") : String(localized: "Duplicate"),
                        icon: "plus.square.on.square",
                        busy: state.isSubmitting,
                        enabled: !state.isSubmitting && !state.isNameMissing,
                        action: submit
                    )
                }
                .padding(EdgeInsets(top: 8, leading: 16, bottom: 24, trailing: 16))
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .interactiveDismissDisabled(state.isSubmitting)
        .presentationDetents([.medium, .large])
        .presentationSizing(.form)
        .presentationBackground(OpenSimmerColor.surface)
    }

    private func submit() {
        guard !state.isSubmitting, !state.isNameMissing else { return }
        onEvent(RecipeDetailsIntent.ConfirmDuplicate.shared)
    }
}

/// The title of a sheet about one recipe, with the recipe's name under it.
struct SheetHeader: View {
    let title: LocalizedStringKey
    let subtitle: String?
    let onClose: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .accessibilityAddTraits(.isHeader)
                if let subtitle {
                    Text(subtitle)
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Button(action: onClose) {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Close")
        }
        .padding(EdgeInsets(top: 20, leading: 24, bottom: 12, trailing: 8))
    }
}
