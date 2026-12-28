import SwiftUI

/// A small icon and line of text in one color, for a status under a field or button: "Passwords
/// match", "Invite sent to …", "Couldn't create the invite".
struct StatusLine: View {
    let icon: String
    let text: String
    let color: Color

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 4) {
            Image(systemName: icon).font(.system(size: 13))
            Text(text).font(OpenSimmerFont.bodySmall)
        }
        .foregroundStyle(color)
    }
}
