import SwiftUI
import Shared

/// The app's own license, then a searchable, filterable list of every project it's built on.
/// Mirrors `LicensesBody` in profile/presentation/LicensesScreen.kt.
struct LicensesView: View {
    let model: LicensesModel
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    var body: some View {
        let state = model.state
        let pane = horizontalSizeClass == .regular
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if state.loading {
                    ProgressView()
                        .progressViewStyle(.linear)
                        .tint(OpenSimmerColor.primary)
                } else {
                    content(state: state, pane: pane)
                }
            }
            .padding(.horizontal, pane ? 24 : 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(OpenSimmerColor.background)
        .navigationTitle("Open-source licenses")
        .navigationBarTitleDisplayMode(.large)
    }

    @ViewBuilder
    private func content(state: LicensesState, pane: Bool) -> some View {
        if let app = state.app, state.query.trimmingCharacters(in: .whitespaces).isEmpty {
            AppLicenseCard(app: app) { LicenseDetailView(model: model, id: app.id) }
        }
        VStack(alignment: .leading, spacing: 12) {
            SearchField(
                query: Binding(get: { state.query }, set: { model.send(LicensesIntent.QueryChanged(value: $0)) }),
                total: Int(state.totalCount),
                onClear: { model.send(LicensesIntent.ClearSearch.shared) }
            )
            LicenseFilters(filters: state.filters, selected: state.filter, wrap: pane) {
                model.send(LicensesIntent.FilterSelected(value: $0))
            }
        }
        let libraries = state.visibleLibraries
        if !libraries.isEmpty {
            ProjectSection(icon: "cube", title: String(localized: "Libraries"), subtitle: nil, projects: libraries, model: model)
        }
        let fonts = state.visibleFonts
        if !fonts.isEmpty {
            ProjectSection(
                icon: "textformat",
                title: String(localized: "Fonts and icons"),
                subtitle: state.browsing ? String(localized: "Bundled with the app.") : nil,
                projects: fonts,
                model: model
            )
        }
        if state.isEmpty {
            LicensesEmpty(query: state.query) { model.send(LicensesIntent.ClearSearch.shared) }
        }
    }
}

/// OpenSimmer itself: its version and license, View license and Source code.
private struct AppLicenseCard<Detail: View>: View {
    let app: OpenSourceProject
    @ViewBuilder let detail: () -> Detail
    @Environment(\.openURL) private var openURL

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 16) {
                Image(systemName: "frying.pan.fill")
                    .font(.system(size: 28))
                    .foregroundStyle(OpenSimmerColor.onPrimary)
                    .frame(width: 56, height: 56)
                    .background(OpenSimmerColor.primary, in: RoundedRectangle(cornerRadius: 16))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 0) {
                    Text("OpenSimmer \(app.version ?? "")".trimmingCharacters(in: .whitespaces))
                        .font(OpenSimmerFont.headlineSmall)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .accessibilityAddTraits(.isHeader)
                    Text(app.license?.name ?? "")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            Text("OpenSimmer is open source, and it’s built on the open-source projects below. Thank you to everyone who makes them.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            HStack(spacing: 8) {
                NavigationLink(destination: detail) {
                    Label("View license", systemImage: "doc.text")
                        .font(OpenSimmerFont.labelLarge)
                        .lineLimit(1)
                        .foregroundStyle(OpenSimmerColor.onSecondaryContainer)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .background(OpenSimmerColor.secondaryContainer, in: Capsule())
                        .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                Button {
                    if let url = URL(string: ExportedKotlinPackages.dev.juanrincon.opensimmer.about.domain.OPENSIMMER_REPO_URL) {
                        openURL(url)
                    }
                } label: {
                    HStack(spacing: 8) {
                        Text("Source code").lineLimit(1)
                        Image(systemName: "arrow.up.right").font(.system(size: 13, weight: .semibold))
                    }
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.primary)
                    .frame(maxWidth: .infinity, minHeight: 40)
                    .overlay(Capsule().strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 20)
        .padding(.bottom, 16)
        .background(OpenSimmerColor.primaryContainer.opacity(0.35), in: RoundedRectangle(cornerRadius: 20))
        .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(OpenSimmerColor.primaryContainer, lineWidth: 1))
    }
}

private struct SearchField: View {
    @Binding var query: String
    let total: Int
    let onClear: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .accessibilityHidden(true)
            TextField(String(localized: "Search \(total) projects"), text: $query)
                .font(OpenSimmerFont.bodyLarge)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.search)
                .accessibilityLabel(String(localized: "Search projects"))
            if !query.isEmpty {
                Button(action: onClear) {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 44, height: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(String(localized: "Clear search"))
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, query.isEmpty ? 16 : 4)
        .frame(height: 56)
        .background(OpenSimmerColor.surfaceContainerHigh, in: Capsule())
    }
}

/// All, then each license in use. A row that scrolls on iPhone; wraps on iPad.
private struct LicenseFilters: View {
    let filters: [String]
    let selected: String?
    let wrap: Bool
    let onSelect: (String?) -> Void

    var body: some View {
        if wrap {
            WrapLayout(spacing: 8) { chips }
        } else {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) { chips }
            }
            .scrollClipDisabled()
        }
    }

    @ViewBuilder
    private var chips: some View {
        FilterChipButton(title: String(localized: "All"), isSelected: selected == nil) { select(nil) }
        ForEach(filters, id: \.self) { filter in
            FilterChipButton(title: filter, isSelected: selected == filter) { select(filter) }
        }
    }

    private func select(_ filter: String?) {
        if filter != selected { AppHaptics.tick() }
        onSelect(filter)
    }
}

private struct ProjectSection: View {
    let icon: String
    let title: String
    let subtitle: String?
    let projects: [OpenSourceProject]
    let model: LicensesModel

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 8) {
                    Image(systemName: icon)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(OpenSimmerColor.primary)
                    Text(title)
                        .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Text("\(projects.count)")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant.opacity(0.8))
                }
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isHeader)
                if let subtitle {
                    Text(subtitle)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .padding(.horizontal, 4)
            SettingsCard {
                ForEach(Array(projects.enumerated()), id: \.element.id) { index, project in
                    if index > 0 { RowDivider() }
                    NavigationLink {
                        LicenseDetailView(model: model, id: project.id)
                    } label: {
                        ProjectRow(project: project)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}

private struct ProjectRow: View {
    let project: OpenSourceProject

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 0) {
                Text(project.name)
                    .font(OpenSimmerFont.bodyLarge.weight(.medium))
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                Text(project.byline)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if let license = project.license {
                LicenseTag(short: license.short)
            }
            Image(systemName: "chevron.right")
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(OpenSimmerColor.outline)
        }
        .padding(.leading, 16)
        .padding(.trailing, 14)
        .padding(.vertical, 8)
        .frame(minHeight: 64)
        .contentShape(Rectangle())
    }
}

/// Apache green, MIT blue, OFL amber, anything else neutral. Tuned for light and dark.
struct LicenseTag: View {
    let short: String
    var label: String? = nil
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let (bg, fg) = colors
        Text(label ?? short)
            .font(OpenSimmerFont.labelMedium)
            .foregroundStyle(fg)
            .lineLimit(1)
            .padding(.horizontal, 8)
            .frame(minHeight: 24)
            .background(bg, in: RoundedRectangle(cornerRadius: 6))
    }

    private var colors: (Color, Color) {
        let dark = colorScheme == .dark
        if short.hasPrefix("Apache") {
            return dark ? (Color(hex: 0x243B2D), Color(hex: 0xBFE3CC)) : (Color(hex: 0xEDF3EF), Color(hex: 0x1C3D2A))
        }
        if short == "MIT" {
            return dark ? (Color(hex: 0x22324D), Color(hex: 0xC4D6F5)) : (Color(hex: 0xE7EEFB), Color(hex: 0x1D3D73))
        }
        if short.hasPrefix("OFL") {
            return dark ? (Color(hex: 0x3D3016), Color(hex: 0xF2D9A0)) : (Color(hex: 0xFFF3D6), Color(hex: 0x5C3D00))
        }
        return (OpenSimmerColor.surfaceContainerHighest, OpenSimmerColor.onSurfaceVariant)
    }
}

private struct LicensesEmpty: View {
    let query: String
    let onClear: () -> Void

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 28))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 64, height: 64)
                .background(OpenSimmerColor.surfaceContainerHigh, in: Circle())
                .accessibilityHidden(true)
            Text("No projects match “\(query.trimmingCharacters(in: .whitespaces))”")
                .font(OpenSimmerFont.titleLarge)
                .foregroundStyle(OpenSimmerColor.onSurface)
            Text("Search by project or author name, like Ktor or JetBrains.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Button("Clear search", action: onClear)
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.onSecondaryContainer)
                .padding(.horizontal, 24)
                .frame(minHeight: 40)
                .background(OpenSimmerColor.secondaryContainer, in: Capsule())
                .buttonStyle(.plain)
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.vertical, 32)
    }
}

/// Lays its children out in rows, wrapping to a new row when the next one doesn't fit.
private struct WrapLayout: Layout {
    var spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = rows(width: proposal.width ?? .infinity, subviews: subviews)
        let height = rows.map(\.height).reduce(0, +) + spacing * CGFloat(max(rows.count - 1, 0))
        let width = rows.map(\.width).max() ?? 0
        return CGSize(width: proposal.width ?? width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in rows(width: bounds.width, subviews: subviews) {
            var x = bounds.minX
            for index in row.indices {
                let size = subviews[index].sizeThatFits(.unspecified)
                subviews[index].place(at: CGPoint(x: x, y: y + (row.height - size.height) / 2), proposal: .unspecified)
                x += size.width + spacing
            }
            y += row.height + spacing
        }
    }

    private struct Row {
        var indices: [Int] = []
        var width: CGFloat = 0
        var height: CGFloat = 0
    }

    private func rows(width: CGFloat, subviews: Subviews) -> [Row] {
        var rows: [Row] = [Row()]
        for index in subviews.indices {
            let size = subviews[index].sizeThatFits(.unspecified)
            let needed = rows[rows.count - 1].indices.isEmpty ? size.width : rows[rows.count - 1].width + spacing + size.width
            if needed > width, !rows[rows.count - 1].indices.isEmpty {
                rows.append(Row())
            }
            var row = rows[rows.count - 1]
            row.width = row.indices.isEmpty ? size.width : row.width + spacing + size.width
            row.height = max(row.height, size.height)
            row.indices.append(index)
            rows[rows.count - 1] = row
        }
        return rows
    }
}
