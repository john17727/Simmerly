import SwiftUI
import Shared

/// The household's name and group, the meal plan's week start, privacy and new recipe defaults.
/// Mirrors `HouseholdSettingsBody` in profile/presentation/HouseholdSettingsScreen.kt. The week
/// picker is a sheet on iPhone and a form-sized sheet on iPad, like the phone sheet and pane dialog.
struct HouseholdSettingsView: View {
    let state: HouseholdSettingsState
    let onEvent: (HouseholdSettingsIntent) -> Void

    var body: some View {
        let householdName = state.displayName
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                if state.isOffline {
                    SettingsNotice(
                        icon: "icloud.slash",
                        title: String(localized: "You’re offline"),
                        body: state.syncedAt.map {
                            String(localized: "Showing settings from \(ProfileTime.moment($0.date)). Changes can’t be saved until you reconnect.")
                        } ?? String(localized: "Showing your saved settings. Changes can’t be saved until you reconnect.")
                    )
                }
                if !state.canManage && state.loaded {
                    SettingsNotice(
                        icon: "lock",
                        title: String(localized: "View only"),
                        body: String(localized: "Only people who can manage the household can change these.")
                    )
                }

                HouseholdHero(state: state, onRename: { onEvent(HouseholdSettingsIntent.RenameClicked.shared) })

                SettingsSection(heading: String(localized: "Meal plan")) {
                    SettingsCard {
                        LinkRow(
                            icon: "calendar",
                            title: String(localized: "Week starts on"),
                            subtitle: String(localized: "Meal plan weeks and “Plan next week”"),
                            value: RemindersIos.shared.dayName(day: state.preferences.firstDayOfWeek),
                            trailing: state.canEdit ? "chevron.right" : nil,
                            enabled: state.canEdit,
                            action: { onEvent(HouseholdSettingsIntent.WeekPickerOpened.shared) }
                        )
                    }
                }

                SettingsSection(heading: String(localized: "Privacy and sharing")) {
                    SettingsCard {
                        HouseholdSwitchRow(item: .PrivateHousehold, state: state, householdName: householdName, onEvent: onEvent)
                        RowDivider()
                        HouseholdSwitchRow(item: .LockRecipeEdits, state: state, householdName: householdName, onEvent: onEvent)
                    }
                }

                SettingsSection(
                    heading: String(localized: "New recipe defaults"),
                    footnote: String(localized: "Applies to recipes added from now on. Existing recipes keep their own settings.")
                ) {
                    SettingsCard {
                        let defaults: [HouseholdSwitch] = [.RecipePublic, .ShowNutrition, .ShowAssets, .LandscapeView, .DisableComments]
                        ForEach(Array(defaults.enumerated()), id: \.offset) { index, item in
                            if index > 0 { RowDivider() }
                            HouseholdSwitchRow(item: item, state: state, householdName: householdName, onEvent: onEvent)
                        }
                    }
                }

                Text("Changes save right away and apply to everyone in \(householdName), on every device and on the web.")
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Household settings")
        .navigationBarTitleDisplayMode(.large)
        .sheet(isPresented: Binding(
            get: { state.weekPickerOpen },
            set: { if !$0 { onEvent(HouseholdSettingsIntent.WeekPickerDismissed.shared) } }
        )) {
            WeekStartSheet(selected: state.preferences.firstDayOfWeek, householdName: householdName, onEvent: onEvent)
        }
        .alert(
            "Rename household",
            isPresented: Binding(
                // Hidden while saving; a refusal brings it back with the name still typed.
                get: { state.renameDialog.map { !$0.saving } ?? false },
                set: { _ in }
            )
        ) {
            TextField(
                "Household name",
                text: Binding(
                    get: { state.renameDialog?.name ?? "" },
                    set: { onEvent(HouseholdSettingsIntent.RenameChanged(name: $0)) }
                )
            )
            .textInputAutocapitalization(.words)
            Button("Cancel", role: .cancel) { onEvent(HouseholdSettingsIntent.RenameDismissed.shared) }
            Button("Save") { onEvent(HouseholdSettingsIntent.RenameConfirmed.shared) }
                .disabled(state.renameDialog?.name.trimmingCharacters(in: .whitespaces).isEmpty ?? true)
        } message: {
            if state.renameDialog?.failed == true {
                Text("Couldn’t rename the household. Try again.")
            }
        }
    }
}

extension HouseholdSettingsState {
    /// The household's name, or "your household" before it's known.
    var displayName: String {
        name.isEmpty ? String(localized: "your household") : name
    }
}

// MARK: - Hero

/// The household's name on a soft accent gradient, with the member count and group under it.
private struct HouseholdHero: View {
    let state: HouseholdSettingsState
    let onRename: () -> Void

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: "house.fill")
                .font(.system(size: 26))
                .foregroundStyle(OpenSimmerColor.primary)
                .frame(width: 56, height: 56)
                .background(OpenSimmerColor.surface, in: RoundedRectangle(cornerRadius: 16))
                .shadow(color: .black.opacity(0.12), radius: 2, y: 1)
            VStack(alignment: .leading, spacing: 2) {
                Text(state.name)
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                Text(subtitle)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if state.isAdmin {
                Button(action: onRename) {
                    Image(systemName: "pencil")
                        .font(.system(size: 18, weight: .medium))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 40, height: 40)
                        .background(OpenSimmerColor.surface.opacity(0.7), in: Circle())
                }
                .buttonStyle(.plain)
                .disabled(!state.canRename)
                .opacity(state.canRename ? 1 : 0.45)
                .accessibilityLabel("Rename household")
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 20)
        .background {
            CSSLinearGradient(angle: 160, from: OpenSimmerColor.primaryContainer, to: OpenSimmerColor.surface, endStop: 1)
        }
        .clipShape(RoundedRectangle(cornerRadius: 24))
    }

    private var subtitle: String {
        let members = state.memberCount == 1
            ? String(localized: "1 member")
            : String(localized: "\(Int(state.memberCount)) members")
        return state.groupName.isEmpty ? members : "\(members) · \(state.groupName)"
    }
}

// MARK: - Switches

private struct HouseholdSwitchRow: View {
    let item: HouseholdSwitch
    let state: HouseholdSettingsState
    let householdName: String
    let onEvent: (HouseholdSettingsIntent) -> Void

    var body: some View {
        let lockedByPrivate = item == .RecipePublic && state.publicLockedByPrivate
        SwitchRow(
            icon: item.icon,
            title: item.title(householdName),
            subtitle: lockedByPrivate ? String(localized: "Turned off by Private household") : subtitle,
            isOn: Binding(
                get: { state.isOn(switch: item) },
                set: { onEvent(HouseholdSettingsIntent.Toggled(switch: item, on: $0)) }
            ),
            enabled: state.canEdit && !lockedByPrivate
        )
        .frame(minHeight: item == .PrivateHousehold || item == .LockRecipeEdits ? 72 : 64)
    }

    private var subtitle: String {
        switch item {
        case .PrivateHousehold:
            return state.preferences.privateHousehold
                ? String(localized: "Nobody outside your group can see \(householdName) or its recipes")
                : String(localized: "Off: public recipes can be viewed with a link")
        case .LockRecipeEdits: return String(localized: "Other households in your group can view but not change them")
        case .RecipePublic: return String(localized: "Anyone with the link can view it")
        case .ShowNutrition: return String(localized: "Nutrition facts on the recipe page")
        case .ShowAssets: return String(localized: "Files attached to the recipe")
        case .LandscapeView: return String(localized: "Wide layout on the Mealie website")
        case .DisableComments: return String(localized: "Nobody can comment on the recipe")
        }
    }
}

extension HouseholdSwitch {
    var icon: String {
        switch self {
        case .PrivateHousehold: return "eye.slash"
        case .LockRecipeEdits: return "pencil.slash"
        case .RecipePublic: return "globe"
        case .ShowNutrition: return "fork.knife"
        case .ShowAssets: return "paperclip"
        case .LandscapeView: return "rectangle"
        case .DisableComments: return "bubble.left.and.exclamationmark.bubble.right"
        }
    }

    func title(_ householdName: String) -> String {
        switch self {
        case .PrivateHousehold: return String(localized: "Private household")
        case .LockRecipeEdits: return String(localized: "Only \(householdName) can edit its recipes")
        case .RecipePublic: return String(localized: "Public")
        case .ShowNutrition: return String(localized: "Show nutrition")
        case .ShowAssets: return String(localized: "Show attachments")
        case .LandscapeView: return String(localized: "Landscape view")
        case .DisableComments: return String(localized: "Turn off comments")
        }
    }
}

// MARK: - Week start

/// The week's first day, Sunday to Saturday as Mealie lists them.
private struct WeekStartSheet: View {
    let selected: DayOfWeek
    let householdName: String
    let onEvent: (HouseholdSettingsIntent) -> Void
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    private static let days: [DayOfWeek] = [.SUNDAY, .MONDAY, .TUESDAY, .WEDNESDAY, .THURSDAY, .FRIDAY, .SATURDAY]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("Week starts on")
                    .font(OpenSimmerFont.headlineSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 4)
                Text("For everyone in \(householdName). This device’s calendar isn’t changed.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 12)
                ForEach(Self.days, id: \.self) { day in
                    let isSelected = day == selected
                    Button {
                        if !isSelected { AppHaptics.tick() }
                        onEvent(HouseholdSettingsIntent.WeekStartPicked(day: day))
                    } label: {
                        HStack(spacing: 16) {
                            RadioIndicator(selected: isSelected)
                            Text(RemindersIos.shared.dayName(day: day))
                                .font(OpenSimmerFont.bodyLarge)
                                .foregroundStyle(OpenSimmerColor.onSurface)
                            Spacer()
                        }
                        .padding(.horizontal, 24)
                        .frame(minHeight: horizontalSizeClass == .regular ? 48 : 56)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(isSelected ? [.isSelected] : [])
                }
                if horizontalSizeClass == .regular {
                    HStack {
                        Spacer()
                        Button("Cancel") { onEvent(HouseholdSettingsIntent.WeekPickerDismissed.shared) }
                            .font(OpenSimmerFont.labelLarge)
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 8)
                }
            }
            .padding(.vertical, 24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(OpenSimmerColor.surfaceContainerLow)
        // Tall enough for all seven days on a phone without dragging.
        .presentationDetents([.height(620), .large])
        .presentationBackground(OpenSimmerColor.surfaceContainerLow)
        .presentationDragIndicator(.visible)
        .presentationSizing(.form)
    }
}
