import PhotosUI
import Shared
import SwiftUI
import UniformTypeIdentifiers

/// The form for the way in that was picked. Mirrors ImportForms.kt.
struct ImportFormView: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void
    let onClose: () -> Void
    let onOpenRecipe: (String) -> Void
    let onProblem: (String) -> Void
    /// Opens the file picker straight away, once, on the file form.
    @Binding var asksForFile: Bool

    var body: some View {
        Group {
            switch state.way {
            case .Link: LinkForm(state: state, onEvent: onEvent, onOpenRecipe: onOpenRecipe)
            case .Photos: PhotosForm(state: state, onEvent: onEvent, onProblem: onProblem)
            case .Text: TextForm(state: state, onEvent: onEvent)
            case .File: FileForm(state: state, onEvent: onEvent, onProblem: onProblem, asksForFile: $asksForFile)
            case .Several: SeveralForm(state: state, onEvent: onEvent)
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Close", systemImage: "xmark", action: onClose)
            }
        }
    }
}

// MARK: - Link

private struct LinkForm: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void
    let onOpenRecipe: (String) -> Void

    var body: some View {
        Form {
            if state.isOffline {
                Section {
                    ImportBanner(
                        icon: "icloud.slash",
                        text: String(localized: "Simmerly can’t reach your server right now. Save the link and it imports the next time you’re connected."),
                        container: .formCard
                    )
                    .bareFormRow()
                }
            }
            Section {
                HStack {
                    TextField("https://", text: Binding(
                        get: { state.url },
                        set: { onEvent(RecipeImportIntent.UrlChanged(text: $0)) }
                    ))
                    .keyboardType(.URL)
                    .textContentType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.go)
                    // The view model ignores it while there's nothing to import.
                    .onSubmit { onEvent(RecipeImportIntent.ImportClicked.shared) }
                    .accessibilityLabel("Link to the recipe")
                    if state.url.isEmpty {
                        ImportPasteButton { copied in
                            let line = copied.split(whereSeparator: \.isNewline).first.map(String.init) ?? ""
                            onEvent(RecipeImportIntent.UrlChanged(text: ImportLinks.shared.first(text: copied) ?? line))
                        }
                    } else {
                        Button { onEvent(RecipeImportIntent.UrlChanged(text: "")) } label: {
                            Image(systemName: "xmark.circle.fill").foregroundStyle(SimmerlyColor.onSurfaceVariant)
                        }
                        .buttonStyle(.borderless)
                        .accessibilityLabel("Clear link")
                    }
                }
            } header: {
                Text("Link to the recipe")
            } footer: {
                Text("A recipe page, or a cooking video from sites like YouTube or Instagram.")
            }
            if let duplicate = state.duplicate {
                Section { DuplicateCard(recipe: duplicate, onOpen: { onOpenRecipe(duplicate.id) }).bareFormRow() }
            }
            Section("Bring along") {
                ImportSwitchRow("The site’s tags", note: "Any you don’t have yet are created", isOn: state.options.includeTags) {
                    onEvent(RecipeImportIntent.SwitchToggled(switch: .Tags))
                }
                ImportSwitchRow("The site’s categories", isOn: state.options.includeCategories) {
                    onEvent(RecipeImportIntent.SwitchToggled(switch: .Categories))
                }
            }
        }
        .safeAreaBar(edge: .bottom) {
            if state.isOffline {
                ImportFooter(
                    label: String(localized: "Save link for later"),
                    icon: "clock",
                    enabled: state.parsedUrl != nil
                ) { onEvent(RecipeImportIntent.SaveForLaterClicked.shared) }
            } else {
                ImportFooter(
                    label: state.duplicate != nil ? String(localized: "Import a second copy") : String(localized: "Import recipe"),
                    enabled: state.canImport,
                    busy: state.isSending
                ) { onEvent(RecipeImportIntent.ImportClicked.shared) }
            }
        }
        .navigationTitle("Import from a link")
    }
}

private struct DuplicateCard: View {
    let recipe: ExistingRecipe
    let onOpen: () -> Void

    var body: some View {
        VStack(alignment: .trailing, spacing: 12) {
            HStack(spacing: 12) {
                RemoteImage(url: recipe.image, targetSize: CGSize(width: 64, height: 64)) {
                    SimmerlyColor.surfaceContainerHigh
                }
                .frame(width: 64, height: 64)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text("You already have this one").font(SimmerlyFont.bodyMedium.weight(.semibold))
                    Text("\(recipe.name) was imported from the same link on \(day).").font(SimmerlyFont.bodyMedium)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            Button("Open that recipe", action: onOpen)
                .font(SimmerlyFont.labelLarge)
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
        }
        .foregroundStyle(ImportAmber.content)
        .tint(ImportAmber.content)
        .padding(12)
        .background(ImportAmber.container, in: RoundedRectangle(cornerRadius: 12))
    }

    private var day: String {
        let date = Date(timeIntervalSince1970: recipe.addedAtSeconds)
        let thisYear = Calendar.current.isDate(date, equalTo: .now, toGranularity: .year)
        return date.formatted(thisYear ? .dateTime.month().day() : .dateTime.month().day().year())
    }
}

// MARK: - Photos

private struct PhotosForm: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void
    let onProblem: (String) -> Void
    @State private var isChoosing = false
    @State private var isTakingPhoto = false
    @State private var picked: [PhotosPickerItem] = []
    @State private var isReading = false

    var body: some View {
        Form {
            ImportFormStatus(state: state)
            if state.ai.loaded && !state.ai.canReadPhotos {
                Section {
                    ImportBanner(
                        icon: "sparkles",
                        text: String(localized: "Reading photos needs an AI provider that can see them, and your group doesn’t have one yet."),
                        container: .formCard
                    )
                    .bareFormRow()
                }
            }
            Section {
                VStack(spacing: 8) {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 140), spacing: 8)], spacing: 8) {
                        ForEach(Array(state.photos.enumerated()), id: \.element.key) { index, photo in
                            ImportPhotoTile(photo: photo, number: index + 1) {
                                onEvent(RecipeImportIntent.PhotoRemoved(key: photo.key))
                            }
                        }
                    }
                    HStack(spacing: 8) {
                        if UIImagePickerController.isSourceTypeAvailable(.camera) {
                            ImportAddTile(icon: "camera", label: "Take a photo") { isTakingPhoto = true }
                        }
                        ImportAddTile(icon: "photo.on.rectangle", label: "Choose photos", busy: isReading) { isChoosing = true }
                    }
                }
                .bareFormRow(margin: 8)
            } header: {
                Text("Add every page of one recipe. They’re read together, and the first photo becomes the cover.")
                    .font(SimmerlyFont.bodyMedium)
                    .textCase(nil)
            }
            ImportNoteSection(
                state: state,
                placeholder: "Call it Nana’s lemon bars. The smudged line says 1 cup sugar.",
                onEvent: onEvent
            )
            ImportAiSwitches(state: state, onEvent: onEvent)
        }
        .safeAreaBar(edge: .bottom) {
            ImportFooter(
                noteIcon: "sparkles",
                note: state.aiNote,
                label: state.photos.isEmpty
                    ? String(localized: "Add a photo first")
                    : String(localized: "Read \(importCount(state.photos.count, "photo"))"),
                enabled: state.canImport && !isReading,
                busy: state.isSending
            ) { onEvent(RecipeImportIntent.ImportClicked.shared) }
        }
        .navigationTitle("Import from photos")
        .photosPicker(isPresented: $isChoosing, selection: $picked, selectionBehavior: .ordered, matching: .images)
        .onChange(of: picked) { _, items in
            guard !items.isEmpty else { return }
            picked = []
            read(items)
        }
        .fullScreenCover(isPresented: $isTakingPhoto) {
            CameraCapture(onPhoto: { image in
                Task { await add([image]) }
            })
            .ignoresSafeArea()
        }
    }

    private func read(_ items: [PhotosPickerItem]) {
        isReading = true
        Task {
            var images: [UIImage] = []
            for item in items {
                if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                    images.append(image)
                }
            }
            await add(images)
            isReading = false
            if images.count < items.count {
                onProblem(items.count == 1 ? String(localized: "Couldn’t open that photo.") : String(localized: "Some photos couldn’t be opened."))
            }
        }
    }

    /// Re-encoded as JPEG, so HEIC and other formats reach the server as something it accepts.
    private func add(_ images: [UIImage]) async {
        var files: [ImportFile] = []
        for image in images {
            let jpeg = await Task.detached { image.jpegData(compressionQuality: 0.85) }.value
            if let jpeg { files.append(IosImportFiles.shared.from(data: jpeg as NSData, name: "photo.jpg")) }
        }
        if !files.isEmpty { onEvent(RecipeImportIntent.PhotosAdded(files: files)) }
    }
}

private struct ImportPhotoTile: View {
    let photo: ImportPhoto
    let number: Int
    let onRemove: () -> Void
    @State private var image: UIImage?

    var body: some View {
        SimmerlyColor.surfaceContainerHigh
            .frame(height: 150)
            .overlay {
                if let image { Image(uiImage: image).resizable().scaledToFill() }
            }
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .accessibilityElement()
            .accessibilityLabel("Photo \(number)")
            .overlay(alignment: .bottomLeading) {
                Text(number == 1 ? "1 · Cover" : "\(number)")
                    .font(SimmerlyFont.labelMedium)
                    .foregroundStyle(SimmerlyColor.onSurface)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(SimmerlyColor.surface, in: RoundedRectangle(cornerRadius: 8))
                    .padding(8)
                    .accessibilityHidden(true)
            }
            .overlay(alignment: .topTrailing) {
                Button(action: onRemove) {
                    Image(systemName: "xmark")
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(SimmerlyColor.onSurface)
                        .frame(width: 28, height: 28)
                        .background(SimmerlyColor.surface, in: Circle())
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.borderless)
                .accessibilityLabel("Remove photo \(number)")
            }
            .task(id: photo.key) {
                guard image == nil, let full = UIImage(data: photo.file.data as Data) else { return }
                let scale = max(400 / max(full.size.width, 1), 400 / max(full.size.height, 1))
                let size = CGSize(width: full.size.width * scale, height: full.size.height * scale)
                image = scale < 1 ? await full.byPreparingThumbnail(ofSize: size) : full
            }
    }
}

private struct ImportAddTile: View {
    let icon: String
    let label: LocalizedStringKey
    var busy = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if busy {
                    ProgressView()
                } else {
                    Image(systemName: icon).foregroundStyle(SimmerlyColor.onSurfaceVariant).accessibilityHidden(true)
                }
                Text(label).font(SimmerlyFont.labelLarge).foregroundStyle(SimmerlyColor.onSurface)
            }
            .frame(maxWidth: .infinity, minHeight: 72)
            .overlay {
                RoundedRectangle(cornerRadius: 12)
                    .strokeBorder(SimmerlyColor.outline, style: StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.borderless)
        .disabled(busy)
    }
}

// MARK: - Text

private struct TextForm: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void

    var body: some View {
        Form {
            ImportFormStatus(state: state)
            Section {
                TextField(
                    state.ai.enabled ? "Paste a recipe from a message, an email or a web page" : "Paste a page’s HTML or JSON",
                    text: Binding(get: { state.text }, set: { onEvent(RecipeImportIntent.TextChanged(text: $0)) }),
                    axis: .vertical
                )
                .lineLimit(12...16)
                .accessibilityLabel("Recipe text")
            } header: {
                Text("Recipe text")
            } footer: {
                Text(state.ai.enabled
                    ? "Any layout works. Page code (HTML or JSON) works too."
                    : "Paste a page’s HTML or its recipe JSON. Plain text needs AI.")
            }
            ImportAiSwitches(state: state, onEvent: onEvent)
        }
        .safeAreaBar(edge: .bottom) {
            ImportFooter(
                noteIcon: "sparkles",
                note: state.aiNote,
                label: String(localized: "Import recipe"),
                enabled: state.canImport,
                busy: state.isSending
            ) { onEvent(RecipeImportIntent.ImportClicked.shared) }
        }
        .navigationTitle("Import from text")
    }
}

// MARK: - File

private struct FileForm: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void
    let onProblem: (String) -> Void
    @Binding var asksForFile: Bool
    @State private var isPicking = false

    /// Files are held in memory while they're sent, and few servers accept more.
    private nonisolated static let maxBytes = 100_000_000
    private static let withoutAi = ["zip", "html", "htm", "json"]
    private static let withAi = ["pdf", "doc", "docx", "odt", "rtf", "md", "txt"]

    private var types: [UTType] {
        let names = state.ai.enabled || !state.ai.loaded ? Self.withoutAi + Self.withAi : Self.withoutAi
        return names.compactMap { UTType(filenameExtension: $0) }
    }

    var body: some View {
        Form {
            ImportFormStatus(state: state)
            Section {
                Group {
                    if let file = state.file {
                        ImportSourceCard(source: ImportSourceText(file: file), container: .formCard) {
                            Button("Change") { isPicking = true }.font(SimmerlyFont.labelLarge).buttonStyle(.borderless)
                        }
                    } else {
                        ImportAddTile(icon: "doc.badge.plus", label: "Choose a file") { isPicking = true }.padding(8)
                    }
                }
                .bareFormRow()
            }
            if state.needsAi && state.ai.loaded && !state.ai.enabled {
                Section {
                    ImportBanner(
                        icon: "sparkles",
                        text: String(localized: "Reading this kind of file needs an AI provider, and your group doesn’t have one yet."),
                        container: .formCard
                    )
                    .bareFormRow()
                }
            }
            if state.showAiOptions {
                ImportNoteSection(state: state, placeholder: "Only the green curry on page 2", onEvent: onEvent)
            }
            ImportAiSwitches(state: state, onEvent: onEvent)
            Section("What you can use") {
                VStack(alignment: .leading, spacing: 8) {
                    if state.ai.enabled {
                        Text("PDF, Word, OpenDocument, RTF, Markdown, plain text and HTML files. Scanned PDFs work up to 30 pages.")
                        Text("A .zip exported from Mealie imports exactly as it was, without AI.")
                    } else {
                        Text("A .zip exported from Mealie, which imports exactly as it was.")
                        Text("A page you saved as HTML, or its recipe as JSON.")
                    }
                }
                .font(SimmerlyFont.bodyMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
        }
        .safeAreaBar(edge: .bottom) {
            ImportFooter(
                noteIcon: "sparkles",
                note: state.aiNote,
                label: state.file == nil ? String(localized: "Choose a file first") : String(localized: "Import recipe"),
                enabled: state.canImport,
                busy: state.isSending
            ) { onEvent(RecipeImportIntent.ImportClicked.shared) }
        }
        .navigationTitle("Import from a file")
        .fileImporter(isPresented: $isPicking, allowedContentTypes: types) { result in
            if case .success(let url) = result { read(url) }
        }
        .onAppear {
            // Coming here means choosing a file, so the picker opens by itself.
            guard asksForFile else { return }
            asksForFile = false
            if state.file == nil { isPicking = true }
        }
    }

    private func read(_ url: URL) {
        let name = url.lastPathComponent
        Task {
            let result = await Task.detached { () -> Result<Data, FileProblem> in
                let scoped = url.startAccessingSecurityScopedResource()
                defer { if scoped { url.stopAccessingSecurityScopedResource() } }
                let size = (try? url.resourceValues(forKeys: [.fileSizeKey]))?.fileSize ?? 0
                if size > Self.maxBytes { return .failure(.tooBig) }
                guard let data = try? Data(contentsOf: url) else { return .failure(.unreadable) }
                return .success(data)
            }.value
            switch result {
            case .success(let data):
                onEvent(RecipeImportIntent.FilePicked(file: IosImportFiles.shared.from(data: data as NSData, name: name)))
            case .failure(.tooBig):
                onProblem(String(localized: "\(name) is too big to send. The limit is 100 MB."))
            case .failure(.unreadable):
                onProblem(String(localized: "Couldn’t open \(name)."))
            }
        }
    }

    private enum FileProblem: Error { case tooBig, unreadable }
}

// MARK: - Several links

private struct SeveralForm: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void
    @State private var picking: OrganizerPick?

    private enum OrganizerPick: Identifiable {
        case tags, categories
        var id: Self { self }
    }

    var body: some View {
        let links = state.parsedLinks.count
        Form {
            ImportFormStatus(state: state)
            Section("Links, one per line") {
                TextField(
                    "https://",
                    text: Binding(get: { state.links }, set: { onEvent(RecipeImportIntent.LinksChanged(text: $0)) }),
                    axis: .vertical
                )
                .font(SimmerlyFont.bodyMedium)
                .lineLimit(8...12)
                .keyboardType(.URL)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .accessibilityLabel("Links, one per line")
            }
            if !state.duplicates.isEmpty {
                Section {
                    VStack(spacing: 8) {
                        ForEach(state.duplicates, id: \.url) { duplicate in
                            ImportBanner(
                                icon: "doc.on.doc",
                                text: String(localized: "You already have \(duplicate.recipe.name) from one of these links."),
                                container: ImportAmber.container,
                                content: ImportAmber.content,
                                action: (String(localized: "Leave it out"), { onEvent(RecipeImportIntent.LinkRemoved(url: duplicate.url)) })
                            )
                        }
                    }
                    .bareFormRow()
                }
            }
            Section {
                FlowLayout(spacing: 8) {
                    ForEach(state.tags, id: \.id) { tag in
                        chosen(tag) { onEvent(RecipeImportIntent.TagToggled(tag: tag)) }
                    }
                    ForEach(state.categories, id: \.id) { category in
                        chosen(category) { onEvent(RecipeImportIntent.CategoryToggled(category: category)) }
                    }
                    add("Tag") { picking = .tags }.accessibilityLabel("Add tag")
                    add("Category") { picking = .categories }.accessibilityLabel("Add category")
                }
                .font(SimmerlyFont.labelLarge)
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
            } header: {
                Text("Add to all of them")
            } footer: {
                Text("The sites’ own tags aren’t brought along when you import several.")
            }
        }
        .safeAreaBar(edge: .bottom) {
            ImportFooter(
                noteIcon: "checkmark.icloud",
                note: String(localized: "Your server works through the list. You can close Simmerly."),
                label: links == 0 ? String(localized: "Add a link first") : String(localized: "Import \(importCount(links, "link"))"),
                enabled: state.canImport,
                busy: state.isSending
            ) { onEvent(RecipeImportIntent.ImportClicked.shared) }
        }
        .navigationTitle("Import several links")
        .sheet(item: $picking) { pick in
            switch pick {
            case .tags:
                ImportOrganizerPicker(title: "Tags", prompt: "Search tags", options: state.tagOptions, chosen: state.tags) {
                    onEvent(RecipeImportIntent.TagToggled(tag: $0))
                }
            case .categories:
                ImportOrganizerPicker(title: "Categories", prompt: "Search categories", options: state.categoryOptions, chosen: state.categories) {
                    onEvent(RecipeImportIntent.CategoryToggled(category: $0))
                }
            }
        }
    }

    private func add(_ label: LocalizedStringKey, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            // Not a Label, which forms reduce to its icon.
            HStack(spacing: 6) {
                Image(systemName: "plus").font(.system(size: 12, weight: .bold))
                Text(label)
            }
            .fixedSize()
        }
    }

    private func chosen(_ organizer: Organizer, onRemove: @escaping () -> Void) -> some View {
        Button(action: onRemove) {
            HStack(spacing: 6) {
                Text(organizer.name)
                Image(systemName: "xmark").font(.system(size: 11, weight: .bold))
            }
        }
        .accessibilityLabel("Remove \(organizer.name)")
        .tint(SimmerlyColor.secondary)
    }
}

/// Tags or categories to put on every recipe in a list of links.
private struct ImportOrganizerPicker: View {
    let title: LocalizedStringKey
    let prompt: LocalizedStringKey
    let options: [Organizer]
    let chosen: [Organizer]
    let onToggle: (Organizer) -> Void
    @State private var query = ""
    @Environment(\.dismiss) private var dismiss

    private var shown: [Organizer] {
        let text = query.trimmingCharacters(in: .whitespaces)
        return text.isEmpty ? options : options.filter { $0.name.localizedCaseInsensitiveContains(text) }
    }

    var body: some View {
        NavigationStack {
            List(shown, id: \.id) { option in
                let isChosen = chosen.contains { $0.id == option.id }
                Button { onToggle(option) } label: {
                    HStack {
                        Text(option.name).foregroundStyle(SimmerlyColor.onSurface)
                        Spacer()
                        if isChosen { Image(systemName: "checkmark").foregroundStyle(SimmerlyColor.primary) }
                    }
                }
                .accessibilityAddTraits(isChosen ? .isSelected : [])
            }
            .overlay {
                if shown.isEmpty {
                    Text(options.isEmpty ? "There are none on your server yet." : "Nothing matches.")
                        .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                }
            }
            .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(prompt))
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", systemImage: "checkmark") { dismiss() }
                }
            }
        }
    }
}

// MARK: - Parts

/// Why the last try failed, or why nothing can be sent now. The link form has its own versions.
private struct ImportFormStatus: View {
    let state: RecipeImportState

    var body: some View {
        if state.isOffline {
            Section {
                ImportBanner(
                    icon: "icloud.slash",
                    text: String(localized: "Simmerly can’t reach your server right now. You can import this once you’re connected."),
                    container: .formCard
                )
                .bareFormRow()
            }
        }
        if let error = state.error {
            Section {
                ImportBanner(
                    icon: "exclamationmark.circle",
                    text: ImportText.shared.error(error: error, way: state.way),
                    container: SimmerlyColor.errorContainer,
                    content: SimmerlyColor.onErrorContainer
                )
                .bareFormRow()
            }
        }
    }
}

private struct ImportNoteSection: View {
    let state: RecipeImportState
    let placeholder: LocalizedStringKey
    let onEvent: (any RecipeImportIntent) -> Void

    var body: some View {
        Section("Anything to add? (optional)") {
            TextField(
                placeholder,
                text: Binding(get: { state.note }, set: { onEvent(RecipeImportIntent.NoteChanged(text: $0)) }),
                axis: .vertical
            )
            .lineLimit(2...6)
            .accessibilityLabel("Anything to add? (optional)")
        }
    }
}

/// The switches that only matter when AI reads the recipe.
private struct ImportAiSwitches: View {
    let state: RecipeImportState
    let onEvent: (any RecipeImportIntent) -> Void

    var body: some View {
        if state.showAiOptions {
            Section {
                ImportSwitchRow("Translate to \(state.language)", isOn: state.options.translate) {
                    onEvent(RecipeImportIntent.SwitchToggled(switch: .Translate))
                }
                ImportSwitchRow(
                    "Create new tags and categories",
                    note: "Off, it only uses ones you already have",
                    isOn: state.options.createOrganizers
                ) { onEvent(RecipeImportIntent.SwitchToggled(switch: .CreateOrganizers)) }
            }
        }
    }
}

private struct ImportSwitchRow: View {
    let label: LocalizedStringKey
    let note: LocalizedStringKey?
    let isOn: Bool
    let onToggle: () -> Void

    init(_ label: LocalizedStringKey, note: LocalizedStringKey? = nil, isOn: Bool, onToggle: @escaping () -> Void) {
        self.label = label
        self.note = note
        self.isOn = isOn
        self.onToggle = onToggle
    }

    var body: some View {
        Toggle(isOn: Binding(get: { isOn }, set: { if $0 != isOn { onToggle() } }).toggleHaptic()) {
            VStack(alignment: .leading, spacing: 2) {
                Text(label).font(SimmerlyFont.bodyLarge)
                if let note { Text(note).font(SimmerlyFont.bodySmall).foregroundStyle(SimmerlyColor.onSurfaceVariant) }
            }
        }
    }
}

private extension RecipeImportState {
    /// Says who reads it: what is sent leaves the server for the AI provider.
    var aiNote: String? {
        guard showAiOptions else { return nil }
        if let name = way == .Photos ? ai.photoProvider : ai.provider {
            return String(localized: "Read by \(name), the AI provider your group set up.")
        }
        return String(localized: "Read by the AI provider your group set up.")
    }
}
