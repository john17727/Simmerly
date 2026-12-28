import SwiftUI
import Shared

struct RecipeCommentsView: View {
    let state: RecipeCommentsState
    @Binding var commentText: String
    let onSend: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0) {
                    ForEach(state.comments, id: \.id) { comment in
                        CommentRow(comment: comment)
                            .padding(.vertical, 12)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 16)
            }
            .defaultScrollAnchor(.bottom)

            HStack(spacing: 8) {
                TextField("Join the conversation", text: $commentText, axis: .vertical)
                    .textFieldStyle(.roundedBorder)
                    .lineLimit(1...4)
                Button(action: onSend) {
                    Image(systemName: "paperplane.fill")
                        .foregroundStyle(OpenSimmerColor.primary)
                }
                .disabled(!state.canSend)
            }
            .padding(16)
        }
        .navigationTitle("Comments")
        .navigationBarTitleDisplayMode(.inline)
        .background(OpenSimmerColor.background)
    }
}

private struct CommentRow: View {
    let comment: CommentUi

    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            RemoteImage(
                url: comment.image,
                targetSize: CGSize(width: 24, height: 24)
            ) {
                Image(systemName: "person.circle.fill")
                    .resizable()
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .frame(width: 24, height: 24)
            .clipShape(RoundedRectangle(cornerRadius: 8))

            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 8) {
                    Text(comment.author)
                        .font(OpenSimmerFont.bodyLarge)
                    Text(comment.date.localized)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                Text(comment.text)
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
