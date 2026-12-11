import Foundation
import Shared

/// Dates cross the Kotlin boundary as days since 1970-01-01 (UTC), see `MealPlanIos`. This turns
/// them into `Date`s for native, localized formatting and does the week math in whole days.
enum PlanDay {
    static let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC")!
        return calendar
    }()

    static func epochDay(_ date: Kotlinx_datetimeLocalDate) -> Int {
        Int(MealPlanIos.shared.epochDay(date: date))
    }

    static func kotlin(_ epochDay: Int) -> Kotlinx_datetimeLocalDate {
        MealPlanIos.shared.date(epochDay: Int32(epochDay))
    }

    static func firstDay(_ day: Kotlinx_datetimeDayOfWeek) -> Int {
        Int(MealPlanIos.shared.isoDay(day: day))
    }

    /// "2026-12-10" as an epoch day; nil when it isn't one.
    static func epochDay(iso: String) -> Int? {
        let parts = iso.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3,
              let date = calendar.date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2]))
        else { return nil }
        return Int(date.timeIntervalSince1970 / 86_400)
    }

    static func date(_ epochDay: Int) -> Date {
        Date(timeIntervalSince1970: Double(epochDay) * 86_400)
    }

    /// Today on the device's calendar, as an epoch day.
    static func localToday() -> Int {
        let parts = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        let utc = calendar.date(from: parts)!
        return Int(utc.timeIntervalSince1970 / 86_400)
    }

    /// 1 = Monday ... 7 = Sunday.
    static func isoWeekday(_ epochDay: Int) -> Int {
        ((epochDay + 3) % 7 + 7) % 7 + 1
    }

    static func startOfWeek(_ epochDay: Int, firstDay: Int) -> Int {
        epochDay - (isoWeekday(epochDay) - firstDay + 7) % 7
    }

    static func week(of epochDay: Int, firstDay: Int) -> [Int] {
        let start = startOfWeek(epochDay, firstDay: firstDay)
        return (0..<7).map { start + $0 }
    }

    /// First cell of the six-row month grid for the month containing `epochDay`.
    static func monthGridStart(_ epochDay: Int, firstDay: Int) -> Int {
        let components = calendar.dateComponents([.year, .month], from: date(epochDay))
        let first = calendar.date(from: DateComponents(year: components.year, month: components.month, day: 1))!
        return startOfWeek(Int(first.timeIntervalSince1970 / 86_400), firstDay: firstDay)
    }

    static func month(_ epochDay: Int) -> Int {
        calendar.component(.month, from: date(epochDay))
    }

    static func dayOfMonth(_ epochDay: Int) -> Int {
        calendar.component(.day, from: date(epochDay))
    }

    /// First day of the month `delta` months away from the month of `epochDay`.
    static func firstOfMonth(_ epochDay: Int, plusMonths delta: Int) -> Int {
        let components = calendar.dateComponents([.year, .month], from: date(epochDay))
        let first = calendar.date(from: DateComponents(year: components.year, month: (components.month ?? 1) + delta, day: 1))!
        return Int(first.timeIntervalSince1970 / 86_400)
    }

    static func format(_ epochDay: Int, _ template: String) -> String {
        let formatter = DateFormatter()
        formatter.timeZone = calendar.timeZone
        formatter.setLocalizedDateFormatFromTemplate(template)
        return formatter.string(from: date(epochDay))
    }

    /// "Thursday, Nov 26"
    static func dayTitle(_ epochDay: Int) -> String { format(epochDay, "EEEEMMMd") }
    /// "Thu, Nov 26"
    static func shortDay(_ epochDay: Int) -> String { format(epochDay, "EEEMMMd") }
    /// "Nov 26"
    static func monthDay(_ epochDay: Int) -> String { format(epochDay, "MMMd") }
    /// "November 2026"
    static func monthYear(_ epochDay: Int) -> String { format(epochDay, "MMMMy") }
    /// "Thursday"
    static func weekdayName(_ epochDay: Int) -> String { format(epochDay, "EEEE") }
    /// "Thu"
    static func weekdayShort(_ epochDay: Int) -> String { format(epochDay, "EEE") }

    /// "Nov 23 – 29", or "Nov 30 – Dec 6" across months.
    static func weekRange(_ start: Int, _ end: Int) -> String {
        if month(start) == month(end) {
            return "\(monthDay(start)) – \(dayOfMonth(end))"
        }
        return "\(monthDay(start)) – \(monthDay(end))"
    }
}

extension MealType {
    var label: String {
        switch self {
        case .breakfast: String(localized: "Breakfast")
        case .lunch: String(localized: "Lunch")
        case .dinner: String(localized: "Dinner")
        case .side: String(localized: "Side")
        case .snack: String(localized: "Snack")
        case .drink: String(localized: "Drink")
        case .dessert: String(localized: "Dessert")
        }
    }

    var systemImage: String {
        switch self {
        case .breakfast: "sunrise"
        case .lunch: "sun.max"
        case .dinner: "moon.stars"
        case .side: "leaf"
        case .snack: "popcorn"
        case .drink: "cup.and.saucer"
        case .dessert: "birthday.cake"
        }
    }
}

func servingsLabel(_ servings: Double) -> String {
    let rounded = (servings * 10).rounded() / 10
    if rounded == 1 { return String(localized: "1 serving") }
    let text = rounded == rounded.rounded() ? String(Int(rounded)) : String(rounded)
    return String(localized: "\(text) servings")
}
