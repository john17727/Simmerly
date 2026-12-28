import PhotosUI
import Shared
import SwiftUI
import UniformTypeIdentifiers

/// The recipe photo, or a box to add one, with a menu of ways to change it. A picture dragged from
/// another app can be dropped on it too.
struct EditPhotoBlock: View {
    let state: RecipeEditState
    let pickedPhoto: UIImage?
    let onEvent: (RecipeEditIntent) -> Void
    let onPhoto: @MainActor (UIImage) -> Void

    @State private var choosing = false
    @State private var photoItem: PhotosPickerItem?
    @State private var takingPhoto = false
    @State private var enteringAddress = false
    @State private var address = ""
    @State private var dropTargeted = false

    var body: some View {
        Group {
            if state.hasPhoto {
                Color.clear
                    .frame(height: 200)
                    .frame(maxWidth: .infinity)
                    .overlay { photo }
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                    .accessibilityElement()
                    .accessibilityLabel("Recipe photo")
                    .overlay(alignment: .bottomTrailing) {
                        menu {
                            Label("Change photo", systemImage: "camera")
                                .font(OpenSimmerFont.labelLarge)
                                .foregroundStyle(OpenSimmerColor.onSecondaryContainer)
                                .padding(.horizontal, 16)
                                .frame(height: 40)
                                .background(OpenSimmerColor.secondaryContainer, in: Capsule())
                        }
                        .padding(12)
                    }
            } else {
                menu {
                    VStack(spacing: 8) {
                        Image(systemName: "photo.badge.plus")
                            .font(.system(size: 24))
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        Text("Add a photo")
                            .font(OpenSimmerFont.labelLarge)
                            .foregroundStyle(OpenSimmerColor.onSurface)
                    }
                    .frame(height: 140)
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                    .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(OpenSimmerColor.outline, lineWidth: 1.5))
                }
            }
        }
        .overlay {
            if dropTargeted {
                RoundedRectangle(cornerRadius: 16).strokeBorder(OpenSimmerColor.primary, lineWidth: 3)
            }
        }
        .onDrop(of: [.image], isTargeted: $dropTargeted, perform: drop)
        .photosPicker(isPresented: $choosing, selection: $photoItem, matching: .images)
        .onChange(of: photoItem) { _, item in
            guard let item else { return }
            Task {
                defer { photoItem = nil }
                if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                    onPhoto(image)
                }
            }
        }
        .fullScreenCover(isPresented: $takingPhoto) {
            CameraCapture(onPhoto: onPhoto).ignoresSafeArea()
        }
        .alert("Picture from the web", isPresented: $enteringAddress) {
            TextField("Picture or page address", text: $address)
                .keyboardType(.URL)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
            Button("Cancel", role: .cancel) {}
            Button("Get photo") { onEvent(RecipeEditIntent.PhotoUrlChosen(url: address)) }
        } message: {
            Text("Paste a picture link, or the recipe page and your server finds its main photo.")
        }
    }

    private func menu<Content: View>(@ViewBuilder label: () -> Content) -> some View {
        Menu {
            Section("The new photo uploads when you save.") {
                if UIImagePickerController.isSourceTypeAvailable(.camera) {
                    Button("Take a photo", systemImage: "camera") { takingPhoto = true }
                }
                Button("Choose from your photos", systemImage: "photo.on.rectangle") { choosing = true }
                Button("Use a picture from the web", systemImage: "link") {
                    address = ""
                    enteringAddress = true
                }
            }
            if state.hasPhoto {
                Button("Remove photo", systemImage: "trash", role: .destructive) {
                    onEvent(RecipeEditIntent.PhotoRemoved.shared)
                }
            }
        } label: {
            label()
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private var photo: some View {
        if let path = state.photoFilePath {
            // A draft picked up from before has only the stored copy.
            if let image = pickedPhoto ?? UIImage(contentsOfFile: path) {
                Image(uiImage: image).resizable().scaledToFill()
            } else {
                OpenSimmerColor.surfaceContainerHigh
            }
        } else if let url = state.photoWebAddress {
            GeometryReader { geometry in
                RemoteImage(url: url, targetSize: geometry.size) {
                    // Also what a page address shows: the server finds its picture on Save.
                    ZStack {
                        OpenSimmerColor.surfaceContainerHigh
                        Image(systemName: "photo").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
            }
        }
    }

    private func drop(_ providers: [NSItemProvider]) -> Bool {
        guard let provider = providers.first else { return false }
        let onPhoto = onPhoto
        _ = provider.loadDataRepresentation(for: .image) { @Sendable data, _ in
            guard let data else { return }
            Task { @MainActor in
                if let image = UIImage(data: data) { onPhoto(image) }
            }
        }
        return true
    }
}

/// The system camera. SwiftUI has no camera view of its own.
struct CameraCapture: UIViewControllerRepresentable {
    let onPhoto: @MainActor (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ picker: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(onPhoto: onPhoto, dismiss: { dismiss() })
    }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        private let onPhoto: @MainActor (UIImage) -> Void
        private let dismiss: () -> Void

        init(onPhoto: @escaping @MainActor (UIImage) -> Void, dismiss: @escaping () -> Void) {
            self.onPhoto = onPhoto
            self.dismiss = dismiss
        }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            if let image = info[.originalImage] as? UIImage { onPhoto(image) }
            dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { dismiss() }
    }
}
