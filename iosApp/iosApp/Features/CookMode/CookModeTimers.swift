import SwiftUI
import Shared

/// Ports of recipes/presentation/cookmode/CookModeTimers.kt: the timer rail pinned above every
/// step, the timer-list sheet, and the new-timer sheet. `CookTimerUi`'s `remaining` is a
/// `kotlin.time.Duration`, which bridges to Swift as an opaque raw value rather than a millisecond
/// count — every call site here goes through the `…Millis` accessors added in commonMain instead.

// MARK: - What a timer looks like

/// A timer's color says what it is doing: coral runs, gray is paused, dark is done.
@MainActor
private struct TimerStyle {
    let container: Color
    let content: Color
    let supporting: Color
    let accent: Color
    let track: Color
    let outline: Color

    init(timer: CookTimerUi, finished: Bool) {
        if timer.isRemoved || timer.isPaused {
            container = OpenSimmerColor.surfaceContainer
            content = OpenSimmerColor.onSurface
            supporting = OpenSimmerColor.onSurfaceVariant
            accent = OpenSimmerPalette.neutral500
            track = OpenSimmerColor.outlineVariant
            outline = OpenSimmerColor.outline
        } else if finished {
            container = OpenSimmerColor.inverseSurface
            content = OpenSimmerColor.inverseOnSurface
            supporting = OpenSimmerColor.inverseOnSurface.opacity(0.85)
            accent = OpenSimmerColor.inversePrimary
            track = OpenSimmerColor.inverseSurface
            outline = OpenSimmerPalette.neutral500
        } else {
            container = OpenSimmerColor.primary.opacity(0.08)
            content = OpenSimmerColor.onSurface
            supporting = OpenSimmerColor.onSurfaceVariant
            accent = OpenSimmerColor.primary
            track = OpenSimmerColor.primaryContainer
            outline = OpenSimmerColor.outline
        }
    }
}

/// Finished timers first, then running ones by what's left, then paused ones.
private func inDisplayOrder(_ timers: [CookTimerUi], nowMillis: Int64) -> [CookTimerUi] {
    ExportedKotlinPackages.dev.juanrincon.opensimmer.recipes.presentation.cookmode.models
        .inDisplayOrder(timers, nowMillis: nowMillis)
}

private extension CookTimerUi {
    /// What's left on the timer, or "Done".
    func readout(nowMillis: Int64) -> String {
        isFinished(nowMillis: nowMillis)
            ? String(localized: "Done")
            : formatTimer(millis: remainingMillis(nowMillis: nowMillis))
    }

    /// "2 min ago", "paused" or "until 6:31 PM".
    func status(nowMillis: Int64) -> String {
        guard let deadline = deadlineEpochMillis else { return String(localized: "paused") }
        if isFinished(nowMillis: nowMillis) {
            let minutes = minutesSinceFinished(nowMillis: nowMillis)
            return minutes == 0 ? String(localized: "just now") : String(localized: "\(minutes) min ago")
        }
        let time = Date(timeIntervalSince1970: Double(deadline) / 1000).formatted(date: .omitted, time: .shortened)
        return String(localized: "until \(time)")
    }
}

// MARK: - Rail

/// The row of timer chips pinned above every step, plus the "add timer" affordance. Shows a "No
/// timers running" line instead of an empty rail. A finished timer comes to the front.
struct TimerRail: View {
    let timers: [CookTimerUi]
    let nowMillis: Int64
    let onTimerClick: (String) -> Void
    let onAddTimerClick: () -> Void

    var body: some View {
        let shown = inDisplayOrder(timers.filter { !$0.isRemoved }, nowMillis: nowMillis)
        let finishedIds = shown.filter { $0.isFinished(nowMillis: nowMillis) }.map(\.id)
        HStack(spacing: 8) {
            if shown.isEmpty {
                HStack(spacing: 8) {
                    Image(systemName: "timer")
                        .font(.system(size: 14))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Text("No timers running")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                ScrollViewReader { scroll in
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(shown, id: \.id) { timer in
                                TimerChip(timer: timer, nowMillis: nowMillis, onClick: { onTimerClick(timer.id) })
                            }
                        }
                    }
                    .onChange(of: finishedIds) { _, ids in
                        if let first = ids.first { withAnimation { scroll.scrollTo(first, anchor: .leading) } }
                    }
                }
            }
            AddTimerButton(action: onAddTimerClick)
        }
    }
}

private struct AddTimerButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "plus")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 40, height: 40)
                .overlay(
                    RoundedRectangle(cornerRadius: 8)
                        .strokeBorder(OpenSimmerColor.outline, style: StrokeStyle(lineWidth: 1, dash: [4, 4]))
                )
        }
        .accessibilityLabel("Add timer")
    }
}

private struct TimerChip: View {
    let timer: CookTimerUi
    let nowMillis: Int64
    let onClick: () -> Void

    var body: some View {
        let finished = timer.isFinished(nowMillis: nowMillis)
        let style = TimerStyle(timer: timer, finished: finished)
        Button(action: onClick) {
            HStack(spacing: 8) {
                ZStack {
                    if finished {
                        Image(systemName: "bell.and.waves.left.and.right.fill")
                            .font(.system(size: 16))
                            .foregroundStyle(style.accent)
                    } else {
                        TimerRing(
                            fraction: timer.remainingFraction(nowMillis: nowMillis),
                            color: style.accent,
                            trackColor: style.track
                        )
                        if timer.isPaused {
                            Image(systemName: "pause.fill")
                                .font(.system(size: 9))
                                .foregroundStyle(style.supporting)
                                .accessibilityLabel("paused")
                        }
                    }
                }
                .frame(width: 24, height: 24)
                VStack(alignment: .leading, spacing: 0) {
                    Text(timer.readout(nowMillis: nowMillis))
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(style.content)
                    Text(timer.label.localized)
                        .font(OpenSimmerFont.labelSmall)
                        .foregroundStyle(style.supporting)
                        .lineLimit(1)
                }
                .frame(maxWidth: 200, alignment: .leading)
                .fixedSize(horizontal: true, vertical: false)
            }
            .padding(.leading, 10)
            .padding(.trailing, 12)
            .padding(.vertical, 8)
            .background(style.container, in: RoundedRectangle(cornerRadius: 8))
            .overlay(
                RoundedRectangle(cornerRadius: 8).strokeBorder(finished ? style.container : style.track, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Timer list sheet

struct TimerListSheet: View {
    let timers: [CookTimerUi]
    let nowMillis: Int64
    let onDismiss: () -> Void
    let onAddTimer: () -> Void
    let onEvent: (CookModeIntent) -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    if timers.isEmpty {
                        Text("No timers yet.")
                            .font(OpenSimmerFont.bodyMedium)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .padding(.vertical, 16)
                    } else {
                        ForEach(inDisplayOrder(timers, nowMillis: nowMillis), id: \.id) { timer in
                            TimerRow(timer: timer, nowMillis: nowMillis, onEvent: onEvent)
                        }
                    }
                    HStack(spacing: 8) {
                        Image(systemName: "bell.badge")
                            .font(.system(size: 14))
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        Text("Timers keep running if you leave cook mode.")
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    .padding(.top, 8)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 24)
            }
            .navigationTitle("Timers")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Add timer", action: onAddTimer)
                }
            }
        }
    }
}

/// A timer with everything that can be done to it.
private struct TimerRow: View {
    let timer: CookTimerUi
    let nowMillis: Int64
    let onEvent: (CookModeIntent) -> Void

    private var name: String { timer.label.localized }

    var body: some View {
        let finished = timer.isFinished(nowMillis: nowMillis)
        let style = TimerStyle(timer: timer, finished: finished)
        HStack(spacing: 12) {
            if timer.isRemoved {
                Text(timer.isUnnamed ? "Timer removed" : "\(name) timer removed")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .lineLimit(2)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Button("Undo") { onEvent(CookModeIntent.UndoRemoveTimer(id: timer.id)) }
                    .font(OpenSimmerFont.labelLarge.weight(.semibold))
                    .foregroundStyle(OpenSimmerColor.primary)
                    .padding(.trailing, 8)
            } else {
                toggle(finished: finished, style: style)
                VStack(alignment: .leading, spacing: 0) {
                    Text(timer.readout(nowMillis: nowMillis))
                        .font(OpenSimmerFont.headlineSmall)
                        .foregroundStyle(timer.isPaused ? style.supporting : style.content)
                        .lineLimit(1)
                    // Only the name gives way when there's no room for both.
                    HStack(spacing: 0) {
                        Text(name).lineLimit(1)
                        Text(verbatim: " · \(timer.status(nowMillis: nowMillis))").fixedSize()
                    }
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(style.supporting)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Button { onEvent(CookModeIntent.AddMinute(id: timer.id)) } label: {
                    Text("+1 min")
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(style.content)
                        .fixedSize()
                        .padding(.horizontal, 12)
                        .frame(height: 36)
                        .overlay(Capsule().strokeBorder(style.outline, lineWidth: 1))
                        .contentShape(Capsule())
                }
                .accessibilityLabel("Add 1 minute to \(name)")
                Button { onEvent(CookModeIntent.RemoveTimer(id: timer.id)) } label: {
                    Image(systemName: "xmark")
                        .foregroundStyle(style.supporting)
                        .frame(width: 40, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(finished ? "Dismiss \(name)" : "Remove \(name)")
            }
        }
        .buttonStyle(.plain)
        .frame(minHeight: 48)
        .padding(.vertical, 12)
        .padding(.leading, 12)
        .padding(.trailing, 8)
        .background(style.container, in: RoundedRectangle(cornerRadius: 12))
    }

    /// The ring is the pause button. A finished timer has nothing to pause, so it shows a bell.
    @ViewBuilder
    private func toggle(finished: Bool, style: TimerStyle) -> some View {
        if finished {
            Image(systemName: "bell.and.waves.left.and.right.fill")
                .font(.system(size: 22))
                .foregroundStyle(style.accent)
                .frame(width: 48, height: 48)
                .accessibilityHidden(true)
        } else {
            Button {
                if timer.isPaused {
                    onEvent(CookModeIntent.ResumeTimer(id: timer.id))
                } else {
                    onEvent(CookModeIntent.PauseTimer(id: timer.id))
                }
            } label: {
                ZStack {
                    TimerRing(
                        fraction: timer.remainingFraction(nowMillis: nowMillis),
                        color: style.accent,
                        trackColor: style.track
                    )
                    Image(systemName: timer.isPaused ? "play.fill" : "pause.fill")
                        .font(.system(size: 16))
                        .foregroundStyle(style.accent)
                }
                .padding(1.5)
                .frame(width: 48, height: 48)
                .contentShape(Circle())
            }
            .accessibilityLabel(timer.isPaused ? "Resume \(name)" : "Pause \(name)")
        }
    }
}

// MARK: - New timer sheet

struct NewTimerSheet: View {
    let draft: NewTimerDraft
    let presets: [TimerPreset]
    let onDraftChange: (NewTimerDraft) -> Void
    let onDismiss: () -> Void
    let onConfirm: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("New timer")
                .font(OpenSimmerFont.headlineSmall)
                .padding(.top, 16)

            DurationWheelRow(
                hours: Binding(get: { Int(draft.hours) }, set: { onDraftChange(changed(hours: $0)) }),
                minutes: Binding(get: { Int(draft.minutes) }, set: { onDraftChange(changed(minutes: $0)) }),
                seconds: Binding(get: { Int(draft.seconds) }, set: { onDraftChange(changed(seconds: $0)) })
            )
            .frame(height: 180)

            TextField(
                "Name",
                text: Binding(get: { draft.label }, set: { onDraftChange(changed(label: $0)) }),
                prompt: Text("What’s it for?")
            )
            .textFieldStyle(.roundedBorder)

            if !presets.isEmpty {
                Text("FROM THIS RECIPE")
                    .font(OpenSimmerFont.labelSmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)

                PresetChipRow(presets: presets) { preset in
                    onDraftChange(
                        draft.withPreset(
                            preset: preset,
                            name: preset.name?.localized ?? "",
                            presetNames: presets.compactMap { $0.name?.localized }
                        )
                    )
                }
            }

            HStack(spacing: 12) {
                Button("Cancel", action: onDismiss)
                    .buttonStyle(.bordered)
                    .frame(maxWidth: .infinity)

                Button {
                    onConfirm()
                } label: {
                    Label("Start", systemImage: "play.fill")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .disabled(draft.hours == 0 && draft.minutes == 0 && draft.seconds == 0)
            }
            .controlSize(.large)
            .padding(.bottom, 8)

            Spacer(minLength: 0)
        }
        .padding(.horizontal, 24)
    }

    private func changed(
        hours: Int? = nil, minutes: Int? = nil, seconds: Int? = nil, label: String? = nil
    ) -> NewTimerDraft {
        draft.copy(
            hours: hours.map { Int32($0) } ?? draft.hours,
            minutes: minutes.map { Int32($0) } ?? draft.minutes,
            seconds: seconds.map { Int32($0) } ?? draft.seconds,
            label: label ?? draft.label
        )
    }
}

private struct PresetChipRow: View {
    let presets: [TimerPreset]
    let onSelect: (TimerPreset) -> Void

    var body: some View {
        FlowLayout(spacing: 8) {
            ForEach(Array(presets.enumerated()), id: \.offset) { _, preset in
                Button(action: { onSelect(preset) }) {
                    Text(preset.label.localized)
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 8))
                        .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
                }
                .buttonStyle(.plain)
            }
        }
    }
}

/// Native `Picker(.wheel)` replaces Compose's 2000-item looping `LazyColumn` — iOS's own wheel
/// picker already handles the "spin past a boundary" case Compose had to build by hand.
private struct DurationWheelRow: View {
    @Binding var hours: Int
    @Binding var minutes: Int
    @Binding var seconds: Int

    var body: some View {
        HStack(spacing: 4) {
            Picker("Hours", selection: $hours) {
                ForEach(0..<24) { value in
                    Text(String(format: "%02d", value)).tag(value)
                }
            }
            .pickerStyle(.wheel)
            .frame(maxWidth: .infinity)

            Text("hr")
                .font(OpenSimmerFont.labelSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)

            Picker("Minutes", selection: $minutes) {
                ForEach(0..<60) { value in
                    Text(String(format: "%02d", value)).tag(value)
                }
            }
            .pickerStyle(.wheel)
            .frame(maxWidth: .infinity)

            Text("min")
                .font(OpenSimmerFont.labelSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)

            Picker("Seconds", selection: $seconds) {
                ForEach(0..<60) { value in
                    Text(String(format: "%02d", value)).tag(value)
                }
            }
            .pickerStyle(.wheel)
            .frame(maxWidth: .infinity)

            Text("sec")
                .font(OpenSimmerFont.labelSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
    }
}

// MARK: - Shared helpers

private struct TimerRing: View {
    let fraction: Float
    let color: Color
    let trackColor: Color
    var lineWidth: CGFloat = 3

    var body: some View {
        ZStack {
            Circle().stroke(trackColor, style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
            Circle()
                .trim(from: 0, to: CGFloat(min(max(fraction, 0), 1)))
                .stroke(color, style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
                .rotationEffect(.degrees(-90))
        }
    }
}

/// "3:07", or "1:04:30" from an hour up. Part of a second counts as a whole one, so a running timer
/// never reads 0:00.
func formatTimer(millis: Int64) -> String {
    let total = (max(millis, 0) + 999) / 1000
    let hours = total / 3600
    let minutes = total / 60 % 60
    let seconds = String(format: "%02d", Int(total % 60))
    if hours > 0 { return "\(hours):\(String(format: "%02d", Int(minutes))):\(seconds)" }
    return "\(minutes):\(seconds)"
}

/// "8 min", "45 sec" or "1 min 30 sec".
func formatPresetLength(millis: Int64) -> String {
    let minutes = millis / 60_000
    let seconds = millis / 1000 % 60
    if minutes == 0 { return String(localized: "\(seconds) sec") }
    if seconds == 0 { return String(localized: "\(minutes) min") }
    return String(localized: "\(minutes) min \(seconds) sec")
}
