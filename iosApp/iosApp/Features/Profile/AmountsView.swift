import SwiftUI
import Shared

/// How amounts are written in recipes and shopping, with a live, scalable preview. Mirrors
/// `AmountsBody` in profile/presentation/AmountsScreen.kt.
struct AmountsView: View {
    let model: AmountsModel

    var body: some View {
        let format = model.format
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                AmountsPreview(format: format)

                SettingsSection(
                    heading: String(localized: "Numbers"),
                    footnote: String(localized: "Applies to every unit, even ones set to decimals in Mealie.")
                ) {
                    Picker(
                        "Numbers",
                        selection: Binding(get: { format.numbers }, set: { model.selectNumbers($0) }).tickOnChange()
                    ) {
                        Text("½  Fractions").tag(NumberStyle.Fractions)
                        Text("0.5  Decimals").tag(NumberStyle.Decimals)
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                }

                RadioSection(
                    heading: String(localized: "Units"),
                    options: [
                        RadioOption(value: UnitStyle.Short, label: String(localized: "Short"), sub: String(localized: "2 tbsp, ¼ tsp, 1½ lb")),
                        RadioOption(value: UnitStyle.SpelledOut, label: String(localized: "Spelled out"), sub: String(localized: "2 tablespoons, ¼ teaspoon")),
                        RadioOption(value: UnitStyle.SameAsMealie, label: String(localized: "Same as Mealie"), sub: String(localized: "Follows each unit’s abbreviation setting on your server")),
                    ],
                    selected: format.units,
                    onSelect: model.selectUnits
                )

                SettingsSection(
                    heading: String(localized: "When scaling"),
                    footnote: String(localized: "Only changes how amounts are shown. Recipes on your Mealie server stay as they are.")
                ) {
                    SettingsCard {
                        SwitchRow(
                            icon: "ruler",
                            title: String(localized: "Round to easy measures"),
                            subtitle: format.numbers == .Fractions
                                ? String(localized: "Snaps to ⅛, ¼, ⅓, ½, ⅔, ¾ and friends. Off shows exact 16ths.")
                                : String(localized: "Two decimal places at most. Off shows up to three."),
                            isOn: Binding(get: { format.roundWhenScaled }, set: { model.setRoundWhenScaled($0) })
                        )
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Amounts")
        .navigationBarTitleDisplayMode(.large)
    }
}

/// One line of the preview recipe; a nil `quantity` is a line without an amount.
private struct PreviewLine {
    let quantity: Double?
    let unit: AmountUnit?
    let food: String
}

private let previewServings = 4

// "cup" isn't abbreviated on a stock Mealie server, the others are, so "Same as Mealie" shows a mix.
// Kotlin `AmountUnit`s aren't Sendable, so the sample stays on the main actor with the view.
@MainActor private let previewLines: [PreviewLine] = [
    PreviewLine(quantity: 1.5, unit: AmountUnit(name: "cup", pluralName: "cups", abbreviation: "cup", pluralAbbreviation: nil, useAbbreviation: false), food: String(localized: "all-purpose flour")),
    PreviewLine(quantity: 2, unit: AmountUnit(name: "tablespoon", pluralName: "tablespoons", abbreviation: "tbsp", pluralAbbreviation: nil, useAbbreviation: true), food: String(localized: "olive oil")),
    PreviewLine(quantity: 0.25, unit: AmountUnit(name: "teaspoon", pluralName: "teaspoons", abbreviation: "tsp", pluralAbbreviation: nil, useAbbreviation: true), food: String(localized: "kosher salt")),
    PreviewLine(quantity: 1.5, unit: AmountUnit(name: "pound", pluralName: "pounds", abbreviation: "lb", pluralAbbreviation: nil, useAbbreviation: true), food: String(localized: "chicken thighs")),
    PreviewLine(quantity: 3, unit: nil, food: String(localized: "garlic cloves, minced")),
    PreviewLine(quantity: nil, unit: nil, food: String(localized: "Salt and pepper to taste")),
]

/// A sample ingredient list written with the current setting, scalable to try rounding.
private struct AmountsPreview: View {
    let format: AmountFormat
    @State private var servings = previewServings

    var body: some View {
        let scale = Double(servings) / Double(previewServings)
        PreviewStage(
            caption: String(localized: "Preview from a recipe that serves 4. Try changing the servings. Lines without an amount, like “to taste”, always stay as written."),
            cardPadding: EdgeInsets(top: 12, leading: 14, bottom: 4, trailing: 14)
        ) {
            HStack {
                Text("Ingredients")
                    .font(OpenSimmerFont.headlineSmall)
                    .frame(maxWidth: .infinity, alignment: .leading)
                StepperPill(
                    label: servings == 1 ? String(localized: "1 serving") : String(localized: "\(servings) servings"),
                    canDecrease: servings > 1,
                    onDecrease: {
                        AppHaptics.tick()
                        servings = max(1, servings - 1)
                    },
                    onIncrease: {
                        AppHaptics.tick()
                        servings += 1
                    }
                )
            }
            .padding(.bottom, 4)
            ForEach(Array(previewLines.enumerated()), id: \.offset) { index, line in
                if index > 0 { RowDivider() }
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    if let quantity = line.quantity {
                        Text(ExportedKotlinPackages.dev.juanrincon.opensimmer.core.utils.formatAmount(
                            quantity: quantity * scale,
                            unit: line.unit,
                            format: format,
                            scaled: servings != previewServings
                        ))
                        .font(OpenSimmerFont.bodyLarge.weight(.semibold))
                        .lineLimit(1)
                        .fixedSize()
                    }
                    Text(line.food).font(OpenSimmerFont.bodyLarge)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.vertical, 8)
            }
        }
    }
}
