import Shared
import SwiftUI

@MainActor
@Observable
final class ImportReportModel {
    private let vm: ImportReportViewModel
    private(set) var state: ImportReportState

    init(reportId: String) {
        vm = SimmerlyViewModels.shared.importReport(reportId: reportId)
        state = vm.stateFlow.value
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.stateFlow) { [weak self] in self?.state = $0 }
    }

    func send(_ intent: any ImportReportIntent) {
        vm.onEvent(event: intent)
    }
}

/// How a list of links went, link by link. Mirrors ImportReportScreen.kt.
struct ImportReportRoot: View {
    @State private var model: ImportReportModel
    let onOpenRecipe: (String) -> Void
    let onOpenPage: (String) -> Void

    init(reportId: String, onOpenRecipe: @escaping (String) -> Void, onOpenPage: @escaping (String) -> Void) {
        _model = State(initialValue: ImportReportModel(reportId: reportId))
        self.onOpenRecipe = onOpenRecipe
        self.onOpenPage = onOpenPage
    }

    var body: some View {
        ImportReportView(state: model.state, onEvent: model.send, onOpenRecipe: onOpenRecipe, onOpenPage: onOpenPage)
            .task { await model.activate() }
    }
}

struct ImportReportView: View {
    let state: ImportReportState
    let onEvent: (any ImportReportIntent) -> Void
    let onOpenRecipe: (String) -> Void
    let onOpenPage: (String) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if let report = state.report {
                    summary(report)
                    ForEach(Array(report.failed.enumerated()), id: \.offset) { _, result in failed(result) }
                    if !report.imported.isEmpty { imported(report) }
                } else if let error = state.error {
                    ImportBanner(
                        icon: "exclamationmark.circle",
                        text: String(localized: "Couldn’t get the results. \(ImportText.shared.error(error: error, way: .Several).localized)"),
                        action: (String(localized: "Try again"), { onEvent(ImportReportIntent.Reload.shared) })
                    )
                } else {
                    ProgressView().frame(maxWidth: .infinity).padding(.top, 48)
                }
            }
            .padding(16)
            .frame(maxWidth: 720)
            .frame(maxWidth: .infinity)
        }
        .background(SimmerlyColor.background)
        .navigationTitle("Import results")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func summary(_ report: ImportReport) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("\(report.imported.count) of \(report.results.count) imported")
                .font(SimmerlyFont.headlineMedium)
                .accessibilityAddTraits(.isHeader)
            if let seconds = report.startedAtSeconds {
                Text(Date(timeIntervalSince1970: seconds).formatted(.dateTime.month().day().hour().minute()))
                    .font(SimmerlyFont.bodyMedium)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
        }
    }

    private func failed(_ result: ImportResult) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Didn’t work").font(SimmerlyFont.bodyMedium.weight(.semibold))
            Text(result.url.map { ImportLinks.shared.display(url: $0) } ?? result.message).font(SimmerlyFont.bodyMedium)
            if let url = result.url {
                let retried = state.retried.contains(url)
                HStack(spacing: 8) {
                    Spacer()
                    Button(retried ? "Trying again" : "Try again") { onEvent(ImportReportIntent.TryAgain(url: url)) }
                        .disabled(retried)
                        .buttonStyle(.borderless)
                    Button("Open the page here") { onOpenPage(url) }
                        .buttonStyle(.bordered)
                        .buttonBorderShape(.capsule)
                }
                .font(SimmerlyFont.labelLarge)
                .frame(minHeight: 44)
            }
        }
        .foregroundStyle(SimmerlyAmber.content)
        .tint(SimmerlyAmber.content)
        .padding(EdgeInsets(top: 12, leading: 16, bottom: result.url == nil ? 12 : 4, trailing: 12))
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(SimmerlyAmber.container, in: RoundedRectangle(cornerRadius: 12))
    }

    private func imported(_ report: ImportReport) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Imported").font(SimmerlyFont.titleLarge).accessibilityAddTraits(.isHeader)
            SettingsCard {
                ForEach(Array(report.imported.enumerated()), id: \.offset) { index, result in
                    if index > 0 { RowDivider() }
                    if let recipe = result.recipe {
                        Button { onOpenRecipe(recipe.id) } label: { row(recipe.name, opens: true) }.buttonStyle(.plain)
                    } else {
                        row(result.name ?? result.message, opens: false)
                    }
                }
            }
        }
    }

    private func row(_ label: String, opens: Bool) -> some View {
        HStack(spacing: 16) {
            Image(systemName: "checkmark.circle.fill").foregroundStyle(SimmerlyColor.tertiary).accessibilityHidden(true)
            Text(label)
                .font(SimmerlyFont.bodyLarge)
                .foregroundStyle(SimmerlyColor.onSurface)
                .frame(maxWidth: .infinity, alignment: .leading)
            if opens {
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                    .accessibilityHidden(true)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .frame(minHeight: 52)
        .contentShape(Rectangle())
    }
}
