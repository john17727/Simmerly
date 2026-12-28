import SwiftUI
import Shared

/// Bridges `AmountsViewModel` into SwiftUI, mirroring profile/presentation/AmountsScreen.kt.
@MainActor
@Observable
final class AmountsModel {
    private let vm: AmountsViewModel
    private(set) var format: AmountFormat

    init() {
        vm = OpenSimmerViewModels.shared.amounts()
        format = vm.format.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.format) { [weak self] newFormat in self?.format = newFormat }
    }

    func selectNumbers(_ style: NumberStyle) { vm.onNumberStyleSelected(value: style) }
    func selectUnits(_ style: UnitStyle) { vm.onUnitStyleSelected(value: style) }
    func setRoundWhenScaled(_ value: Bool) { vm.onRoundWhenScaledChanged(value: value) }
}

struct AmountsRoot: View {
    @State private var model = AmountsModel()

    var body: some View {
        AmountsView(model: model)
            .task { await model.activate() }
    }
}
