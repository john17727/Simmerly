import SwiftUI
import Shared

struct MealPlanView: View {
    let state: MealPlanState
    let onEvent: (MealPlanIntent) -> Void
    let onRefresh: () async -> Void
    let onShowCalendar: () -> Void
    let onAdd: (_ day: Int, _ type: MealType) -> Void
    let onEdit: (MealPlanEntry) -> Void
    let onCart: (_ day: Int, _ scope: CartScope, _ entryId: Int?) -> Void
    let onOpenRecipe: (String) -> Void

    private var selected: Int { PlanDay.epochDay(state.selectedDate) }
    private var today: Int { PlanDay.epochDay(state.today) }
    private var firstDay: Int { PlanDay.firstDay(state.firstDay) }
    private var weekDays: [Int] { state.weekDays.map { PlanDay.epochDay($0) } }
    private var isToday: Bool { selected == today }

    var body: some View {
        ZStack(alignment: .top) {
            content
        }
        // The week controls stay pinned under the navigation bar while the cards scroll beneath
        // it; the large title collapses with that scroll, like the recipes and lists tabs.
        .safeAreaBar(edge: .top, spacing: 0) {
            VStack(spacing: 0) {
                header
                WeekStripView(
                    days: weekDays,
                    selected: selected,
                    today: today,
                    plannedDays: Set(state.plannedDays.map { PlanDay.epochDay($0) }),
                    onSelect: { onEvent(MealPlanIntentSelectDate(date: PlanDay.kotlin($0))) },
                    onStepWeek: { onEvent(MealPlanIntentStepWeeks(weeks: Int32($0))) }
                )
                if state.isLoading || state.isRefreshing {
                    ProgressView().progressViewStyle(.linear).tint(SimmerlyColor.primary)
                        .accessibilityLabel("Loading meal plan")
                } else {
                    Divider()
                }
            }
        }
        .background(SimmerlyColor.background)
        .navigationTitle(String(localized: "meal_plan"))
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button("Jump to a date", systemImage: "calendar", action: onShowCalendar)
            }
        }
    }

    // MARK: Header

    private var header: some View {
        HStack(spacing: 12) {
            Text(PlanDay.weekRange(weekDays.first ?? selected, weekDays.last ?? selected))
                .font(SimmerlyFont.titleMedium)
                .foregroundStyle(SimmerlyColor.onSurface)
            Spacer()
            Button("Today") { onEvent(MealPlanIntentGoToToday.shared) }
                .buttonStyle(.bordered)
                .controlSize(.regular)
                .tint(SimmerlyColor.primary)
            HStack(spacing: 0) {
                Button("Previous week", systemImage: "chevron.left") {
                    onEvent(MealPlanIntentStepWeeks(weeks: -1))
                }
                .labelStyle(.iconOnly)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
                Button("Next week", systemImage: "chevron.right") {
                    onEvent(MealPlanIntentStepWeeks(weeks: 1))
                }
                .labelStyle(.iconOnly)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
            }
        }
        .tint(SimmerlyColor.onSurfaceVariant)
        .padding(.horizontal, 16)
        .padding(.top, 4)
    }

    // MARK: Content

    @ViewBuilder
    private var content: some View {
        if state.hasError {
            ContentUnavailableView {
                Label("Couldn't load this week", systemImage: "exclamationmark.triangle")
            } description: {
                Text("Your Mealie server didn't respond. Check that it's running and reachable, then try again.")
            } actions: {
                Button("Try again", systemImage: "arrow.clockwise") { onEvent(MealPlanIntentRefresh.shared) }
                    .buttonStyle(.borderedProminent)
                    .tint(SimmerlyColor.primary)
            }
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    if state.isOffline { offlineBanner }
                    if !state.isLoading && state.isEmptyWeek {
                        emptyWeek
                    } else if !state.isLoading {
                        anyDaySection
                        dayHeader
                        ForEach(visibleSections, id: \.type) { section in
                            sectionView(section)
                        }
                        if state.canEdit {
                            Button {
                                onAdd(selected, .side)
                            } label: {
                                Label("Side, snack, drink or dessert", systemImage: "plus")
                                    .frame(maxWidth: .infinity)
                            }
                            .buttonStyle(.bordered)
                            .tint(SimmerlyColor.primary)
                            .controlSize(.large)
                        }
                    }
                }
                .padding(16)
                .frame(maxWidth: 640)
                .frame(maxWidth: .infinity)
            }
            .refreshable { await onRefresh() }
        }
    }

    private var visibleSections: [DaySection] {
        state.daySections.filter { $0.type.isMainMeal || !$0.entries.isEmpty }
    }

    private var offlineBanner: some View {
        HStack(spacing: 12) {
            Image(systemName: "icloud.slash").foregroundStyle(SimmerlyColor.onSurfaceVariant)
            VStack(alignment: .leading, spacing: 2) {
                Text("You're offline").font(SimmerlyFont.titleSmall)
                Text("Showing the plan saved on this phone. Changes are paused until you reconnect.")
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            Spacer(minLength: 0)
            Button("Retry") { onEvent(MealPlanIntentRefresh.shared) }
                .font(SimmerlyFont.labelLarge)
        }
        .padding(12)
        .background(SimmerlyColor.surfaceContainerHigh, in: RoundedRectangle(cornerRadius: 16))
        .accessibilityElement(children: .contain)
    }

    private var emptyWeek: some View {
        ContentUnavailableView {
            Label("Nothing planned this week", systemImage: "calendar.badge.plus")
        } description: {
            Text(state.canEdit
                ? "Plan a meal to see it here."
                : "Reconnect to plan meals.")
        } actions: {
            if state.canEdit {
                Button("Plan a meal", systemImage: "plus") { onAdd(selected, .dinner) }
                    .buttonStyle(.borderedProminent)
                    .tint(SimmerlyColor.primary)
            }
            if !weekDays.contains(today) {
                Button("Back to this week") { onEvent(MealPlanIntentGoToToday.shared) }
            }
        }
        .padding(.top, 24)
    }

    // MARK: Any-day entries

    @ViewBuilder
    private var anyDaySection: some View {
        let entries = state.anyDayEntries
        if !entries.isEmpty {
            HStack {
                Label("This week", systemImage: "calendar.day.timeline.left")
                    .font(SimmerlyFont.titleMedium)
                Text(PlanDay.weekRange(weekDays.first ?? selected, weekDays.last ?? selected))
                    .font(SimmerlyFont.bodySmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                Spacer()
                if state.canEdit && !state.weekRecipeEntries.isEmpty {
                    Button("Add this week's recipes to a shopping list", systemImage: "cart.badge.plus") {
                        onCart(selected, .week, nil)
                    }
                    .labelStyle(.iconOnly)
                }
            }
            .padding(.top, 4)
            ForEach(entries, id: \.id) { entry in
                EntryCard(
                    entry: entry,
                    canEdit: state.canEdit,
                    anyDay: true,
                    cookLabel: isToday ? String(localized: "Cook today") : String(localized: "Cook \(PlanDay.weekdayName(selected))"),
                    onEvent: onEvent,
                    onEdit: { onEdit(entry) },
                    onCart: { onCart(selected, .day, Int(entry.id)) },
                    onOpenRecipe: onOpenRecipe
                )
            }
        }
    }

    // MARK: Day

    private var dayHeader: some View {
        HStack(spacing: 8) {
            Text(PlanDay.dayTitle(selected))
                .font(SimmerlyFont.titleLarge)
                .foregroundStyle(SimmerlyColor.onSurface)
            if isToday {
                Text("Today")
                    .font(SimmerlyFont.labelMedium)
                    .fontWeight(.medium)
                    .padding(.horizontal, 8).padding(.vertical, 2)
                    .foregroundStyle(SimmerlyColor.onTertiaryContainer)
                    .background(SimmerlyColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
                    .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(SimmerlyColor.tertiary, lineWidth: 1))
            }
            Spacer()
            if state.canEdit && !state.dayRecipeEntries.isEmpty {
                Button("Add this day's recipes to a shopping list", systemImage: "cart.badge.plus") {
                    onCart(selected, .day, nil)
                }
                .labelStyle(.iconOnly)
            }
        }
        .padding(.top, 8)
        .accessibilityAddTraits(.isHeader)
    }

    private func sectionView(_ section: DaySection) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Label(section.type.label, systemImage: section.type.systemImage)
                    .font(SimmerlyFont.titleSmall)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                Spacer()
                if state.canEdit && !section.entries.isEmpty {
                    Button("Add to \(section.type.label)", systemImage: "plus") {
                        onAdd(selected, section.type)
                    }
                    .labelStyle(.iconOnly)
                }
            }
            ForEach(section.entries, id: \.id) { entry in
                EntryCard(
                    entry: entry,
                    canEdit: state.canEdit,
                    anyDay: false,
                    cookLabel: nil,
                    onEvent: onEvent,
                    onEdit: { onEdit(entry) },
                    onCart: { onCart(selected, .day, Int(entry.id)) },
                    onOpenRecipe: onOpenRecipe
                )
            }
            if section.entries.isEmpty {
                if state.canEdit {
                    Button {
                        onAdd(selected, section.type)
                    } label: {
                        Label("Plan \(section.type.label.lowercased())", systemImage: "plus")
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                    .buttonStyle(.bordered)
                    .tint(SimmerlyColor.onSurfaceVariant)
                } else {
                    Text("Nothing planned")
                        .font(SimmerlyFont.bodyMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
            }
        }
    }
}

// MARK: - Entry card

private struct EntryCard: View {
    let entry: MealPlanEntry
    let canEdit: Bool
    let anyDay: Bool
    /// Label of the "Cook today" button; only for any-day entries.
    let cookLabel: String?
    let onEvent: (MealPlanIntent) -> Void
    let onEdit: () -> Void
    let onCart: () -> Void
    let onOpenRecipe: (String) -> Void

    private var servings: Double? { entry.servings?.doubleValue }
    private var name: String { entry.recipe?.name ?? entry.title }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 12) {
                thumbnail
                VStack(alignment: .leading, spacing: anyDay ? 2 : 4) {
                    if anyDay {
                        HStack(spacing: 4) {
                            Image(systemName: entry.type.systemImage)
                                .font(.system(size: 13))
                                .foregroundStyle(SimmerlyColor.primary)
                            Text("\(entry.type.label) · any day")
                        }
                        .font(SimmerlyFont.labelMedium)
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    }
                    titleView
                    if entry.isNote, !entry.text.isEmpty {
                        metaLine(icon: "text.alignleft", text: entry.text)
                    }
                    if let servings, !canEdit, !anyDay {
                        metaLine(icon: "person.2.fill", text: servingsLabel(servings))
                    }
                    if let servings, canEdit, !anyDay { stepper(servings) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if canEdit { menu }
            }
            if anyDay { anyDayActions }
        }
        .padding(.leading, 8)
        .padding(.trailing, 4)
        .padding(.vertical, 8)
        .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
    }

    private var anyDayActions: some View {
        HStack(spacing: 8) {
            if canEdit, let cookLabel {
                Button {
                    onEvent(MealPlanIntentCookOnSelectedDay(entryId: entry.id))
                } label: {
                    Label(cookLabel, systemImage: "frying.pan")
                        .font(SimmerlyFont.labelLarge)
                        .padding(.leading, 12)
                        .padding(.trailing, 16)
                        .frame(height: 36)
                        .foregroundStyle(SimmerlyColor.onPrimary)
                        .background(SimmerlyColor.primary, in: Capsule())
                }
                .buttonStyle(.plain)
            }
            Spacer(minLength: 0)
            if let servings {
                if canEdit { stepper(servings) } else { metaLine(icon: "person.2.fill", text: servingsLabel(servings)) }
            }
        }
        .padding(.trailing, 4)
    }

    private func metaLine(icon: String, text: String) -> some View {
        HStack(spacing: 4) {
            Image(systemName: icon).font(.system(size: 12)).foregroundStyle(SimmerlyColor.primary)
            Text(text).lineLimit(1)
        }
        .font(SimmerlyFont.labelMedium)
        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
    }

    @ViewBuilder
    private var thumbnail: some View {
        if let recipe = entry.recipe {
            RemoteImage(
                url: recipe.image,
                targetSize: CGSize(width: 64, height: 64),
                placeholder: { SimmerlyColor.surfaceContainer },
                failure: { SimmerlyColor.surfaceContainer }
            )
            .frame(width: 64, height: 64)
            .clipShape(RoundedRectangle(cornerRadius: 8))
            .accessibilityHidden(true)
        } else {
            Image(systemName: "note.text")
                .font(.system(size: 24))
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .frame(width: 64, height: 64)
                .background(SimmerlyColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 8))
                .accessibilityHidden(true)
        }
    }

    /// Recipe cards open the recipe; note cards aren't clickable.
    @ViewBuilder
    private var titleView: some View {
        if let recipe = entry.recipe {
            Button {
                onOpenRecipe(recipe.id)
            } label: {
                Text(recipe.name)
                    .font(SimmerlyFont.titleMedium)
                    .foregroundStyle(SimmerlyColor.onSurface)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .buttonStyle(.plain)
        } else {
            Text(entry.title)
                .font(SimmerlyFont.titleMedium)
                .foregroundStyle(SimmerlyColor.onSurface)
                .lineLimit(1)
        }
    }

    private var menu: some View {
        Menu {
            Button("Edit", systemImage: "pencil", action: onEdit)
            if !entry.isNote {
                Button("Add to shopping list", systemImage: "cart.badge.plus", action: onCart)
            }
            Divider()
            Button("Remove from meal plan", systemImage: "calendar.badge.minus", role: .destructive) {
                onEvent(MealPlanIntentRemove(entryId: entry.id))
            }
        } label: {
            Image(systemName: "ellipsis")
                .rotationEffect(.degrees(90))
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .frame(width: 40, height: 40)
                .contentShape(Circle())
        }
        .accessibilityLabel("Options for \(name)")
    }

    private func stepper(_ servings: Double) -> some View {
        HStack(spacing: 2) {
            stepButton("minus", label: "Fewer servings", enabled: servings > 1) {
                onEvent(MealPlanIntentChangeServings(entryId: entry.id, delta: -1))
            }
            Text(servingsLabel(servings))
                .font(SimmerlyFont.labelLarge)
                .fontWeight(.semibold)
                .monospacedDigit()
                .foregroundStyle(SimmerlyColor.onSurface)
                .frame(minWidth: 76)
                .accessibilityLabel("Servings for \(name)")
                .accessibilityValue(servingsLabel(servings))
            stepButton("plus", label: "More servings", enabled: true) {
                onEvent(MealPlanIntentChangeServings(entryId: entry.id, delta: 1))
            }
        }
        .padding(2)
        .background(SimmerlyColor.surfaceContainer, in: Capsule())
    }

    private func stepButton(_ icon: String, label: LocalizedStringKey, enabled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(enabled ? SimmerlyColor.onSurface : SimmerlyColor.outline)
                .frame(width: 32, height: 32)
                .background(SimmerlyColor.surface, in: Circle())
                .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityLabel(label)
    }
}

// MARK: - Jump to date

struct MealPlanCalendarSheet: View {
    let selected: Int
    let today: Int
    let firstDay: Int
    let plannedDays: Set<Int>
    let onSelect: (Int) -> Void
    let onToday: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                MonthGridView(
                    selected: selected, today: today, firstDay: firstDay,
                    plannedDays: plannedDays, onSelect: onSelect
                )
                .padding(16)
            }
            .navigationTitle("Choose a date")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button("Today", action: onToday) }
            }
        }
        .tint(SimmerlyColor.primary)
    }
}
