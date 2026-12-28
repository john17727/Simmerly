import SwiftUI

/// The seven days of the viewed week. Tapping selects a day; swiping the strip steps a week.
struct WeekStripView: View {
    let days: [Int]
    let selected: Int
    let today: Int
    let plannedDays: Set<Int>
    let onSelect: (Int) -> Void
    let onStepWeek: (Int) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(days, id: \.self) { day in
                let isSelected = day == selected
                let isToday = day == today
                Button {
                    onSelect(day)
                } label: {
                    VStack(spacing: 4) {
                        Text(PlanDay.weekdayShort(day))
                            .font(OpenSimmerFont.labelMedium)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        ZStack {
                            if isSelected {
                                Circle().fill(OpenSimmerColor.primary)
                            } else if isToday {
                                Circle().strokeBorder(OpenSimmerColor.primary, lineWidth: 2)
                            }
                            Text("\(PlanDay.dayOfMonth(day))")
                                .font(OpenSimmerFont.titleMedium)
                                .foregroundStyle(isSelected ? OpenSimmerColor.onPrimary : OpenSimmerColor.onSurface)
                        }
                        .frame(width: 38, height: 38)
                        Circle()
                            .fill(plannedDays.contains(day) ? OpenSimmerColor.primary : .clear)
                            .frame(width: 5, height: 5)
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(
                    PlanDay.dayTitle(day)
                        + (plannedDays.contains(day) ? ", " + String(localized: "has meals planned") : "")
                        + (isToday ? ", " + String(localized: "today") : "")
                )
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        .gesture(
            DragGesture(minimumDistance: 30).onEnded { value in
                guard abs(value.translation.width) > abs(value.translation.height) else { return }
                onStepWeek(value.translation.width < 0 ? 1 : -1)
            }
        )
        .animation(.snappy, value: days)
    }
}
