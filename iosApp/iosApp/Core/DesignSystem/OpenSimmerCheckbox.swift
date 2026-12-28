import SwiftUI

/// The rounded-square checkbox used by checkable rows: cook mode's mise en place and shopping list
/// items. Purely visual — the row around it owns the tap and the accessibility trait.
struct OpenSimmerCheckbox: View {
    let checked: Bool

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 4)
                .fill(checked ? OpenSimmerColor.primary : Color.clear)
            RoundedRectangle(cornerRadius: 4)
                .strokeBorder(checked ? Color.clear : OpenSimmerColor.outline, lineWidth: 2)
            if checked {
                Image(systemName: "checkmark")
                    .font(.system(size: 12, weight: .bold))
                    .foregroundStyle(OpenSimmerColor.onPrimary)
            }
        }
        .frame(width: 22, height: 22)
        .accessibilityHidden(true)
    }
}

#Preview {
    HStack(spacing: 16) {
        OpenSimmerCheckbox(checked: false)
        OpenSimmerCheckbox(checked: true)
    }
    .padding()
}
