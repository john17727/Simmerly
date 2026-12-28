import SwiftUI
import Shared

/// How many saved recipes the main view lists before "See all".
private let savedPreviewRows = 4
/// The storage bar is drawn against at least this much, so a few recipes don't fill it.
private let barMinScaleBytes: Int64 = 45_000_000

/// What's kept offline, how big it is, and what to keep. "See all" pushes every saved recipe.
/// Mirrors `OfflineRecipesBody` in profile/presentation/OfflineRecipesScreen.kt.
struct OfflineRecipesView: View {
    let state: OfflineRecipesState
    let onIntent: (OfflineRecipesIntent) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                if state.deviceFull { DeviceFullBanner(state: state, onIntent: onIntent) }
                StorageCard(state: state, onIntent: onIntent)
                KeepSection(state: state, onIntent: onIntent)
                PhotosSection(state: state, onIntent: onIntent)
                if !state.shown.isEmpty {
                    SavedSection(state: state, onIntent: onIntent)
                    Button(role: .destructive) {
                        onIntent(OfflineRecipesIntent.RemoveAll.shared)
                    } label: {
                        Label("Remove offline copies", systemImage: "trash")
                            .font(OpenSimmerFont.labelLarge)
                            .foregroundStyle(OpenSimmerColor.error)
                            .padding(.horizontal, 12)
                            .frame(minHeight: 44)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
            .animation(.snappy, value: state.shown.count)
        }
        .background(OpenSimmerColor.surface)
        .navigationTitle("Offline recipes")
        .navigationBarTitleDisplayMode(.large)
        .navigationDestination(
            isPresented: Binding(
                get: { state.showingAll },
                set: { if !$0 { onIntent(OfflineRecipesIntent.SeeAllClosed.shared) } }
            )
        ) {
            SavedRecipesView(state: state, onIntent: onIntent)
        }
        .alert(
            confirmTitle,
            isPresented: Binding(
                get: { state.confirmingAll },
                set: { if !$0 { onIntent(OfflineRecipesIntent.DownloadAllDismissed.shared) } }
            )
        ) {
            Button("Download") { onIntent(OfflineRecipesIntent.DownloadAllConfirmed.shared) }
            Button("Cancel", role: .cancel) { onIntent(OfflineRecipesIntent.DownloadAllDismissed.shared) }
        } message: {
            Text(confirmBody)
        }
    }

    private var confirmTitle: String {
        guard let count = state.allCount else { return String(localized: "Download all recipes?") }
        return count == 1 ? String(localized: "Download 1 recipe?") : String(localized: "Download all \(count) recipes?")
    }

    private var confirmBody: String {
        let photos = state.settings.photos
        let word = switch photos {
        case .Full: String(localized: "full-size")
        case .Smaller: String(localized: "smaller")
        default: String(localized: "no")
        }
        var body: String
        if let count = state.allCount {
            let size = ExportedKotlinPackages.dev.juanrincon.opensimmer.offline.domain.formatBytes(bytes: state.estimate.bytesFor(count: count, photos: photos))
            body = String(localized: "That’s about \(size) with \(word) photos, an estimate until it’s done. New recipes on your server download too.")
        } else {
            body = String(localized: "Every recipe on your server downloads, with \(word) photos. New recipes download too.")
        }
        if state.wifiSettingSupported && state.settings.wifiOnly {
            body += " " + String(localized: "It waits for Wi-Fi.")
        }
        return body
    }
}

/// Every saved recipe, largest first, each removable on its own.
struct SavedRecipesView: View {
    let state: OfflineRecipesState
    let onIntent: (OfflineRecipesIntent) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if state.shown.isEmpty {
                    Text("Nothing saved yet. Pick what to keep above.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.vertical, 16)
                        .padding(.horizontal, 4)
                } else {
                    SettingsCard {
                        ForEach(Array(state.shown.enumerated()), id: \.element.id) { index, recipe in
                            if index > 0 { RowDivider() }
                            SavedRecipeRow(recipe: recipe, thumbnail: 56, photosOff: state.settings.photos == OfflinePhotos.None) {
                                Button {
                                    onIntent(OfflineRecipesIntent.RemoveOne(recipeId: recipe.id))
                                } label: {
                                    Image(systemName: "trash")
                                        .font(.system(size: 17))
                                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                        .frame(width: 44, height: 44)
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel("Remove \(recipe.name) from this device")
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
            .animation(.snappy, value: state.shown.count)
        }
        .background(OpenSimmerColor.surface)
        .navigationTitle("Saved recipes")
        .navigationSubtitle(savedSummary(state))
        .navigationBarTitleDisplayMode(.large)
    }
}

// MARK: - Banner and storage

private struct DeviceFullBanner: View {
    let state: OfflineRecipesState
    let onIntent: (OfflineRecipesIntent) -> Void

    var body: some View {
        VStack(alignment: .trailing, spacing: 8) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "externaldrive.badge.exclamationmark")
                    .font(.system(size: 18))
                    .foregroundStyle(OpenSimmerColor.error)
                    .padding(.top, 2)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Your device is full").font(OpenSimmerFont.bodyMedium.weight(.semibold)).foregroundStyle(OpenSimmerColor.onSurface)
                    Text("Downloads stopped at \(state.savedCount) of \(state.shown.count) recipes. Free up space, or save room with smaller photos.")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            if state.settings.photos == .Full {
                TonalButton(title: String(localized: "Use smaller photos")) {
                    onIntent(OfflineRecipesIntent.UseSmallerPhotos.shared)
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(OpenSimmerColor.errorContainer.opacity(0.45), in: RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .contain)
    }
}

private struct StorageCard: View {
    let state: OfflineRecipesState
    let onIntent: (OfflineRecipesIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .lastTextBaseline, spacing: 8) {
                Text(bytes(state.totalBytes)).font(OpenSimmerFont.headlineLarge).foregroundStyle(OpenSimmerColor.onSurface)
                Text("on this device").font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            StorageBar(photoBytes: state.photoBytes, textBytes: state.textBytes)
            HStack(spacing: 16) {
                LegendItem(color: OpenSimmerColor.primary, label: String(localized: "Photos \(bytes(state.photoBytes))"))
                LegendItem(color: OpenSimmerColor.tertiary, label: String(localized: "Recipes \(bytes(state.textBytes))"))
            }
            RowDivider()
            HStack(spacing: 8) {
                let status = statusLine(state)
                VStack(alignment: .leading, spacing: 0) {
                    Text(countLabel(state)).font(OpenSimmerFont.bodyMedium.weight(.semibold)).foregroundStyle(OpenSimmerColor.onSurface)
                    Text(status.text)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(status.isError ? OpenSimmerColor.error : OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.updatesFrequently)
                TonalButton(
                    title: state.syncing ? String(localized: "Syncing") : String(localized: "Sync now"),
                    icon: "arrow.triangle.2.circlepath",
                    spinning: state.syncing,
                    enabled: state.canSyncNow
                ) {
                    onIntent(OfflineRecipesIntent.SyncNow.shared)
                }
            }
        }
        .padding(16)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }
}

/// Photos then recipes, scaled to at least `barMinScaleBytes`; a sliver of text always shows.
private struct StorageBar: View {
    let photoBytes: Int64
    let textBytes: Int64

    var body: some View {
        let total = photoBytes + textBytes
        let scale = Double(max(total, barMinScaleBytes))
        let photo = total > 0 ? Double(photoBytes) / scale : 0
        let text = total > 0 ? max(0.015, Double(textBytes) / scale) : 0
        GeometryReader { proxy in
            HStack(spacing: 2) {
                if photo > 0 { Rectangle().fill(OpenSimmerColor.primary).frame(width: proxy.size.width * photo) }
                if text > 0 { Rectangle().fill(OpenSimmerColor.tertiary).frame(width: proxy.size.width * text) }
                Spacer(minLength: 0)
            }
        }
        .frame(height: 10)
        .background(OpenSimmerColor.outlineVariant)
        .clipShape(Capsule())
        .accessibilityHidden(true)
    }
}

private struct LegendItem: View {
    let color: Color
    let label: String

    var body: some View {
        HStack(spacing: 6) {
            Circle().fill(color).frame(width: 8, height: 8)
            Text(label).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurface)
        }
    }
}

/// A Material tonal button: primary container, optionally with a spinning icon.
private struct TonalButton: View {
    let title: String
    var icon: String? = nil
    var spinning = false
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let icon {
                    Image(systemName: icon)
                        .font(.system(size: 14, weight: .semibold))
                        .symbolEffect(.rotate, options: .repeat(.continuous), isActive: spinning)
                }
                Text(title).font(OpenSimmerFont.labelLarge)
            }
            .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
            .padding(.leading, icon == nil ? 20 : 16)
            .padding(.trailing, 20)
            .frame(minHeight: 40)
            .background(OpenSimmerColor.primaryContainer, in: Capsule())
            .opacity(enabled ? 1 : 0.45)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }
}

// MARK: - Choices

private struct KeepSection: View {
    let state: OfflineRecipesState
    let onIntent: (OfflineRecipesIntent) -> Void

    var body: some View {
        let allSub: String = {
            guard let all = state.allCount else { return String(localized: "Every recipe on your server") }
            let size = bytes(state.estimate.bytesFor(count: all, photos: state.settings.photos))
            return all == 1 ? String(localized: "1 recipe · about \(size)") : String(localized: "\(all) recipes · about \(size)")
        }()
        let planned = Int(state.plannedCount)
        RadioSection(
            heading: String(localized: "Keep on this device"),
            options: [
                RadioOption(value: OfflineKeep.All, label: String(localized: "All recipes"), sub: allSub, icon: "book"),
                RadioOption(
                    value: OfflineKeep.PlannedAndFavorites,
                    label: String(localized: "Planned and favorites"),
                    sub: planned == 1
                        ? String(localized: "This week, next week and favorites · 1 recipe")
                        : String(localized: "This week, next week and favorites · \(planned) recipes"),
                    icon: "calendar"
                ),
                RadioOption(
                    value: OfflineKeep.OnlyOpened,
                    label: String(localized: "Only what I open"),
                    sub: String(localized: "Recipes you’ve opened stay for a while, then clear out"),
                    icon: "cloud"
                ),
            ],
            selected: state.keep,
            onSelect: { onIntent(OfflineRecipesIntent.KeepPicked(keep: $0)) },
            footnote: String(localized: "Your meal plan and shopping lists are always kept offline. They’re small.")
        )
    }
}

private struct PhotosSection: View {
    let state: OfflineRecipesState
    let onIntent: (OfflineRecipesIntent) -> Void

    var body: some View {
        // The Wi-Fi switch belongs with the photos, so it sits closer than the next section.
        VStack(alignment: .leading, spacing: 16) {
            SettingsSection(heading: String(localized: "Photos"), footnote: photosNote) {
                Picker(
                    "Photos",
                    selection: Binding(
                        get: { state.settings.photos },
                        set: { onIntent(OfflineRecipesIntent.PhotosPicked(photos: $0)) }
                    ).tickOnChange()
                ) {
                    Text("Full").tag(OfflinePhotos.Full)
                    Text("Smaller").tag(OfflinePhotos.Smaller)
                    Text("None").tag(OfflinePhotos.None)
                }
                .pickerStyle(.segmented)
                .labelsHidden()
            }
            if state.wifiSettingSupported {
                SettingsCard {
                    SwitchRow(
                        icon: "wifi",
                        title: String(localized: "Download on Wi-Fi only"),
                        subtitle: String(localized: "Recipes and photos wait for Wi-Fi. Opening a recipe still loads it."),
                        isOn: Binding(
                            get: { state.settings.wifiOnly },
                            set: { onIntent(OfflineRecipesIntent.WifiOnlyChanged(value: $0)) }
                        )
                    )
                }
            }
        }
    }

    private var photosNote: String {
        switch state.settings.photos {
        case .Full: String(localized: "Same quality as your server. Best for step photos.")
        case .Smaller: String(localized: "Sized for this screen. About a third of the space.")
        default: String(localized: "Text only. Photos load when you’re online.")
        }
    }
}

// MARK: - Saved recipes

private struct SavedSection: View {
    let state: OfflineRecipesState
    let onIntent: (OfflineRecipesIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Saved recipes")
                    .font(OpenSimmerFont.titleSmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .accessibilityAddTraits(.isHeader)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Button("See all \(state.shown.count)") { onIntent(OfflineRecipesIntent.SeeAllOpened.shared) }
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.primary)
                    .frame(minHeight: 44)
            }
            .padding(.leading, 4)
            SettingsCard {
                ForEach(Array(state.shown.prefix(savedPreviewRows).enumerated()), id: \.element.id) { index, recipe in
                    if index > 0 { RowDivider() }
                    SavedRecipeRow(recipe: recipe, thumbnail: 48, photosOff: state.settings.photos == OfflinePhotos.None) {
                        RowStatusIcon(status: recipe.status)
                    }
                }
            }
        }
    }
}

private struct SavedRecipeRow<Trailing: View>: View {
    let recipe: OfflineRecipe
    let thumbnail: CGFloat
    let photosOff: Bool
    @ViewBuilder let trailing: Trailing

    var body: some View {
        let dimmed = recipe.status != .Saved
        let meta = rowMeta(recipe, photosOff: photosOff)
        HStack(spacing: 12) {
            RemoteImage(url: recipe.image, targetSize: CGSize(width: thumbnail, height: thumbnail)) {
                OpenSimmerColor.surfaceContainerHighest
            }
            .frame(width: thumbnail, height: thumbnail)
            .background(OpenSimmerColor.surfaceContainerHighest)
            .clipShape(RoundedRectangle(cornerRadius: 8))
            .opacity(dimmed ? 0.6 : 1)
            VStack(alignment: .leading, spacing: 0) {
                Text(recipe.name)
                    .font(OpenSimmerFont.bodyMedium.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(2)
                Text(meta.text)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(meta.isError ? OpenSimmerColor.error : OpenSimmerColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            trailing
        }
        .padding(EdgeInsets(top: 8, leading: 8, bottom: 8, trailing: 12))
        .frame(minHeight: thumbnail + 16)
    }
}

private struct RowStatusIcon: View {
    let status: OfflineRecipeStatus

    var body: some View {
        switch status {
        case .Downloading:
            ProgressView().controlSize(.small).accessibilityLabel("Downloading")
        case .Failed:
            icon("exclamationmark.circle.fill", OpenSimmerColor.error, String(localized: "Download failed"))
        case .Queued:
            icon("clock", OpenSimmerColor.onSurfaceVariant, String(localized: "Waiting to download"))
        default:
            icon("checkmark.circle", OpenSimmerColor.tertiary, String(localized: "Saved"))
        }
    }

    private func icon(_ name: String, _ color: Color, _ label: String) -> some View {
        Image(systemName: name)
            .font(.system(size: 19))
            .foregroundStyle(color)
            .frame(width: 24, height: 24)
            .accessibilityLabel(label)
    }
}

// MARK: - Wording

private func bytes(_ value: Int64) -> String { ExportedKotlinPackages.dev.juanrincon.opensimmer.offline.domain.formatBytes(bytes: value) }

private func savedSummary(_ state: OfflineRecipesState) -> String {
    let count = state.shown.count
    let size = bytes(state.totalBytes)
    return count == 1
        ? String(localized: "1 recipe · \(size) · largest first")
        : String(localized: "\(count) recipes · \(size) · largest first")
}

private func countLabel(_ state: OfflineRecipesState) -> String {
    let saved = Int(state.savedCount)
    if state.shown.isEmpty { return String(localized: "No recipes saved") }
    if saved < state.shown.count && !state.syncing {
        return String(localized: "\(saved) of \(state.shown.count) recipes saved")
    }
    return saved == 1 ? String(localized: "1 recipe saved") : String(localized: "\(saved) recipes saved")
}

/// The line under the count, and whether it reports a problem.
private func statusLine(_ state: OfflineRecipesState) -> (text: String, isError: Bool) {
    if case .syncing(let syncingBox) = state.status.sealedType() {
        let syncing = syncingBox.value
        if syncing.total > 0 { return (String(localized: "Downloading \(syncing.done + 1) of \(syncing.total)…"), false) }
        return (String(localized: "Downloading changes…"), false)
    }
    if state.deviceFull { return (String(localized: "Stopped, device is full"), true) }
    let failed = Int(state.failedCount)
    if failed > 0 {
        return (failed == 1 ? String(localized: "1 recipe couldn’t download") : String(localized: "\(failed) recipes couldn’t download"), true)
    }
    if state.keep == .OnlyOpened && state.shown.isEmpty { return (String(localized: "Recipes load when you open them"), false) }
    if let synced = state.lastSynced {
        return (String(localized: "Last synced \(ProfileTime.moment(synced.date))"), false)
    }
    return (String(localized: "Not synced yet"), false)
}

private func rowMeta(_ recipe: OfflineRecipe, photosOff: Bool) -> (text: String, isError: Bool) {
    if recipe.deviceFull && recipe.status != .Saved { return (String(localized: "Stopped, device is full"), true) }
    switch recipe.status {
    case .Failed: return (String(localized: "Couldn’t download. Sync now to try again."), true)
    case .Downloading: return (String(localized: "Downloading…"), false)
    case .Queued: return (String(localized: "Waiting to download"), false)
    default: break
    }
    if recipe.photoBytes == 0 && !photosOff {
        return (String(localized: "\(bytes(recipe.totalBytes)) · no photo"), false)
    }
    return (bytes(recipe.totalBytes), false)
}
