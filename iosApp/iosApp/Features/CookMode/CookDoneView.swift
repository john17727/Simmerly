import SwiftUI
import Shared

/// Mirrors recipes/presentation/cookmode/CookDoneView.kt (design frame 07). Tapping Done fires
/// `CookModeIntent.FinishCooking`, which records last-made and a "Cooked" timeline event
/// (the note as its message) unconditionally, and the star rating only if the cook actually
/// tapped one — see the ViewModel for why.
struct CookDoneView: View {
    let state: CookModeState
    let onEvent: (CookModeIntent) -> Void
    let onExit: () -> Void

    private var stepCount: Int { state.steps.count }

    private var elapsedMinutes: Int64 {
        guard let started = state.cookingStartedAtMillis else { return 0 }
        let finished = state.cookingFinishedAtMillis ?? state.nowMillis
        return max((finished - started) / 60_000, 1)
    }

    private var stepsText: String {
        stepCount == 1 ? String(localized: "1 step") : String(localized: "\(stepCount) steps")
    }

    private var minutesText: String {
        elapsedMinutes == 1 ? String(localized: "1 minute") : String(localized: "\(elapsedMinutes) minutes")
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button(action: onExit) {
                    Image(systemName: "xmark")
                        .foregroundStyle(OpenSimmerColor.onSurface)
                }
                Spacer()
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 8)

            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    RemoteImage(url: state.recipe.image, targetSize: CGSize(width: 400, height: 260)) {
                        Rectangle().fill(OpenSimmerColor.surfaceContainer)
                    }
                    .frame(height: 260)
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                    VStack(alignment: .leading, spacing: 8) {
                        Text("Plated.")
                            .font(OpenSimmerFont.headlineLarge)
                        Text("\(stepsText), \(minutesText). Rate it while it is still in front of you.")
                        .font(OpenSimmerFont.bodyLarge)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }

                    HStack(spacing: 4) {
                        ForEach(1...5, id: \.self) { star in
                            Button(action: { onEvent(CookModeIntent.SetRating(rating: Int32(star))) }) {
                                Image(systemName: star <= Int(state.rating) ? "star.fill" : "star")
                                    .font(.system(size: 28))
                                    .foregroundStyle(OpenSimmerColor.primary)
                            }
                            .accessibilityLabel("Rate \(star) stars")
                        }
                    }

                    HStack(spacing: 8) {
                        Image(systemName: "bubble.left")
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        TextField(
                            "Leave a note for next time",
                            text: Binding(
                                get: { state.noteDraft },
                                set: { onEvent(CookModeIntent.UpdateNote(text: $0)) }
                            )
                        )
                    }
                    .padding(12)
                    .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
                }
                .padding(.horizontal, 24)
            }

            VStack(spacing: 20) {
                Button {
                    // Leaving is up to the view model, once the cook is saved.
                    onEvent(CookModeIntent.FinishCooking.shared)
                } label: {
                    Group {
                        if state.isSaving { ProgressView() } else { Text("Done") }
                    }
                    .frame(maxWidth: .infinity)
                }
                .disabled(state.isSaving)
                .buttonStyle(.borderedProminent)
                .controlSize(.large)

                Button("Back to the recipe", action: onExit)
                    .frame(maxWidth: .infinity)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
        }
        .background(OpenSimmerColor.background)
    }
}
