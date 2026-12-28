import SwiftUI

/// A month grid with a dot under days that have meals planned and a pill band over the selected
/// week. There's no native equivalent (`DatePicker` has no per-day content), so the jump-to-date
/// sheet, the add screen's date step and the recipe sheet all share this.
struct MonthGridView: View {
    let selected: Int
    let today: Int
    let firstDay: Int
    let plannedDays: Set<Int>
    var wholeWeek = false
    let onSelect: (Int) -> Void

    @State private var anchor: Int

    init(
        selected: Int,
        today: Int,
        firstDay: Int,
        plannedDays: Set<Int>,
        wholeWeek: Bool = false,
        onSelect: @escaping (Int) -> Void
    ) {
        self.selected = selected
        self.today = today
        self.firstDay = firstDay
        self.plannedDays = plannedDays
        self.wholeWeek = wholeWeek
        self.onSelect = onSelect
        _anchor = State(initialValue: selected)
    }

    private var gridStart: Int { PlanDay.monthGridStart(anchor, firstDay: firstDay) }
    private var anchorMonth: Int { PlanDay.month(anchor) }
    private var selectedWeek: ClosedRange<Int> {
        let start = PlanDay.startOfWeek(selected, firstDay: firstDay)
        return start...(start + 6)
    }

    var body: some View {
        VStack(spacing: 8) {
            HStack {
                Text(PlanDay.monthYear(anchor))
                    .font(OpenSimmerFont.titleMedium)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button {
                    anchor = PlanDay.firstOfMonth(anchor, plusMonths: -1)
                } label: {
                    Image(systemName: "chevron.left").frame(width: 36, height: 36)
                }
                .accessibilityLabel("Previous month")
                Button {
                    anchor = PlanDay.firstOfMonth(anchor, plusMonths: 1)
                } label: {
                    Image(systemName: "chevron.right").frame(width: 36, height: 36)
                }
                .accessibilityLabel("Next month")
            }
            .tint(OpenSimmerColor.onSurfaceVariant)

            HStack(spacing: 0) {
                ForEach(weekdayLetters, id: \.offset) { _, letter in
                    Text(letter)
                        .font(OpenSimmerFont.labelMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(maxWidth: .infinity)
                }
            }
            .accessibilityHidden(true)

            VStack(spacing: 2) {
                ForEach(0..<6, id: \.self) { row in
                    HStack(spacing: 0) {
                        ForEach(0..<7, id: \.self) { col in
                            cell(gridStart + row * 7 + col, column: col)
                        }
                    }
                }
            }
        }
        .onChange(of: selected) { _, newValue in
            if PlanDay.month(newValue) != anchorMonth { anchor = newValue }
        }
    }

    private var weekdayLetters: [(offset: Int, element: String)] {
        let symbols = PlanDay.calendar.veryShortStandaloneWeekdaySymbols
        // Gregorian symbols start on Sunday; iso 7 = Sunday.
        let startIndex = firstDay % 7
        return (0..<7).map { symbols[(startIndex + $0) % 7] }.enumerated().map { (offset: $0.offset, element: $0.element) }
    }

    private func cell(_ day: Int, column: Int) -> some View {
        let inMonth = PlanDay.month(day) == anchorMonth
        let isSelected = day == selected && !wholeWeek
        let inBand = wholeWeek && selectedWeek.contains(day)
        let isToday = day == today
        let planned = plannedDays.contains(day)
        return Button {
            onSelect(day)
        } label: {
            ZStack {
                if inBand {
                    OpenSimmerColor.primaryContainer
                        .clipShape(
                            UnevenRoundedRectangle(
                                topLeadingRadius: column == 0 || day == selectedWeek.lowerBound ? 20 : 0,
                                bottomLeadingRadius: column == 0 || day == selectedWeek.lowerBound ? 20 : 0,
                                bottomTrailingRadius: column == 6 || day == selectedWeek.upperBound ? 20 : 0,
                                topTrailingRadius: column == 6 || day == selectedWeek.upperBound ? 20 : 0
                            )
                        )
                        .padding(.vertical, 2)
                }
                if isSelected {
                    Circle().fill(OpenSimmerColor.primary).frame(width: 38, height: 38)
                } else if isToday {
                    Circle().strokeBorder(OpenSimmerColor.primary, lineWidth: 2).frame(width: 38, height: 38)
                }
                Text("\(PlanDay.dayOfMonth(day))")
                    .font(OpenSimmerFont.bodyMedium)
                    .fontWeight(isSelected || isToday || inBand ? .semibold : .regular)
                    .foregroundStyle(
                        isSelected ? OpenSimmerColor.onPrimary
                            : inBand ? OpenSimmerColor.onPrimaryContainer
                            : inMonth ? OpenSimmerColor.onSurface : OpenSimmerColor.outlineVariant
                    )
                Circle()
                    .fill(planned && inMonth ? (isSelected ? OpenSimmerColor.onPrimary : OpenSimmerColor.primary) : .clear)
                    .frame(width: 4, height: 4)
                    .offset(y: 13)
            }
            .frame(maxWidth: .infinity, minHeight: 42)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(
            PlanDay.dayTitle(day) + (planned ? ", " + String(localized: "has meals planned") : "")
                + (isToday ? ", " + String(localized: "today") : "")
        )
        .accessibilityAddTraits(isSelected || inBand ? .isSelected : [])
    }
}
