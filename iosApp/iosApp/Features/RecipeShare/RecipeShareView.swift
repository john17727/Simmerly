import SwiftUI
import Shared

struct RecipeShareView: View {
    let state: RecipeShareState
    let recipe: RecipeDetailUi
    let onEvent: (RecipeShareIntent) -> Void
    let onClose: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            SheetHeader(title: "Share recipe", subtitle: recipe.title.localized, onClose: onClose)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    ShareTabs(selected: state.tab, onSelect: { onEvent(RecipeShareIntent.TabSelected(tab: $0)) })
                    if let banner = state.banner { BannerLine(banner: banner) }
                    if state.tab == .Text {
                        TextTab(parts: state.parts, recipe: recipe, onEvent: onEvent)
                    } else {
                        link
                    }
                }
                .padding(EdgeInsets(top: 0, leading: 16, bottom: 24, trailing: 16))
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .alert("Turn off this link?", isPresented: asksToTurnOff) {
            Button("Keep link", role: .cancel) { onEvent(RecipeShareIntent.TurnOffDismissed.shared) }
            Button("Turn off", role: .destructive) { onEvent(RecipeShareIntent.TurnOffConfirmed.shared) }
        } message: {
            if state.turnOffFailed {
                Text("Couldn't turn off the link. Your server didn't answer.")
            } else {
                Text("It stops working right away for everyone who has it. You can't turn it back on, but you can create a new one.")
            }
        }
    }

    /// Closes while the link is being turned off, and comes back if that fails. The buttons say what
    /// was chosen, so closing itself has nothing to report.
    private var asksToTurnOff: Binding<Bool> {
        Binding(get: { state.turningOffId != nil && !state.isTurningOff }, set: { _ in })
    }

    @ViewBuilder private var link: some View {
        switch state.step {
        case .Loading:
            ProgressView().frame(maxWidth: .infinity).frame(height: 240)
        case .Ready:
            if let current = state.current { ReadyStep(link: current, hasMore: state.links.count > 1, onEvent: onEvent) }
        case .List:
            ListStep(links: state.links, onEvent: onEvent)
        case .New:
            NewStep(state: state, onEvent: onEvent)
        }
    }
}

private struct ShareTabs: View {
    let selected: ShareTab
    let onSelect: (ShareTab) -> Void

    var body: some View {
        HStack(spacing: 4) {
            tab(.Link, "Link", icon: "link")
            tab(.Text, "Text", icon: "text.alignleft")
        }
        .padding(4)
        .background(OpenSimmerColor.surfaceContainer, in: Capsule())
    }

    private func tab(_ tab: ShareTab, _ title: LocalizedStringKey, icon: String) -> some View {
        let isSelected = tab == selected
        return Button { onSelect(tab) } label: {
            Label(title, systemImage: icon)
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(isSelected ? OpenSimmerColor.onSurface : OpenSimmerColor.onSurfaceVariant)
                .frame(maxWidth: .infinity)
                .frame(height: 44)
                .background {
                    if isSelected { Capsule().fill(OpenSimmerColor.surface).shadow(color: .black.opacity(0.16), radius: 1, y: 1) }
                }
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct BannerLine: View {
    let banner: ShareBanner

    var body: some View {
        Label(
            banner == .LinkTurnedOff ? String(localized: "Link turned off") : String(localized: "Link copied"),
            systemImage: "checkmark.circle.fill"
        )
        .font(OpenSimmerFont.bodyMedium.weight(.medium))
        .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 12))
    }
}

private struct InfoLine: View {
    let icon: String
    let text: LocalizedStringKey

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon).font(.system(size: 17)).frame(width: 22)
            Text(text).font(OpenSimmerFont.bodyMedium)
        }
        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
    }
}

// MARK: - New link

private struct NewStep: View {
    let state: RecipeShareState
    let onEvent: (RecipeShareIntent) -> Void
    @State private var pickingDate = false

    var body: some View {
        if state.isOffline {
            notice(
                icon: "icloud.slash", title: "You're offline",
                text: "Links are made by your server. Sharing as text works without it."
            )
        } else if state.onHomeNetwork, let host = state.host {
            notice(
                icon: "house.fill", title: "Your server looks like it's on your home network",
                text: "\(host) may only open on your Wi-Fi, so this link might not work for people elsewhere."
            )
        }
        InfoLine(icon: "globe", text: "Anyone with the link can see this recipe in a browser, without an account. If you edit the recipe, they see the new version.")
        VStack(alignment: .leading, spacing: 8) {
            Text("Link works for").font(OpenSimmerFont.titleSmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            FlowLayout(spacing: 8) {
                span(.Day, String(localized: "1 day"))
                span(.Week, String(localized: "1 week"))
                span(.Month, String(localized: "30 days"))
                PillChip(title: state.pickedDateLabel ?? String(localized: "Pick a date"), isOn: state.span == .PickedDate) {
                    pickingDate = true
                }
                .popover(isPresented: $pickingDate) {
                    LastDayPicker(selected: state.lastDay, today: state.today) { day in
                        pickingDate = false
                        onEvent(RecipeShareIntent.DatePicked(date: day))
                    }
                }
            }
            Text("Stops working after \(state.lastDayLabel).")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        if state.createFailed {
            StatusLine(
                icon: "exclamationmark.circle.fill",
                text: String(localized: "Couldn't create the link. Your server didn't answer."),
                color: OpenSimmerColor.error
            )
        }
        FilledButton(
            title: state.isCreating ? String(localized: "Creating…")
                : state.createFailed ? String(localized: "Try again") : String(localized: "Create link"),
            icon: "link.badge.plus",
            busy: state.isCreating,
            enabled: !state.isCreating && !state.isOffline,
            action: { onEvent(RecipeShareIntent.CreateLink.shared) }
        )
    }

    private func span(_ span: ShareSpan, _ title: String) -> some View {
        PillChip(title: title, isOn: state.span == span) { onEvent(RecipeShareIntent.SpanSelected(span: span)) }
    }

    private func notice(icon: String, title: LocalizedStringKey, text: LocalizedStringKey) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon).font(.system(size: 17)).frame(width: 22)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(OpenSimmerFont.titleSmall)
                Text(text).font(OpenSimmerFont.bodyMedium)
                Button("Share as text instead") { onEvent(RecipeShareIntent.TabSelected(tab: .Text)) }
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.primary)
                    .frame(minHeight: 44)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
        .padding(EdgeInsets(top: 12, leading: 16, bottom: 0, trailing: 16))
        .background(OpenSimmerColor.primaryContainer.opacity(0.35), in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.primaryContainer, lineWidth: 1))
    }
}

private struct PillChip: View {
    let title: String
    let isOn: Bool
    var checkmark = false
    let action: () -> Void

    var body: some View {
        Button {
            AppHaptics.tick()
            action()
        } label: {
            HStack(spacing: 6) {
                if checkmark, isOn { Image(systemName: "checkmark").font(.system(size: 13, weight: .semibold)) }
                Text(title).font(OpenSimmerFont.labelLarge)
            }
            .foregroundStyle(isOn ? OpenSimmerColor.onPrimaryContainer : OpenSimmerColor.onSurfaceVariant)
            .padding(.horizontal, 16)
            .frame(height: 44)
            .background { if isOn { Capsule().fill(OpenSimmerColor.primaryContainer) } }
            .overlay { if !isOn { Capsule().strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1) } }
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

/// One tap picks the day. Days cross from Kotlin in UTC, so the calendar runs in UTC too.
private struct LastDayPicker: View {
    let selected: LocalDate
    let today: LocalDate
    let onPick: (LocalDate) -> Void

    var body: some View {
        DatePicker(
            "Link works until",
            selection: Binding(
                get: { PlanDay.date(PlanDay.epochDay(selected)) },
                set: { onPick(PlanDay.kotlin(Int(($0.timeIntervalSince1970 / 86_400).rounded(.down)))) }
            ),
            in: PlanDay.date(PlanDay.epochDay(today))...,
            displayedComponents: .date
        )
        .datePickerStyle(.graphical)
        .environment(\.timeZone, PlanDay.calendar.timeZone)
        .tint(OpenSimmerColor.primary)
        .frame(width: 320)
        .padding(12)
        .presentationCompactAdaptation(.popover)
    }
}

// MARK: - Links

private struct ReadyStep: View {
    let link: ShareLinkUi
    let hasMore: Bool
    let onEvent: (RecipeShareIntent) -> Void

    var body: some View {
        VStack(spacing: 12) {
            // White behind the code in every theme: cameras need the contrast.
            QRCodeImage(text: link.url)
                .padding(12)
                .frame(width: 168, height: 168)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 12))
                .accessibilityLabel("QR code for the recipe link")
            Text("Scan with a phone camera to open the recipe")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        .padding(16)
        .frame(maxWidth: .infinity)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))

        LinkCopyRow(meta: String(localized: "Works until \(link.until)"), link: link.url)

        if let url = URL(string: link.url) {
            ShareLink(item: url) { ShareLabel(title: "Share link") }.buttonStyle(.plain)
        }
        HStack {
            Button { onEvent(RecipeShareIntent.MoreClicked.shared) } label: {
                Label(hasMore ? "All links" : "New link", systemImage: hasMore ? "list.bullet" : "link.badge.plus")
            }
            .foregroundStyle(OpenSimmerColor.primary)
            Spacer()
            Button { onEvent(RecipeShareIntent.TurnOffRequested(id: link.id)) } label: {
                Label("Turn off link", systemImage: "xmark.circle")
            }
            .foregroundStyle(OpenSimmerColor.error)
        }
        .font(OpenSimmerFont.labelLarge)
        .buttonStyle(.plain)
        .frame(minHeight: 44)
        .padding(.horizontal, 12)
    }
}

private struct ListStep: View {
    let links: [ShareLinkUi]
    let onEvent: (RecipeShareIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Links that work now").font(OpenSimmerFont.titleSmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            SettingsCard {
                ForEach(Array(links.enumerated()), id: \.element.id) { index, link in
                    if index > 0 { RowDivider() }
                    row(link)
                }
            }
            Text("Tap a link to share it or show its QR code. Links made in Mealie's web app are here too.")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        OutlinedWideButton(title: "Create another link", icon: "link.badge.plus") {
            onEvent(RecipeShareIntent.NewLinkClicked.shared)
        }
    }

    private func row(_ link: ShareLinkUi) -> some View {
        HStack(spacing: 0) {
            Button { onEvent(RecipeShareIntent.LinkOpened(id: link.id)) } label: {
                HStack(spacing: 16) {
                    Image(systemName: "link")
                        .font(.system(size: 18))
                        .frame(width: 24)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Until \(link.until)")
                            .font(OpenSimmerFont.bodyLarge.weight(.medium))
                            .foregroundStyle(OpenSimmerColor.onSurface)
                        if let created = link.created?.localized {
                            Text(created).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .padding(.leading, 16)
                .frame(minHeight: 64)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            iconButton("doc.on.doc", OpenSimmerColor.onSurfaceVariant) {
                UIPasteboard.general.string = link.url
                AppHaptics.confirm()
                onEvent(RecipeShareIntent.ListLinkCopied.shared)
            }
            .accessibilityLabel("Copy link that works until \(link.until)")
            iconButton("xmark.circle", OpenSimmerColor.error) { onEvent(RecipeShareIntent.TurnOffRequested(id: link.id)) }
                .accessibilityLabel("Turn off link that works until \(link.until)")
        }
        .padding(.trailing, 4)
    }

    private func iconButton(_ icon: String, _ color: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon).font(.system(size: 18)).foregroundStyle(color).frame(width: 44, height: 44)
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Text

private struct TextTab: View {
    let parts: ShareParts
    let recipe: RecipeDetailUi
    let onEvent: (RecipeShareIntent) -> Void
    @State private var copied = false

    var body: some View {
        let message = RecipeActionsIos.shared.text(recipe: recipe, parts: parts, format: AppSettings.shared.amountFormat).localized
        let hasIngredients = !recipe.ingredients.isEmpty
        let hasSteps = !recipe.instructions.isEmpty
        InfoLine(icon: "message", text: "Sends the recipe as a message. Works for anyone, even if they can't reach your server.")
        FlowLayout(spacing: 8) {
            // The last of ingredients and steps stays on.
            if hasIngredients {
                part("Ingredients", parts.ingredients, locked: !(hasSteps && parts.steps), RecipeShareIntent.ToggleIngredients.shared)
            }
            if hasSteps {
                part("Steps", parts.steps, locked: !(hasIngredients && parts.ingredients), RecipeShareIntent.ToggleSteps.shared)
            }
            if let link = recipe.link, !link.isEmpty {
                part("Original link", parts.originalLink, locked: false, RecipeShareIntent.ToggleOriginalLink.shared)
            }
        }
        ScrollView {
            Text(message)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
        }
        .frame(height: 296)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        if recipe.servings > 0, hasIngredients {
            Text("Amounts are for \(recipe.formattedServings.localized), as set on the recipe page.")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        HStack(spacing: 8) {
            OutlinedWideButton(title: copied ? "Copied" : "Copy", icon: copied ? "checkmark" : "doc.on.doc") {
                UIPasteboard.general.string = message
                AppHaptics.confirm()
                copied = true
            }
            ShareLink(item: message) { ShareLabel(title: "Share text") }.buttonStyle(.plain)
        }
        .task(id: copied) {
            guard copied else { return }
            try? await Task.sleep(for: .seconds(2))
            copied = false
        }
    }

    private func part(_ title: LocalizedStringResource, _ isOn: Bool, locked: Bool, _ intent: RecipeShareIntent) -> some View {
        PillChip(title: String(localized: title), isOn: isOn, checkmark: true) { onEvent(intent) }
            .disabled(isOn && locked)
    }
}

// MARK: - Buttons

private struct ShareLabel: View {
    let title: LocalizedStringKey

    var body: some View {
        Label(title, systemImage: "square.and.arrow.up")
            .font(OpenSimmerFont.labelLarge)
            .foregroundStyle(OpenSimmerColor.onPrimary)
            .frame(maxWidth: .infinity)
            .frame(minHeight: 48)
            .background(OpenSimmerColor.primary, in: Capsule())
    }
}

private struct OutlinedWideButton: View {
    let title: LocalizedStringKey
    let icon: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Label(title, systemImage: icon)
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .frame(maxWidth: .infinity)
                .frame(minHeight: 48)
                .overlay(Capsule().strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
    }
}
