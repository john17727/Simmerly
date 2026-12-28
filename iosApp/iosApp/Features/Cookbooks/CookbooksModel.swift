import Shared
import SwiftUI

/// Bridges `CookbooksViewModel`: the shelf on Recipes and All cookbooks share one, owned by the
/// Recipes tab. It also shows "Deleted …" with Undo for a cookbook deleted from its own screen,
/// which has gone by then (DeletedCookbookSnackbar in AllCookbooksScreen.kt).
@MainActor
@Observable
final class CookbooksModel {
    let vm: CookbooksViewModel
    private(set) var state: CookbooksState
    var snackbar: SnackbarMessage?
    /// Deleted cookbooks still waiting on their Undo; the server hears once the time is up.
    private var pendingDeletes: Set<String> = []

    init() {
        vm = OpenSimmerViewModels.shared.cookbooks()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] in self?.state = $0 },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in
                guard let self else { return }
                let text: String
                switch effect.sealedType() {
                case .orderSaved: text = String(localized: "Order saved.")
                case .orderSaveFailed: text = String(localized: "Couldn’t save the order. Check your connection and try again.")
                case .deleteFailed: text = String(localized: "Couldn’t delete the cookbook. It’s back in your list.")
                }
                snackbar = SnackbarMessage(text: text)
            }
        )
    }

    func send(_ intent: CookbooksIntent) {
        vm.onEvent(event: intent)
    }

    /// The cookbook is already hidden; Undo brings it back, and otherwise the server is told when
    /// the message's time is up, whether or not another message replaced it.
    func showDeleted(id: String, name: String) {
        pendingDeletes.insert(id)
        snackbar = SnackbarMessage(
            text: String(localized: "Deleted “\(name)”."),
            actionLabel: String(localized: "Undo"),
            action: { [weak self] in
                guard let self, pendingDeletes.remove(id) != nil else { return }
                send(CookbooksIntent.OnUndoDelete(id: id))
            }
        )
        Task { [weak self] in
            try? await Task.sleep(for: .seconds(6.5))
            guard let self, pendingDeletes.remove(id) != nil else { return }
            send(CookbooksIntent.OnCommitDelete(id: id))
        }
    }
}

// MARK: - Covers and rows (CookbookComponents.kt)

/// A cookbook's cover: its first four recipes' photos in a 2×2 mosaic. A cell whose photo won't
/// load shows a plate; a cookbook with no recipes shows a book.
struct CookbookCover: View {
    let cookbook: Cookbook
    var gap: CGFloat = 2
    var showPublic = false

    var body: some View {
        ZStack(alignment: .topTrailing) {
            OpenSimmerColor.surfaceContainerHigh
            if cookbook.coverImages.isEmpty {
                Image(systemName: "book.closed")
                    .font(.system(size: 28))
                    .foregroundStyle(OpenSimmerColor.outline)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                let cells: [String?] = Array(cookbook.coverImages.prefix(4)).map { Optional($0) }
                    + Array(repeating: nil, count: max(0, 4 - cookbook.coverImages.count))
                Grid(horizontalSpacing: gap, verticalSpacing: gap) {
                    GridRow { cell(cells[0]); cell(cells[1]) }
                    GridRow { cell(cells[2]); cell(cells[3]) }
                }
            }
            if showPublic && cookbook.public {
                Image(systemName: "globe")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(width: 24, height: 24)
                    .background(.black.opacity(0.72), in: Circle())
                    .padding(6)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .accessibilityHidden(true)
    }

    @ViewBuilder private func cell(_ image: String?) -> some View {
        if let image {
            // The cell takes its size from the grid; the photo fills it and is cut to it.
            Color.clear
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .overlay {
                    RemoteImage(url: image) {
                        ZStack {
                            OpenSimmerColor.primaryContainer
                            Image(systemName: "fork.knife").foregroundStyle(OpenSimmerColor.primary)
                        }
                    }
                    .aspectRatio(contentMode: .fill)
                }
                .clipped()
        } else {
            OpenSimmerColor.surfaceContainerLow.frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }
}

/// "Cookbooks" with See all, over a row of covers. The caller hides it when there are none.
struct CookbookShelf: View {
    let cookbooks: [Cookbook]
    let onOpen: (Cookbook) -> Void
    let onSeeAll: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text("Cookbooks")
                    .font(OpenSimmerFont.titleMedium)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button(action: onSeeAll) {
                    HStack(spacing: 2) {
                        Text("See all")
                        Image(systemName: "chevron.right").font(.system(size: 12, weight: .semibold))
                    }
                }
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.primary)
            }
            .padding(.horizontal, 16)
            .frame(minHeight: 40)
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(spacing: 12) {
                    ForEach(cookbooks, id: \.id) { cookbook in
                        Button { onOpen(cookbook) } label: { ShelfCard(cookbook: cookbook) }
                            .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
            }
        }
        .padding(.bottom, 16)
    }
}

private struct ShelfCard: View {
    let cookbook: Cookbook

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            CookbookCover(cookbook: cookbook, showPublic: true)
                .frame(width: 140, height: 104)
            VStack(alignment: .leading, spacing: 2) {
                Text(cookbook.name)
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                Text(CookbookText.shared.meta(cookbook: cookbook, withHousehold: !cookbook.isMine).localized)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .lineLimit(1)
            }
            .padding(.horizontal, 2)
        }
        .frame(width: 140, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
        .accessibilityAddTraits(.isButton)
    }

    private var accessibilityText: String {
        [
            cookbook.name,
            CookbookText.shared.recipeCount(count: cookbook.total).localized,
            cookbook.isMine ? "" : String(localized: "from \(cookbook.householdName)"),
        ].filter { !$0.isEmpty }.joined(separator: ", ")
    }
}

/// A row on All cookbooks: small cover, name, count, and Public.
struct CookbookRow: View {
    let cookbook: Cookbook

    var body: some View {
        HStack(spacing: 16) {
            CookbookCover(cookbook: cookbook, gap: 1)
                .frame(width: 56, height: 56)
            VStack(alignment: .leading, spacing: 2) {
                Text(cookbook.name)
                    .font(OpenSimmerFont.bodyLarge)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                    .lineLimit(1)
                HStack(spacing: 6) {
                    Text(CookbookText.shared.meta(cookbook: cookbook, withHousehold: !cookbook.isMine).localized)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    if cookbook.public {
                        HStack(spacing: 4) {
                            Image(systemName: "globe")
                            Text("Public")
                        }
                        .foregroundStyle(OpenSimmerColor.tertiary)
                    }
                }
                .font(OpenSimmerFont.bodyMedium)
            }
        }
        .padding(.vertical, 4)
    }
}
