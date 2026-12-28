import SwiftUI
import Shared

/// What the Reminders screen can change, so the view can be shown with any state.
struct RemindersActions {
    var setMealEnabled: (Bool) -> Void = { _ in }
    var setMealTime: (LocalTime) -> Void = { _ in }
    var selectMeal: (MealType) -> Void = { _ in }
    var setNudge: (Bool) -> Void = { _ in }
    var setCookEnabled: (Bool) -> Void = { _ in }
    var setReadyBy: (LocalTime) -> Void = { _ in }
    var setPlanEnabled: (Bool) -> Void = { _ in }
    var selectPlanDay: (DayOfWeek) -> Void = { _ in }
    var setPlanTime: (LocalTime) -> Void = { _ in }
    var fixNotifications: () -> Void = {}
}

extension RemindersActions {
    @MainActor
    init(_ model: RemindersModel) {
        self.init(
            setMealEnabled: model.setMealEnabled,
            setMealTime: model.setMealTime,
            selectMeal: model.selectMeal,
            setNudge: model.setNudge,
            setCookEnabled: model.setCookEnabled,
            setReadyBy: model.setReadyBy,
            setPlanEnabled: model.setPlanEnabled,
            selectPlanDay: model.selectPlanDay,
            setPlanTime: model.setPlanTime,
            fixNotifications: model.fixNotifications
        )
    }
}

extension RemindersView {
    @MainActor
    init(model: RemindersModel) {
        self.init(state: model.state, actions: RemindersActions(model))
    }
}

/// The three reminders, a mock of the next notification, and a banner when they can't be shown.
/// Mirrors `RemindersBody` in profile/presentation/RemindersScreen.kt.
struct RemindersView: View {
    let state: RemindersUiState
    let actions: RemindersActions

    var body: some View {
        let r = state.reminders
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if state.blocked {
                    BlockedBanner(status: state.notifications, onFix: actions.fixNotifications)
                }

                NotificationPreview(state: state)
                    .opacity(state.blocked ? 0.5 : 1)

                ReminderCard(
                    icon: "fork.knife",
                    title: mealTitle(r.meal.meal),
                    subtitle: r.meal.enabled
                        ? String(localized: "Every day at \(clock(r.meal.time))")
                        : String(localized: "Off"),
                    isOn: r.meal.enabled,
                    onChange: actions.setMealEnabled
                ) {
                    TimeRow(label: String(localized: "Time"), time: r.meal.time, onPick: actions.setMealTime)
                    VStack(alignment: .leading, spacing: 8) {
                        Text("About").font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        MealChips(selected: r.meal.meal, onSelect: actions.selectMeal)
                    }
                    NudgeRow(isOn: r.meal.nudgeWhenEmpty, onChange: actions.setNudge)
                }

                ReminderCard(
                    icon: "frying.pan",
                    title: String(localized: "Time to start cooking"),
                    subtitle: r.cook.enabled
                        ? String(localized: "Works back from each recipe’s total time")
                        : String(localized: "Off · needs a recipe’s total time"),
                    isOn: r.cook.enabled,
                    onChange: actions.setCookEnabled,
                    spacing: 8
                ) {
                    TimeRow(label: String(localized: "Dinner ready by"), time: r.cook.readyBy, onPick: actions.setReadyBy)
                    Caption(text: cookCaption)
                }

                ReminderCard(
                    icon: "calendar.badge.clock",
                    title: String(localized: "Plan next week"),
                    subtitle: r.plan.enabled
                        ? String(localized: "\(RemindersIos.shared.dayName(day: r.plan.day))s at \(clock(r.plan.time))")
                        : String(localized: "Off"),
                    isOn: r.plan.enabled,
                    onChange: actions.setPlanEnabled
                ) {
                    Caption(text: String(localized: "Starts on your household’s first day of the week"))
                    WeekdayRow(firstDay: state.firstDayOfWeek, selected: r.plan.day, onSelect: actions.selectPlanDay)
                    TimeRow(label: String(localized: "Time"), time: r.plan.time, onPick: actions.setPlanTime)
                }

                HStack(alignment: .top, spacing: 8) {
                    Image(systemName: "info.circle")
                        .font(.system(size: 14))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Caption(text: String(localized: "Reminders are scheduled on this device from your synced meal plan, so they still arrive when you’re offline. They’re not sent by your Mealie server."))
                }
                .padding(.horizontal, 4)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
            .animation(.snappy, value: r.meal.enabled)
            .animation(.snappy, value: r.cook.enabled)
            .animation(.snappy, value: r.plan.enabled)
            .animation(.snappy, value: state.blocked)
        }
        .background(OpenSimmerColor.surface)
        .navigationTitle("Reminders")
        .navigationBarTitleDisplayMode(.large)
    }

    private var cookCaption: String {
        guard let tonight = state.cookTonight else {
            return String(localized: "Recipes without a total time don’t get this reminder.")
        }
        let takes = ExportedKotlinPackages.dev.juanrincon.opensimmer.reminders.domain.formatMinutes(minutes: tonight.minutes).localized
        return String(localized: "Tonight that’s a nudge at \(clock(tonight.at)). \(tonight.recipeName) takes \(takes). Recipes without a total time don’t get this reminder.")
    }
}

// MARK: - Banner and preview

private struct BlockedBanner: View {
    let status: NotificationStatus
    let onFix: () -> Void

    var body: some View {
        let notAsked = status == .NotAsked
        VStack(alignment: .trailing, spacing: 12) {
            HStack(alignment: .top, spacing: 12) {
                IconCircle(icon: "bell.slash", on: true)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Notifications are off for OpenSimmer")
                        .font(OpenSimmerFont.bodyLarge.weight(.semibold))
                        .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
                    Text(notAsked
                        ? "Your reminders are saved, but they can’t show up until you allow notifications."
                        : "Your reminders are saved, but they can’t show up until you allow notifications in Settings.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            Button(action: onFix) {
                HStack(spacing: 8) {
                    Text(notAsked ? "Allow notifications" : "Open Settings")
                    if !notAsked { Image(systemName: "arrow.up.forward.app").font(.system(size: 14, weight: .semibold)) }
                }
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.onPrimary)
                .padding(.horizontal, 20)
                .frame(minHeight: 40)
                .background(OpenSimmerColor.primary, in: Capsule())
            }
            .buttonStyle(.plain)
        }
        .padding(16)
        .background(OpenSimmerColor.primaryContainer.opacity(0.35), in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.primaryContainer, lineWidth: 1))
        .transition(.opacity.combined(with: .move(edge: .top)))
    }
}

/// A mock notification: the next real planned meal when there is one, else sample copy.
private struct NotificationPreview: View {
    let state: RemindersUiState

    var body: some View {
        let reminder = state.reminders.meal
        let preview = state.preview
        let sample = sampleCopy(reminder.meal)
        let title = preview?.title.localized ?? sample.title
        let body = preview?.body.localized ?? sample.body
        PreviewStage(
            caption: String(localized: "Preview. Add to list opens that day’s recipes, ready to add to a list."),
            cardSpacing: 8
        ) {
            HStack(spacing: 8) {
                Image(systemName: "frying.pan.fill")
                    .font(.system(size: 11))
                    .foregroundStyle(OpenSimmerColor.onPrimary)
                    .frame(width: 20, height: 20)
                    .background(OpenSimmerColor.primary, in: RoundedRectangle(cornerRadius: 6))
                Text("OpenSimmer")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(clock(reminder.time)).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 0) {
                    Text(title).font(OpenSimmerFont.bodyMedium.weight(.semibold)).foregroundStyle(OpenSimmerColor.onSurface)
                    Text(body).font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if preview == nil {
                    Image("recipe_3").resizable().scaledToFill().frame(width: 44, height: 44).clipShape(RoundedRectangle(cornerRadius: 8))
                } else if let url = preview?.imageUrl {
                    RemoteImage(url: url, targetSize: CGSize(width: 44, height: 44)) {
                        OpenSimmerColor.surfaceContainerHigh
                    } failure: {
                        OpenSimmerColor.surfaceContainerHigh
                    }
                    .frame(width: 44, height: 44)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                }
            }
            if preview == nil || preview?.recipeId != nil {
                HStack(spacing: 16) {
                    ActionLabel(text: String(localized: "View recipe"))
                    if preview == nil || preview?.addToList == true {
                        ActionLabel(text: String(localized: "Add to list"))
                    }
                }
                .padding(.top, 2)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Example notification. \(title). \(body)")
    }

    private func sampleCopy(_ meal: MealType) -> (title: String, body: String) {
        switch meal {
        case .Breakfast:
            (String(localized: "This morning: Lemon ricotta pancakes"), String(localized: "Ready in 25 min. Serves 4."))
        case .Lunch:
            (String(localized: "Lunch today: Homemade Pizza"), String(localized: "Dough needs 1 h to rise. Serves 2."))
        default:
            (String(localized: "Tonight: Sheet Pan Chicken and Roasted Carrots +1 more"),
             String(localized: "Ready in 40 min. Serves 4. Also planned: Caesar Salad."))
        }
    }
}

private struct ActionLabel: View {
    let text: String

    var body: some View {
        Text(text).font(OpenSimmerFont.labelLarge.weight(.semibold)).foregroundStyle(OpenSimmerColor.primary)
    }
}

// MARK: - Cards and rows

/// A reminder's switch row, with its options below while it's on.
private struct ReminderCard<Options: View>: View {
    let icon: String
    let title: String
    let subtitle: String
    let isOn: Bool
    let onChange: (Bool) -> Void
    var spacing: CGFloat = 12
    @ViewBuilder let options: Options

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Toggle(isOn: Binding(get: { isOn }, set: { onChange($0) }).toggleHaptic()) {
                HStack(spacing: 16) {
                    IconCircle(icon: icon, on: isOn)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(title).font(OpenSimmerFont.bodyLarge.weight(.medium)).foregroundStyle(OpenSimmerColor.onSurface)
                        Text(subtitle).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
            }
            .tint(OpenSimmerColor.primary)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(minHeight: 72)
            if isOn {
                VStack(alignment: .leading, spacing: spacing) { options }
                    .padding(EdgeInsets(top: 4, leading: 72, bottom: 16, trailing: 16))
                    .transition(.opacity)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

private struct IconCircle: View {
    let icon: String
    let on: Bool

    var body: some View {
        Image(systemName: icon)
            .font(.system(size: 18))
            .foregroundStyle(on ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
            .frame(width: 40, height: 40)
            .background(on ? OpenSimmerColor.primaryContainer : OpenSimmerColor.surfaceContainerHighest, in: Circle())
    }
}

/// A label with the system's compact time picker, which opens a wheel over the screen.
private struct TimeRow: View {
    let label: String
    let time: LocalTime
    let onPick: (LocalTime) -> Void

    var body: some View {
        HStack(spacing: 8) {
            Text(label)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(maxWidth: .infinity, alignment: .leading)
            DatePicker(
                label,
                selection: Binding(
                    get: { date(of: time) },
                    set: { newValue in
                        let parts = Calendar.current.dateComponents([.hour, .minute], from: newValue)
                        onPick(RemindersIos.shared.time(hour: Int32(parts.hour ?? 0), minute: Int32(parts.minute ?? 0)))
                    }
                ),
                displayedComponents: .hourAndMinute
            )
            .labelsHidden()
            .datePickerStyle(.compact)
            .tint(OpenSimmerColor.primary)
        }
    }
}

private struct MealChips: View {
    let selected: MealType
    let onSelect: (MealType) -> Void

    var body: some View {
        // Wraps on narrow widths and large text, like the design's chip row.
        FlowLayout(spacing: 8) { chips }
    }

    private var chips: some View {
        ForEach([MealType.Breakfast, .Lunch, .Dinner], id: \.self) { meal in
            FilterChipButton(title: mealLabel(meal), isSelected: meal == selected) {
                if meal != selected { AppHaptics.tick() }
                onSelect(meal)
            }
        }
    }

    private func mealLabel(_ meal: MealType) -> String {
        switch meal {
        case .Breakfast: String(localized: "Breakfast")
        case .Lunch: String(localized: "Lunch")
        default: String(localized: "Dinner")
        }
    }
}

private struct NudgeRow: View {
    let isOn: Bool
    let onChange: (Bool) -> Void

    var body: some View {
        Button {
            AppHaptics.toggle(!isOn)
            onChange(!isOn)
        } label: {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: isOn ? "checkmark.square.fill" : "square")
                    .font(.system(size: 20))
                    .foregroundStyle(isOn ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
                VStack(alignment: .leading, spacing: 0) {
                    Text("Nudge me when nothing’s planned").font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurface)
                    Caption(text: String(localized: "Otherwise days without a plan stay quiet"))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.vertical, 4)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

/// Seven day circles, starting on the household's first day of the week.
private struct WeekdayRow: View {
    let firstDay: DayOfWeek
    let selected: DayOfWeek
    let onSelect: (DayOfWeek) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(RemindersIos.shared.week(firstDay: firstDay).enumerated()), id: \.offset) { index, day in
                if index > 0 { Spacer(minLength: 0) }
                let on = day == selected
                let name = RemindersIos.shared.dayName(day: day)
                Button {
                    if !on { AppHaptics.tick() }
                    onSelect(day)
                } label: {
                    Text(RemindersIos.shared.dayLetter(day: day))
                        .font(OpenSimmerFont.labelLarge.weight(.semibold))
                        .foregroundStyle(on ? OpenSimmerColor.onPrimary : OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 36, height: 36)
                        .background(on ? OpenSimmerColor.primary : Color.clear, in: Circle())
                        .overlay(Circle().strokeBorder(on ? Color.clear : OpenSimmerColor.outline, lineWidth: 1))
                        .contentShape(Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(name)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
    }
}

private struct Caption: View {
    let text: String

    var body: some View {
        Text(text).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
    }
}

// MARK: - Helpers

private func mealTitle(_ meal: MealType) -> String {
    switch meal {
    case .Breakfast: String(localized: "What’s for breakfast")
    case .Lunch: String(localized: "What’s for lunch")
    default: String(localized: "What’s for dinner")
    }
}

/// Today at [time] on the device's calendar, for the pickers and the device's own time format.
private func date(of time: LocalTime) -> Date {
    Calendar.current.date(bySettingHour: Int(time.hour), minute: Int(time.minute), second: 0, of: Date()) ?? Date()
}

/// "4:00 PM" or "16:00", as the device is set.
private func clock(_ time: LocalTime) -> String {
    date(of: time).formatted(date: .omitted, time: .shortened)
}
