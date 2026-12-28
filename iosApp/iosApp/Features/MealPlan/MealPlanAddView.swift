import SwiftUI
import Shared

struct MealPlanAddView: View {
    let state: MealPlanAddState
    let onEvent: (MealPlanAddIntent) -> Void
    let onClose: () -> Void

    @State private var showDate = false
    @State private var showType = false

    private var day: Int { PlanDay.epochDay(state.date) }
    private var today: Int { PlanDay.epochDay(state.today) }
    private var firstDay: Int { PlanDay.firstDay(state.firstDay) }
    private var plannedDays: Set<Int> {
        var days = Set<Int>()
        for entry in state.weekEntries where !entry.isWholeWeek { days.insert(PlanDay.epochDay(entry.date)) }
        for dates in state.plannedDates.values { for date in dates { days.insert(PlanDay.epochDay(date)) } }
        return days
    }

    var body: some View {
        NavigationStack {
            Group {
                if state.recipeLocked {
                    recipeLockedForm
                } else {
                    form
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", action: onClose) }
                ToolbarItem(placement: .confirmationAction) {
                    Button(saveLabel) { onEvent(MealPlanAddIntent.Save.shared) }
                        .disabled(!state.canSave)
                }
            }
            .navigationDestination(isPresented: $showDate) { dateScreen }
            .navigationDestination(isPresented: $showType) { typeScreen }
        }
        .tint(OpenSimmerColor.primary)
    }

    private var title: LocalizedStringKey {
        if state.recipeLocked { return "Add to meal plan" }
        return state.isEdit ? "Edit meal" : "Plan a meal"
    }

    private var saveLabel: String {
        if state.isEdit { return String(localized: "Save") }
        return String(localized: "Add")
    }

    private var dateText: String {
        if state.wholeWeek {
            let start = PlanDay.startOfWeek(day, firstDay: firstDay)
            return PlanDay.weekRange(start, start + 6)
        }
        return PlanDay.dayTitle(day)
    }

    // MARK: Plain form (Recipe / Note)

    private var form: some View {
        Form {
            Section {
                Button { showDate = true } label: {
                    row("Date", value: dateText, systemImage: "calendar")
                }
                Button { showType = true } label: {
                    row("Meal", value: state.type.label, systemImage: state.type.systemImage)
                }
            }
            do {
                Section {
                    Picker("What", selection: Binding(
                        get: { state.tab },
                        set: { onEvent(MealPlanAddIntent.SetTab(tab: $0)) }
                    ).tickOnChange()) {
                        Text("Recipe").tag(AddTab.Recipe)
                        Text("Note").tag(AddTab.Note)
                    }
                    .pickerStyle(.segmented)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                }
            }
            switch state.tab {
            case .Recipe: recipeSections
            case .Note: noteSections
            }
        }
    }

    private func row(_ title: LocalizedStringKey, value: String, systemImage: String) -> some View {
        HStack {
            Label(title, systemImage: systemImage).foregroundStyle(OpenSimmerColor.onSurface)
            Spacer()
            Text(value).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Image(systemName: "chevron.right").font(.footnote).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
    }

    // MARK: Recipe picker

    @ViewBuilder
    private var recipeSections: some View {
        Section {
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                TextField("Search recipes", text: Binding(
                    get: { state.query }, set: { onEvent(MealPlanAddIntent.SetQuery(query: $0)) }
                ))
                .submitLabel(.search)
                if !state.query.isEmpty {
                    Button {
                        onEvent(MealPlanAddIntent.SetQuery(query: ""))
                    } label: {
                        Image(systemName: "xmark.circle.fill").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Clear search")
                }
            }
        }
        Section {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    rulesChip
                    ForEach(state.filters, id: \.id) { filter in
                        let on = state.selectedFilterIds.contains(filter.id)
                        Button {
                            AppHaptics.toggle(!on)
                            onEvent(MealPlanAddIntent.ToggleFilter(id: filter.id))
                        } label: {
                            Label(filter.name, systemImage: on ? "checkmark" : (filter.isTag ? "tag" : "square.grid.2x2"))
                                .font(OpenSimmerFont.labelLarge)
                                .labelStyle(.titleAndIcon)
                        }
                        .buttonStyle(.bordered)
                        .tint(on ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
                        .controlSize(.small)
                        .accessibilityAddTraits(on ? .isSelected : [])
                    }
                }
            }
            .contentMargins(.horizontal, 16, for: .scrollContent)
            .padding(.vertical, 8)
            .listRowInsets(EdgeInsets())
        }
        if state.isDuplicate {
            Section {
                Label("This recipe is already planned for \(state.type.label.lowercased()) here.", systemImage: "exclamationmark.triangle")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.error)
            }
        }
        Section {
            if state.recipes.isEmpty {
                VStack(spacing: 8) {
                    Label("No recipes match", systemImage: "magnifyingglass").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Button("Add it as a note instead") {
                        onEvent(MealPlanAddIntent.SetNoteTitle(title: state.query))
                        onEvent(MealPlanAddIntent.SetTab(tab: .Note))
                    }
                }
                .frame(maxWidth: .infinity)
            }
            ForEach(state.recipes, id: \.recipe.id) { item in
                recipeRow(item)
            }
        }
        if state.selectedRecipeId != nil, let servings = state.servings {
            Section { servingsStepper(servings) }
        }
    }

    private var rulesChip: some View {
        Button {
            onEvent(MealPlanAddIntent.SetRulesEnabled(enabled: !state.rulesEnabled))
        } label: {
            Label("Planner rules", systemImage: state.rulesEnabled ? "checkmark" : "slider.horizontal.3")
                .font(OpenSimmerFont.labelLarge)
        }
        .buttonStyle(.bordered)
        .tint(state.rulesEnabled ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
        .controlSize(.small)
        .disabled(!state.rulesAvailable)
        .accessibilityAddTraits(state.rulesEnabled ? .isSelected : [])
    }

    private func recipeRow(_ item: PickerRecipe) -> some View {
        let selected = state.selectedRecipeId == item.recipe.id
        return Button {
            onEvent(MealPlanAddIntent.SelectRecipe(recipeId: item.recipe.id))
        } label: {
            HStack(spacing: 12) {
                RemoteImage(
                    url: item.recipe.image,
                    targetSize: CGSize(width: 48, height: 48),
                    placeholder: { OpenSimmerColor.surfaceContainerHigh },
                    failure: { OpenSimmerColor.surfaceContainerHigh }
                )
                .frame(width: 48, height: 48)
                .clipShape(RoundedRectangle(cornerRadius: 10))
                VStack(alignment: .leading, spacing: 2) {
                    Text(item.recipe.name)
                        .font(OpenSimmerFont.bodyLarge)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .lineLimit(2)
                    Text(metaText(item))
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                Spacer()
                Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                    .foregroundStyle(selected ? OpenSimmerColor.primary : OpenSimmerColor.outline)
            }
        }
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func metaText(_ item: PickerRecipe) -> String {
        var parts: [String] = []
        if let time = item.recipe.totalTime, !time.isEmpty { parts.append(time) }
        switch item.meta.sealedType() {
        case .notPlanned: parts.append(String(localized: "Not planned yet"))
        case .thisWeek: parts.append(String(localized: "Planned this week"))
        case .on(let onBox): let on = onBox.value; parts.append(String(localized: "Planned \(PlanDay.monthDay(PlanDay.epochDay(on.date)))"))
        }
        return parts.joined(separator: " · ")
    }

    private func servingsStepper(_ servings: Double) -> some View {
        Stepper(
            value: Binding(
                get: { servings },
                set: { onEvent(MealPlanAddIntent.ChangeServings(delta: Int32($0 > servings ? 1 : -1))) }
            ),
            in: 1...99
        ) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Servings")
                Text(servingsLabel(servings))
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
    }

    // MARK: Note

    @ViewBuilder
    private var noteSections: some View {
        Section {
            TextField("Leftovers, eating out…", text: Binding(
                get: { state.noteTitle }, set: { onEvent(MealPlanAddIntent.SetNoteTitle(title: $0)) }
            ))
            TextField("Anything to remember", text: Binding(
                get: { state.noteText }, set: { onEvent(MealPlanAddIntent.SetNoteText(text: $0)) }
            ), axis: .vertical)
            .lineLimit(3...6)
        } header: {
            Text("Title and note")
        } footer: {
            Text("Notes show up in the plan like a recipe, without ingredients.")
        }
    }

    // MARK: From a recipe

    private var recipeLockedForm: some View {
        Form {
            Section {
                MonthGridView(
                    selected: day, today: today, firstDay: firstDay, plannedDays: plannedDays,
                    wholeWeek: state.wholeWeek,
                    onSelect: { onEvent(MealPlanAddIntent.SetDate(date: PlanDay.kotlin($0))) }
                )
                Toggle(isOn: Binding(
                    get: { state.wholeWeek }, set: { onEvent(MealPlanAddIntent.SetWholeWeek(wholeWeek: $0)) }
                ).toggleHaptic()) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Any day this week")
                        Text(dateText).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
            }
            Section("Meal") {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(MealType.allCases, id: \.self) { type in
                            let on = type == state.type
                            Button {
                                onEvent(MealPlanAddIntent.SetType(type: type))
                            } label: {
                                Label(type.label, systemImage: on ? "checkmark" : type.systemImage)
                                    .font(OpenSimmerFont.labelLarge)
                            }
                            .buttonStyle(.bordered)
                            .tint(on ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
                            .controlSize(.small)
                            .accessibilityAddTraits(on ? .isSelected : [])
                        }
                    }
                }
                .contentMargins(.horizontal, 16, for: .scrollContent)
            .padding(.vertical, 8)
            .listRowInsets(EdgeInsets())
                if state.isDuplicate {
                    Label("This recipe is already planned for \(state.type.label.lowercased()) here.", systemImage: "exclamationmark.triangle")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.error)
                }
            }
            if let servings = state.servings {
                Section { servingsStepper(servings) }
            }
            Section {
                Text(summary).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
    }

    private var summary: String {
        let when = state.wholeWeek ? String(localized: "any day this week") : PlanDay.shortDay(day) + (day == today ? " (" + String(localized: "today") + ")" : "")
        return "\(state.type.label), \(when)"
    }

    // MARK: Pushed screens

    private var dateScreen: some View {
        Form {
            Section {
                MonthGridView(
                    selected: day, today: today, firstDay: firstDay, plannedDays: plannedDays,
                    wholeWeek: state.wholeWeek,
                    onSelect: { onEvent(MealPlanAddIntent.SetDate(date: PlanDay.kotlin($0))) }
                )
            }
            Section {
                Toggle(isOn: Binding(
                    get: { state.wholeWeek }, set: { onEvent(MealPlanAddIntent.SetWholeWeek(wholeWeek: $0)) }
                ).toggleHaptic()) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Any day this week")
                        Text(dateText).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
            }
        }
        .navigationTitle("Choose a date")
        .navigationBarTitleDisplayMode(.inline)
    }

    private var typeScreen: some View {
        List(MealType.allCases, id: \.self) { type in
            Button {
                onEvent(MealPlanAddIntent.SetType(type: type))
                showType = false
            } label: {
                HStack {
                    Label(type.label, systemImage: type.systemImage).foregroundStyle(OpenSimmerColor.onSurface)
                    Spacer()
                    if type == state.type { Image(systemName: "checkmark").foregroundStyle(OpenSimmerColor.primary) }
                }
            }
            .accessibilityAddTraits(type == state.type ? .isSelected : [])
        }
        .navigationTitle("Choose a meal")
        .navigationBarTitleDisplayMode(.inline)
    }
}
