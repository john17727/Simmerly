import SwiftUI
import Shared

private let maxProgressSegments = 10

/// Mirrors recipes/presentation/cookmode/CookStepView.kt (design frames 03 and 05 — the same view,
/// the only difference is whether `state.timers` is empty). Renders whichever of image /
/// ingredient chips / detected-duration card the step actually has; a bare text-only step degrades
/// cleanly.
struct CookStepView: View {
    let state: CookModeState
    let nowMillis: Int64
    let onEvent: (CookModeIntent) -> Void
    let onExit: () -> Void

    private var steps: [CookStepUi] { state.steps }

    var body: some View {
        if let step = state.currentStep {
            content(step: step)
        }
    }

    @ViewBuilder
    private func content(step: CookStepUi) -> some View {
        let isLastStep = Int(state.stepIndex) == steps.count - 1
        let nextStepName = steps.count > Int(state.stepIndex) + 1
            ? steps[Int(state.stepIndex) + 1].instruction.summary.localized
            : nil

        VStack(spacing: 0) {
            header(step: step)
            ScrollView {
                StepBody(
                    step: step,
                    timers: state.currentStepTimers,
                    onEvent: onEvent
                )
                .padding(16)
            }
            bottomBar(isLastStep: isLastStep, nextStepName: nextStepName)
        }
        .background(OpenSimmerColor.background)
    }

    private func header(step: CookStepUi) -> some View {
        VStack(spacing: 0) {
            HStack {
                Button(action: onExit) {
                    Image(systemName: "xmark")
                        .foregroundStyle(OpenSimmerColor.onSurface)
                }
                VStack(alignment: .leading, spacing: 0) {
                    Text("STEP \(state.stepIndex + 1) OF \(steps.count)")
                        .font(OpenSimmerFont.labelSmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Text(state.recipe.title.localized)
                        .font(OpenSimmerFont.titleSmall)
                        .lineLimit(1)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.horizontal, 16)
            .frame(height: 64)

            StepProgress(current: Int(state.stepIndex), total: steps.count)
                .padding(.horizontal, 16)

            TimerRail(
                timers: state.timers,
                nowMillis: nowMillis,
                onTimerClick: { _ in onEvent(CookModeIntent.ShowTimerList.shared) },
                onAddTimerClick: { onEvent(CookModeIntent.ShowNewTimerSheet.shared) }
            )
            .padding(.horizontal, 16)
            .padding(.top, 12)
            .padding(.bottom, 4)
        }
    }

    private func bottomBar(isLastStep: Bool, nextStepName: String?) -> some View {
        HStack(spacing: 12) {
            Button(action: { onEvent(CookModeIntent.PreviousStep.shared) }) {
                Image(systemName: "arrow.left")
            }
            .buttonStyle(.bordered)
            .controlSize(.large)
            .frame(width: 48)

            Button {
                onEvent(CookModeIntent.NextStep.shared)
            } label: {
                HStack(spacing: 8) {
                    Text(isLastStep ? "Finish" : nextStepName.map { "Next: \($0)" } ?? "Next step")
                        .lineLimit(1)
                    Image(systemName: isLastStep ? "checkmark" : "arrow.right")
                }
                .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }
}

private struct StepProgress: View {
    let current: Int
    let total: Int

    var body: some View {
        if total <= maxProgressSegments {
            HStack(spacing: 4) {
                ForEach(0..<total, id: \.self) { index in
                    Capsule()
                        .fill(index <= current ? OpenSimmerColor.primary : OpenSimmerColor.outlineVariant)
                        .frame(height: 4)
                }
            }
        } else {
            ProgressView(value: Double(current + 1), total: Double(total))
                .tint(OpenSimmerColor.primary)
        }
    }
}

private struct StepBody: View {
    let step: CookStepUi
    let timers: [StepTimerUi]
    let onEvent: (CookModeIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            if let image = step.instruction.images.first {
                RemoteImage(url: image) {
                    Rectangle().fill(OpenSimmerColor.surfaceContainer)
                }
                .aspectRatio(contentMode: .fit)
                .frame(maxWidth: .infinity)
                .clipShape(RoundedRectangle(cornerRadius: 12))
            }

            Text(step.instruction.summary.localized)
                .font(OpenSimmerFont.headlineMedium)
                .foregroundStyle(OpenSimmerColor.onSurface)

            if !step.ingredients.isEmpty {
                FlowLayout(spacing: 8) {
                    ForEach(step.ingredients, id: \.referenceId) { ingredient in
                        StepIngredientChip(ingredient: ingredient)
                    }
                }
            }

            MarkdownBlocks(markdown: step.instruction.text)
                .font(OpenSimmerFont.recipeBodyLarge)
                .foregroundStyle(OpenSimmerColor.onSurface)

            ForEach(timers, id: \.slot) { timer in
                StepTimerCard(timer: timer, onEvent: onEvent)
            }
        }
    }
}

private struct StepIngredientChip: View {
    let ingredient: IngredientUi

    var body: some View {
        HStack(spacing: 4) {
            if let quantity = ingredient.formattedQuantity(format: AppSettings.shared.amountFormat) {
                Text(quantity).fontWeight(.bold)
            }
            Text(ingredient.chipLabel.localized)
        }
        .font(OpenSimmerFont.bodySmall)
        .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
        .padding(.vertical, 4)
        .padding(.horizontal, 8)
        .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
    }
}

/// A time the step names, ready to start as a timer. A range ("15 to 17 minutes") can't be reduced
/// to one number, so it adds a chip for each length worth offering, the shortest preselected.
private struct StepTimerCard: View {
    let timer: StepTimerUi
    let onEvent: (CookModeIntent) -> Void

    private var title: String {
        let from = timer.time.durationMillis
        guard let to = timer.time.upperBoundMillis, timer.time.isRange else { return formatPresetLength(millis: from) }
        if from % 60_000 == 0 && to % 60_000 == 0 {
            return String(localized: "\(from / 60_000) to \(to / 60_000) min")
        }
        return String(localized: "\(from / 1000) to \(to / 1000) sec")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: "timer")
                    .font(.system(size: 20))
                    .foregroundStyle(OpenSimmerColor.secondary)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title)
                        .font(OpenSimmerFont.titleMedium)
                    Text(timer.setByHand ? "Set for this step" : "From this step")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Button("Start \(formatPresetLength(millis: timer.selectedMillis))") {
                    onEvent(CookModeIntent.StartStepTimer(timer: timer))
                }
                .buttonStyle(.borderedProminent)
                .buttonBorderShape(.capsule)
            }
            if timer.optionsMillis.count > 1 {
                FlowLayout(spacing: 8) {
                    ForEach(timer.optionsMillis.map { $0 }, id: \.self) { option in
                        lengthChip(option)
                    }
                }
            }
        }
        .padding(12)
        .background(OpenSimmerColor.primary.opacity(0.08), in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.primaryContainer, lineWidth: 1))
    }

    private func lengthChip(_ option: Int64) -> some View {
        let isSelected = option == timer.selectedMillis
        return Button {
            onEvent(
                ExportedKotlinPackages.dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit
                    .selectRangeOptionMillis(slot: timer.slot, millis: option)
            )
        } label: {
            Text(formatPresetLength(millis: option))
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(isSelected ? OpenSimmerColor.onPrimary : OpenSimmerColor.onSurface)
                .padding(.horizontal, 16)
                .frame(height: 40)
                .background(
                    isSelected ? OpenSimmerColor.primary : OpenSimmerColor.surface,
                    in: RoundedRectangle(cornerRadius: 8)
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 8)
                        .strokeBorder(isSelected ? OpenSimmerColor.primary : OpenSimmerColor.outlineVariant, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
