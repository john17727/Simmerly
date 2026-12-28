import SwiftUI
import UniformTypeIdentifiers
import Shared

/// Bridges `ServerBackupsViewModel` into SwiftUI, mirroring server/presentation/ServerBackupsScreen.kt.
///
/// Files go through the temporary folder: a picked .zip is copied there before it's uploaded, and
/// a download lands there before the Save-to-Files picker moves it where the person chooses.
@MainActor
@Observable
final class ServerBackupsModel {
    private let vm: ServerBackupsViewModel
    private(set) var state: ServerBackupsState
    var snackbar: SnackbarMessage?
    /// A finished download waiting for the person to pick where it goes.
    var downloaded: URL?
    /// The copy of a picked .zip being uploaded, removed once the upload ends.
    private var uploadCopy: URL?

    init() {
        vm = OpenSimmerViewModels.shared.serverBackups()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] newState in self?.state = newState },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in self?.handle(effect) }
        )
    }

    func send(_ intent: any ServerBackupsIntent) {
        vm.onEvent(event: intent)
    }

    /// Saves `backup` into the temporary folder; Downloaded then offers to move it into Files.
    func download(_ backup: BackupFile) {
        let url = FileManager.default.temporaryDirectory.appending(path: backup.name)
        try? FileManager.default.removeItem(at: url)
        send(IosBackupFiles.shared.downloadTo(backup: backup, path: url.path(percentEncoded: false)))
    }

    /// Uploads the .zip the person picked in Files.
    func upload(from picked: URL) {
        let scoped = picked.startAccessingSecurityScopedResource()
        defer { if scoped { picked.stopAccessingSecurityScopedResource() } }
        let copy = FileManager.default.temporaryDirectory
            .appending(path: UUID().uuidString)
            .appending(path: picked.lastPathComponent)
        do {
            try FileManager.default.createDirectory(at: copy.deletingLastPathComponent(), withIntermediateDirectories: true)
            try FileManager.default.copyItem(at: picked, to: copy)
        } catch {
            snackbar = SnackbarMessage(text: String(localized: "Couldn’t upload. OpenSimmer couldn’t read that file."))
            return
        }
        uploadCopy = copy
        let size = (try? FileManager.default.attributesOfItem(atPath: copy.path(percentEncoded: false))[.size] as? NSNumber)?.int64Value
        send(IosBackupFiles.shared.uploadPicked(path: copy.path(percentEncoded: false), fileName: picked.lastPathComponent, size: size))
    }

    /// The Save-to-Files picker closed: moved, or cancelled with the copy left behind.
    func moveFinished(_ result: Result<URL, any Error>) {
        if let url = downloaded {
            if case .success(let moved) = result {
                snackbar = SnackbarMessage(text: String(localized: "Saved \(moved.lastPathComponent)"))
            }
            try? FileManager.default.removeItem(at: url)
        }
        downloaded = nil
    }

    private func dropUploadCopy() {
        if let copy = uploadCopy { try? FileManager.default.removeItem(at: copy.deletingLastPathComponent()) }
        uploadCopy = nil
    }

    private func handle(_ effect: any ServerBackupsSideEffect) {
        switch effect.sealedType() {
        case .created(let box):
            let made = box.value.backup
            snackbar = SnackbarMessage(
                text: made?.size.map { String(localized: "Backup created · \(serverSize($0))") } ?? String(localized: "Backup created"),
                actionLabel: made == nil ? nil : String(localized: "Download"),
                action: made.map { backup in { [weak self] in self?.download(backup) } }
            )
        case .uploaded(let box):
            dropUploadCopy()
            snackbar = SnackbarMessage(text: String(localized: "Uploaded \(box.value.fileName)"))
        case .downloaded(let box):
            downloaded = FileManager.default.temporaryDirectory.appending(path: box.value.backup.name)
        case .deleted(let box):
            snackbar = SnackbarMessage(text: String(localized: "Deleted \(box.value.backup.dayText) backup"))
        case .failed(let box):
            let failed = box.value
            let reason = actionErrorText(failed.error)
            let text: String
            switch failed.action {
            case .Create: text = String(localized: "Couldn’t make a backup. \(reason)")
            case .Upload:
                dropUploadCopy()
                text = String(localized: "Couldn’t upload. \(reason)")
            case .Download: text = String(localized: "Couldn’t download. \(reason)")
            case .Delete: text = String(localized: "Couldn’t delete. \(reason)")
            default: text = String(localized: "Couldn’t read backups. \(reason)")
            }
            snackbar = SnackbarMessage(text: text)
        }
    }
}

/// Backups, pushed from Server details or Storage.
struct ServerBackupsRoot: View {
    @State private var model = ServerBackupsModel()
    @State private var picking = false

    var body: some View {
        ServerBackupsView(
            state: model.state,
            onEvent: model.send,
            onDownload: model.download,
            onUpload: { picking = true }
        )
        .snackbar($model.snackbar)
        .fileImporter(isPresented: $picking, allowedContentTypes: [.zip]) { result in
            if case .success(let url) = result { model.upload(from: url) }
        }
        // Cleared by the callbacks, which also tidy away the temporary copy.
        .fileMover(
            isPresented: Binding(get: { model.downloaded != nil }, set: { _ in }),
            file: model.downloaded,
            onCompletion: { model.moveFinished($0) },
            onCancellation: { model.moveFinished(.failure(CancellationError())) }
        )
        .task { await model.activate() }
    }
}
