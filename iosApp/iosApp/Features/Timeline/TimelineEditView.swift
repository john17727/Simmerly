import SwiftUI
import PhotosUI
import Shared

/// Edits one entry's subject, message and photo. Mirrors the mobile TimelineEdit design: close and
/// Save in the header, floating-label fields, a photo section and Delete entry at the bottom.
/// Leaving without saving discards the changes. (No "Take photo": camera capture is Android-only.)
struct TimelineEditView: View {
    let state: TimelineEditState
    let onEvent: (TimelineEditIntent) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var photoItem: PhotosPickerItem?
    @State private var pickedPreview: UIImage?

    var body: some View {
        Group {
            if !state.isLoaded {
                ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                form
            }
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Edit entry")
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(true)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button { dismiss() } label: { Image(systemName: "xmark") }
                    .accessibilityLabel("Close without saving")
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("Save") { onEvent(TimelineEditIntent.Save.shared) }
                    .disabled(!state.canSave)
                    .tint(OpenSimmerColor.primary)
            }
        }
        .confirmationDialog(
            "Delete this entry?",
            isPresented: Binding(
                get: { state.showDeleteConfirm },
                set: { if !$0 { onEvent(TimelineEditIntent.DeleteDismissed.shared) } }
            ),
            titleVisibility: .visible
        ) {
            Button("Delete entry", role: .destructive) {
                onEvent(TimelineEditIntent.DeleteConfirmed.shared)
            }
        } message: {
            Text("This can't be undone.")
        }
        .onChange(of: photoItem) { _, item in
            guard let item else { return }
            Task { await loadPhoto(item) }
        }
    }

    private var form: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                HStack(spacing: 12) {
                    TimelineTypeDot(type: state.type)
                    VStack(alignment: .leading, spacing: 0) {
                        Text("\(state.type.title) · \(state.date)").font(OpenSimmerFont.titleSmall)
                        Text(state.recipeName)
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .lineLimit(1)
                    }
                }

                LabeledOutline(label: "Subject") {
                    TextField(
                        "",
                        text: Binding(
                            get: { state.subject },
                            set: { onEvent(TimelineEditIntent.SubjectChanged(text: $0)) }
                        )
                    )
                    .font(OpenSimmerFont.bodyLarge)
                    .padding(.horizontal, 16)
                    .frame(height: 56)
                }

                LabeledOutline(label: "Message") {
                    ZStack(alignment: .topLeading) {
                        TextEditor(
                            text: Binding(
                                get: { state.message },
                                set: { onEvent(TimelineEditIntent.MessageChanged(text: $0)) }
                            )
                        )
                        .font(OpenSimmerFont.bodyLarge)
                        .scrollContentBackground(.hidden)
                        .padding(.horizontal, 11)
                        .padding(.vertical, 8)
                        if state.message.isEmpty {
                            Text("What happened this time?")
                                .font(OpenSimmerFont.bodyLarge)
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant.opacity(0.7))
                                .padding(16)
                                .allowsHitTesting(false)
                        }
                    }
                    .frame(height: 136)
                }

                photoSection

                VStack(alignment: .leading, spacing: 0) {
                    Divider().overlay(OpenSimmerColor.outlineVariant)
                    Button(role: .destructive) {
                        onEvent(TimelineEditIntent.DeleteClicked.shared)
                    } label: {
                        Label("Delete entry", systemImage: "trash")
                            .font(OpenSimmerFont.labelLarge)
                            .foregroundStyle(OpenSimmerColor.error)
                            .padding(.horizontal, 12)
                            .frame(height: 48)
                    }
                    .padding(.top, 8)
                    .disabled(state.isDeleting || state.isSaving)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 32)
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
        }
        .disabled(state.isSaving)
    }

    private var photoSection: some View {
        // Read here: PhotosPicker's label closure is Sendable, and the surface follows Pure black.
        let surface = OpenSimmerColor.surface
        return VStack(alignment: .leading, spacing: 8) {
            Text("Photo")
                .font(OpenSimmerFont.labelMedium)
                .tracking(0.5)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            if state.hasPhoto {
                VStack(alignment: .leading, spacing: 12) {
                    photoPreview
                        .frame(height: 220)
                        .frame(maxWidth: .infinity)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                    HStack(spacing: 8) {
                        PhotosPicker(selection: $photoItem, matching: .images) {
                            Label("Replace", systemImage: "photo.on.rectangle")
                                .font(OpenSimmerFont.labelLarge)
                                .foregroundStyle(OpenSimmerColor.onSurface)
                                .padding(.horizontal, 16)
                                .frame(height: 40)
                                .overlay(Capsule().strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
                        }
                        Button {
                            photoItem = nil
                            pickedPreview = nil
                            onEvent(TimelineEditIntent.RemovePhoto.shared)
                        } label: {
                            Label("Remove photo", systemImage: "trash")
                                .font(OpenSimmerFont.labelLarge)
                                .foregroundStyle(OpenSimmerColor.error)
                                .padding(.horizontal, 12)
                                .frame(height: 40)
                        }
                    }
                }
            } else {
                VStack(spacing: 12) {
                    Image(systemName: "photo.badge.plus")
                        .font(.system(size: 32))
                        .foregroundStyle(OpenSimmerColor.outline)
                    Text("Add a photo of how it turned out.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    PhotosPicker(selection: $photoItem, matching: .images) {
                        Label("Choose from gallery", systemImage: "photo.on.rectangle")
                            .font(OpenSimmerFont.labelLarge)
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .frame(maxWidth: .infinity)
                            .frame(height: 48)
                            .background(surface, in: Capsule())
                            .overlay(Capsule().strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 24)
                .frame(maxWidth: .infinity)
                .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .strokeBorder(OpenSimmerColor.outline, style: StrokeStyle(lineWidth: 1.5, dash: [6, 4]))
                )
            }
        }
    }

    @ViewBuilder
    private var photoPreview: some View {
        if let picked = pickedPreview, state.pickedImage != nil {
            Image(uiImage: picked).resizable().scaledToFill()
        } else if let existing = state.existingImage {
            RemoteImage(url: existing, targetSize: CGSize(width: 358, height: 220)) {
                OpenSimmerColor.surfaceContainer
            }
        }
    }

    /// Re-encodes as JPEG so HEIC and other library formats always upload as something Mealie accepts.
    private func loadPhoto(_ item: PhotosPickerItem) async {
        guard let data = try? await item.loadTransferable(type: Data.self),
              let image = UIImage(data: data),
              let jpeg = image.jpegData(compressionQuality: 0.85)
        else { return }
        pickedPreview = image
        onEvent(TimelineEditIntent.PhotoPicked(image: IosPickedImage.shared.from(data: jpeg as NSData, extension: "jpg")))
    }
}

/// Outlined field with its label sitting on the top border, as in the design's text fields.
private struct LabeledOutline<Content: View>: View {
    let label: LocalizedStringKey
    @ViewBuilder let content: Content

    var body: some View {
        content
            .overlay(
                RoundedRectangle(cornerRadius: 4).strokeBorder(OpenSimmerColor.outline, lineWidth: 1)
            )
            .overlay(alignment: .topLeading) {
                Text(label)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
                    .background(OpenSimmerColor.background)
                    .padding(.leading, 12)
                    .offset(y: -8)
            }
            .padding(.top, 8)
    }
}
