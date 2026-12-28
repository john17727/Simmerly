import SwiftUI
import Shared

/// What OpenSimmer opens to: four cards with a sketch of each screen, then that choice's details.
/// Mirrors `StartScreenBody` in profile/presentation/StartScreenScreen.kt.
struct StartScreenView: View {
    let model: StartScreenModel

    /// Two cards a row, in the order of the tab bar where they have a tab.
    private let options: [StartScreen] = [.MealPlan, .Recipes, .ShoppingList, .LastScreen]

    var body: some View {
        let settings = model.settings
        let start = settings.startScreen
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                Text("Choose what OpenSimmer opens to. Saved on this device only.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)

                Grid(horizontalSpacing: 12, verticalSpacing: 12) {
                    ForEach(0..<2, id: \.self) { row in
                        GridRow {
                            ForEach(options[(row * 2)..<(row * 2 + 2)], id: \.self) { option in
                                StartCard(
                                    option: option,
                                    selected: option == start,
                                    sketchTitle: sketchTitle(option, settings: settings),
                                    action: {
                                        if option != start { AppHaptics.tick() }
                                        model.selectStart(option)
                                    }
                                )
                            }
                        }
                    }
                }

                details(for: start, settings: settings)
                    .animation(.easeInOut(duration: 0.2), value: start)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Start screen")
        .navigationBarTitleDisplayMode(.large)
    }

    @ViewBuilder
    private func details(for start: StartScreen, settings: DeviceSettings) -> some View {
        switch start {
        case .MealPlan:
            RadioSection(
                heading: String(localized: "Open the meal plan on"),
                options: [
                    RadioOption(value: MealPlanStart.Today, label: String(localized: "Today"), sub: String(localized: "Jump straight to today’s meals")),
                    RadioOption(value: MealPlanStart.NextPlannedMeal, label: String(localized: "Next planned meal"), sub: String(localized: "After \(ExportedKotlinPackages.dev.juanrincon.opensimmer.settings.StartScreenIos.shared.eveningClock()), skips ahead to tomorrow’s first meal")),
                ],
                selected: settings.mealPlanStart,
                onSelect: model.selectMealPlanStart
            )
        case .ShoppingList:
            RadioSection(
                heading: String(localized: "Open shopping to"),
                options: [
                    RadioOption(
                        value: ShoppingStart.RecentList,
                        label: String(localized: "Most recent list"),
                        sub: model.recentListName.map { String(localized: "The last list you opened on this device, \($0) right now") }
                            ?? String(localized: "The last list you opened on this device")
                    ),
                    RadioOption(value: ShoppingStart.AllLists, label: String(localized: "All lists"), sub: String(localized: "Pick a list each time")),
                ],
                selected: settings.shoppingStart,
                onSelect: model.selectShoppingStart
            )
        case .LastScreen:
            HStack(alignment: .top, spacing: 8) {
                Image(systemName: "info.circle")
                    .font(.system(size: 14))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text("If it’s been more than a day, OpenSimmer opens the meal plan instead.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .padding(.horizontal, 4)
        default:
            EmptyView()
        }
    }

    private func sketchTitle(_ option: StartScreen, settings: DeviceSettings) -> String {
        switch option {
        case .ShoppingList:
            if settings.shoppingStart == .RecentList, let name = model.recentListName { return name }
            return option.label
        case .LastScreen:
            return String(localized: "Last screen")
        default:
            return option.label
        }
    }
}

private extension StartScreen {
    var label: String {
        switch self {
        case .MealPlan: return String(localized: "Meal plan")
        case .Recipes: return String(localized: "Recipes")
        case .ShoppingList: return String(localized: "Shopping list")
        default: return String(localized: "Where I left off")
        }
    }

    var sub: String {
        switch self {
        case .MealPlan: return String(localized: "What’s cooking this week")
        case .Recipes: return String(localized: "Browse and search")
        case .ShoppingList: return String(localized: "Ready at the store")
        default: return String(localized: "Reopen the last screen")
        }
    }
}

/// One choice: a small sketch of the screen it opens, then a radio, label and line.
private struct StartCard: View {
    let option: StartScreen
    let selected: Bool
    let sketchTitle: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 10) {
                ScreenSketch(option: option, title: sketchTitle)
                HStack(alignment: .top, spacing: 8) {
                    RadioIndicator(selected: selected)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(option.label)
                            .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                            .foregroundStyle(OpenSimmerColor.onSurface)
                        Text(option.sub)
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                Spacer(minLength: 0)
            }
            .padding(EdgeInsets(top: 8, leading: 8, bottom: 12, trailing: 8))
            // Even heights per row, like a grid, whichever card's line wraps.
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(
                selected ? OpenSimmerColor.primary.opacity(0.08) : Color.clear,
                in: RoundedRectangle(cornerRadius: 16)
            )
            .background(selected ? OpenSimmerColor.surface : OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 16))
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .strokeBorder(selected ? OpenSimmerColor.primary : OpenSimmerColor.outlineVariant, lineWidth: selected ? 2 : 1)
            )
            .contentShape(RoundedRectangle(cornerRadius: 16))
            .animation(.easeInOut(duration: 0.2), value: selected)
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(selected ? [.isSelected] : [])
    }
}

/// A tiny, decorative picture of the screen: title, three rows and the tab bar.
private struct ScreenSketch: View {
    let option: StartScreen
    let title: String

    var body: some View {
        ZStack(alignment: .bottom) {
            VStack(alignment: .leading, spacing: 6) {
                Text(title)
                    .font(.custom(OpenSimmerFont.displayFamily, size: 11))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                ForEach(0..<3, id: \.self) { i in
                    HStack(spacing: 6) {
                        RoundedRectangle(cornerRadius: 4).fill(thumbColors[i]).frame(width: thumbWidth, height: 18)
                        VStack(alignment: .leading, spacing: 3) {
                            bar(width: lineWidths[i], height: 5, color: OpenSimmerColor.outlineVariant)
                            bar(width: 0.4, height: 4, color: OpenSimmerColor.surfaceContainerHigh)
                        }
                    }
                }
                Spacer(minLength: 0)
            }
            .padding([.top, .horizontal], 10)
            // Tab bar order: Recipes, Meal plan, Shopping, Profile. "Where I left off" has no tab.
            HStack(spacing: 0) {
                ForEach(0..<4, id: \.self) { i in
                    Capsule()
                        .fill(i == activeTab ? OpenSimmerColor.primary : OpenSimmerColor.outline.opacity(0.45))
                        .frame(width: 14, height: 6)
                        .frame(maxWidth: .infinity)
                }
            }
            .frame(height: 20)
            .background(OpenSimmerColor.surfaceContainer)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 132)
        .background(OpenSimmerColor.surface)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        // Drawn over the content, so the tab bar doesn't cover the frame.
        .overlay(RoundedRectangle(cornerRadius: 10).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        .accessibilityHidden(true)
    }

    private func bar(width fraction: CGFloat, height: CGFloat, color: Color) -> some View {
        GeometryReader { proxy in
            Capsule().fill(color).frame(width: proxy.size.width * fraction, height: height)
        }
        .frame(height: height)
    }

    private var thumbColors: [Color] {
        switch option {
        case .ShoppingList: return [OpenSimmerColor.primary, OpenSimmerColor.outlineVariant, OpenSimmerColor.outlineVariant]
        case .LastScreen: return Array(repeating: OpenSimmerColor.surfaceContainerHigh, count: 3)
        default: return [OpenSimmerColor.primaryContainer, OpenSimmerColor.secondaryContainer, OpenSimmerColor.surfaceContainerHigh]
        }
    }

    private var thumbWidth: CGFloat {
        switch option {
        case .Recipes: return 56
        case .ShoppingList: return 10
        default: return 30
        }
    }

    private var lineWidths: [CGFloat] {
        switch option {
        case .MealPlan: return [0.7, 0.55, 0.62]
        case .Recipes: return [0.8, 0.6, 0.7]
        case .ShoppingList: return [0.75, 0.58, 0.66]
        default: return [0.65, 0.5, 0.58]
        }
    }

    private var activeTab: Int {
        switch option {
        case .Recipes: return 0
        case .MealPlan: return 1
        case .ShoppingList: return 2
        default: return -1
        }
    }
}
