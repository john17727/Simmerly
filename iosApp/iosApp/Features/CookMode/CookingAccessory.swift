import SwiftUI
import Shared

/// The strip above the tab bar while something is being cooked: the step, and the timer that matters
/// most with its pause button. Dark once that timer is done. Tapping it goes back to cook mode.
///
/// Scrolling folds the tab bar and moves the strip between the tab and the search button, where only
/// the essentials fit.
struct CookingAccessory: View {
    let model: CookModeModel
    let onOpen: () -> Void
    @Environment(\.tabViewBottomAccessoryPlacement) private var placement

    private var state: CookModeState { model.state }
    private var isInline: Bool { placement == .inline }

    var body: some View {
        let now = model.nowMillis
        let timers = inDisplayOrder(state.timers.filter { !$0.isRemoved }, nowMillis: now)
        let timer = timers.first
        let finished = timer?.isFinished(nowMillis: now) == true
        let content = finished ? OpenSimmerColor.inverseOnSurface : OpenSimmerColor.onSurface
        let supporting = finished
            ? OpenSimmerColor.inverseOnSurface.opacity(0.85)
            : OpenSimmerColor.onSurfaceVariant

        HStack(spacing: 4) {
            Button(action: onOpen) {
                HStack(spacing: 10) {
                    RecipeThumbnail(imageUrl: state.recipe.image, size: isInline ? 28 : 34, cornerRadius: 17)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(title(timer: timer, finished: finished))
                            .font(OpenSimmerFont.titleSmall)
                            .foregroundStyle(content)
                        Text(line(timerCount: timers.count, finished: finished))
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(supporting)
                    }
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if let timer, !finished {
                        Text(timer.readout(nowMillis: now))
                            .font(OpenSimmerFont.titleMedium)
                            .monospacedDigit()
                            .foregroundStyle(timer.isPaused ? supporting : content)
                            .fixedSize()
                    }
                }
                .frame(maxHeight: .infinity)
                .contentShape(Rectangle())
            }
            .accessibilityHint("Back to cooking \(state.recipe.title.localized)")
            if let timer {
                if finished {
                    if !isInline { addMinute(timer, color: content) }
                    iconButton("xmark", label: "Dismiss \(timer.label.localized)", color: content) {
                        model.send(CookModeIntent.RemoveTimer(id: timer.id))
                    }
                } else if timer.isPaused {
                    iconButton("play.fill", label: "Resume \(timer.label.localized)", color: content) {
                        model.send(CookModeIntent.ResumeTimer(id: timer.id))
                    }
                } else {
                    iconButton("pause.fill", label: "Pause \(timer.label.localized)", color: content) {
                        model.send(CookModeIntent.PauseTimer(id: timer.id))
                    }
                }
            } else {
                Image(systemName: "chevron.up")
                    .foregroundStyle(supporting)
                    .frame(width: 40)
                    .accessibilityHidden(true)
            }
        }
        .buttonStyle(.plain)
        .padding(.leading, isInline ? 8 : 10)
        .padding(.trailing, 4)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        // Covers the glass capsule the system draws; nothing tints the container itself.
        .background(finished ? OpenSimmerColor.inverseSurface : Color.clear)
        .animation(.easeInOut(duration: 0.2), value: finished)
    }

    private func title(timer: CookTimerUi?, finished: Bool) -> String {
        guard let timer else { return state.recipe.title.localized }
        let name = timer.label.localized
        if isInline { return name }
        return finished ? String(localized: "\(name) is done") : state.recipe.title.localized
    }

    /// Where the cook is. With several timers going, how many takes the place of the step's name.
    private func line(timerCount: Int, finished: Bool) -> String {
        if finished { return isInline ? String(localized: "Done") : state.recipe.title.localized }
        switch state.phase {
        case .MISE_EN_PLACE: return String(localized: "Mise en place")
        case .DONE: return String(localized: "All steps done")
        case .STEPS:
            let number = Int(state.stepIndex) + 1
            if isInline { return String(localized: "Step \(number)") }
            let step = String(localized: "Step \(number) of \(state.steps.count)")
            let rest = timerCount > 1
                ? String(localized: "\(timerCount) timers")
                : state.currentStep?.instruction.summary.localized ?? ""
            return rest.isEmpty ? step : "\(step) · \(rest)"
        }
    }

    private func addMinute(_ timer: CookTimerUi, color: Color) -> some View {
        Button { model.send(CookModeIntent.AddMinute(id: timer.id)) } label: {
            Text("+1 min")
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(color)
                .fixedSize()
                .padding(.horizontal, 8)
                .frame(maxHeight: .infinity)
                .contentShape(Rectangle())
        }
        .accessibilityLabel("Add 1 minute to \(timer.label.localized)")
    }

    private func iconButton(
        _ systemImage: String, label: LocalizedStringKey, color: Color, action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .foregroundStyle(color)
                .frame(width: 40)
                .frame(maxHeight: .infinity)
                .contentShape(Rectangle())
        }
        .accessibilityLabel(label)
    }
}
