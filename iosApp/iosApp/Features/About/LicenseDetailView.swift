import SwiftUI
import Shared

/// One project's license: author, version (or what a font is used for), license tags, project
/// page, then the bundled license text or a "not included" card. Mirrors `LicenseDetailBody` in
/// profile/presentation/LicensesScreen.kt.
struct LicenseDetailView: View {
    let model: LicensesModel
    let id: String
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.openURL) private var openURL

    var body: some View {
        let project = model.state.project(id: id)
        ScrollView {
            if let project {
                content(project: project, text: model.state.textOf(project: project))
                    .padding(.horizontal, horizontalSizeClass == .regular ? 24 : 16)
                    .padding(.top, 8)
                    .padding(.bottom, 32)
            }
        }
        .background(OpenSimmerColor.background)
        .navigationTitle(project?.name ?? "")
        .navigationBarTitleDisplayMode(.large)
    }

    private func content(project: OpenSourceProject, text: String?) -> some View {
        VStack(alignment: .leading, spacing: 20) {
            SettingsCard {
                let facts = facts(of: project)
                ForEach(Array(facts.enumerated()), id: \.offset) { index, fact in
                    if index > 0 { RowDivider() }
                    FactRow(label: fact.label) {
                        Text(fact.value)
                            .font(OpenSimmerFont.bodyMedium.weight(.medium))
                            .foregroundStyle(OpenSimmerColor.onSurface)
                    }
                }
                if !facts.isEmpty { RowDivider() }
                FactRow(label: String(localized: "License")) {
                    HStack(spacing: 6) {
                        ForEach(project.licenses, id: \.short) { license in
                            LicenseTag(short: license.short, label: license.name)
                        }
                    }
                }
                if let site = project.website {
                    RowDivider()
                    ProjectPageRow(site: site) { open(site) }
                }
            }
            if let text {
                VStack(alignment: .leading, spacing: 8) {
                    Text("License text")
                        .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                        .accessibilityAddTraits(.isHeader)
                    Text(text)
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .textSelection(.enabled)
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
                }
            } else {
                MissingLicenseText(onOpen: project.website.map { site in { open(site) } })
            }
        }
    }

    private func facts(of project: OpenSourceProject) -> [(label: String, value: String)] {
        var facts: [(label: String, value: String)] = []
        if !project.author.isEmpty { facts.append((String(localized: "Author"), project.author)) }
        if project.kind == .Font {
            if let usedFor = project.usedFor?.localized { facts.append((String(localized: "Used for"), usedFor)) }
        } else if let version = project.version {
            facts.append((String(localized: "Version"), version))
        }
        return facts
    }

    private func open(_ site: String) {
        if let url = URL(string: site) { openURL(url) }
    }
}

private struct FactRow<Value: View>: View {
    let label: String
    @ViewBuilder let value: Value

    var body: some View {
        HStack(spacing: 16) {
            Text(label)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 72, alignment: .leading)
            value.frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(minHeight: 52)
        .accessibilityElement(children: .combine)
    }
}

private struct ProjectPageRow: View {
    let site: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 16) {
                Image(systemName: "globe")
                    .font(.system(size: 18))
                    .foregroundStyle(OpenSimmerColor.primary)
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 0) {
                    Text("Project page")
                        .font(OpenSimmerFont.bodyMedium.weight(.medium))
                        .foregroundStyle(OpenSimmerColor.primary)
                    Text(Self.display(site))
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .lineLimit(1)
                        .truncationMode(.middle)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "arrow.up.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.outline)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .frame(minHeight: 56)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    /// "github.com/ktorio/ktor": no scheme, no trailing slash.
    private static func display(_ site: String) -> String {
        var text = site
        for prefix in ["https://", "http://"] where text.hasPrefix(prefix) { text.removeFirst(prefix.count) }
        if text.hasSuffix("/") { text.removeLast() }
        return text
    }
}

private struct MissingLicenseText: View {
    let onOpen: (() -> Void)?

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "doc.text.magnifyingglass")
                .font(.system(size: 24))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 56, height: 56)
                .background(OpenSimmerColor.surfaceContainerHigh, in: Circle())
                .accessibilityHidden(true)
            Text("License text not included")
                .font(OpenSimmerFont.titleLarge)
                .foregroundStyle(OpenSimmerColor.onSurface)
            Text("This project didn’t publish its license text with the library, so it isn’t in the app. Its project page has the full license.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            if let onOpen {
                Button(action: onOpen) {
                    HStack(spacing: 8) {
                        Text("Open project page")
                        Image(systemName: "arrow.up.right").font(.system(size: 13, weight: .semibold))
                    }
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.onSecondaryContainer)
                    .padding(.horizontal, 24)
                    .frame(minHeight: 40)
                    .background(OpenSimmerColor.secondaryContainer, in: Capsule())
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.vertical, 24)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }
}
