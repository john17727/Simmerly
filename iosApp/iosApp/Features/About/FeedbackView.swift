import SwiftUI
import Shared

/// Send feedback: what it's about, the message, optional app and device details with a preview,
/// then Copy and Open GitHub issue. Mirrors `FeedbackBody` and `FeedbackButtons` in
/// profile/presentation/SendFeedbackScreen.kt.
struct FeedbackView: View {
    let state: FeedbackState
    let details: FeedbackDetails
    /// True in the iPhone sheet: the buttons stay at the bottom while the form scrolls.
    let pinnedButtons: Bool
    let onEvent: (FeedbackIntent) -> Void
    let onCopy: () -> Void
    let onSend: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                form
                if !pinnedButtons {
                    RowDivider()
                    FeedbackButtons(enabled: state.canSend, pane: true, onCopy: onCopy, onSend: onSend)
                }
            }
            .padding(.horizontal, pinnedButtons ? 16 : 24)
            .padding(.top, 8)
            .padding(.bottom, pinnedButtons ? 24 : 32)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom) {
            if pinnedButtons {
                VStack(spacing: 0) {
                    RowDivider()
                    FeedbackButtons(enabled: state.canSend, pane: false, onCopy: onCopy, onSend: onSend)
                        .padding(.horizontal, 16)
                        .padding(.top, 12)
                        .padding(.bottom, 8)
                }
                .background(OpenSimmerColor.background)
            }
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Send feedback")
        .navigationBarTitleDisplayMode(pinnedButtons ? .inline : .large)
    }

    @ViewBuilder
    private var form: some View {
        Text("OpenSimmer is built by one developer, who reads every message. Bugs, ideas and small annoyances are all welcome.")
            .font(OpenSimmerFont.bodyMedium)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .padding(.horizontal, 4)

        VStack(alignment: .leading, spacing: 8) {
            Text("What’s it about?")
                .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 4)
            Picker(
                "What’s it about?",
                selection: Binding(
                    get: { state.kind },
                    set: { onEvent(FeedbackIntent.KindSelected(kind: $0)) }
                ).tickOnChange()
            ) {
                ForEach([FeedbackKind.Problem, .Idea, .Other], id: \.self) { kind in
                    Text(kind.label).tag(kind)
                }
            }
            .pickerStyle(.segmented)
            .labelsHidden()
            .frame(maxWidth: pinnedButtons ? .infinity : 480)
        }

        MessageField(
            kind: state.kind,
            text: Binding(get: { state.text }, set: { onEvent(FeedbackIntent.TextChanged(value: $0)) })
        )

        SettingsCard {
            SwitchRow(
                icon: UIDevice.current.userInterfaceIdiom == .pad ? "ipad" : "iphone",
                title: String(localized: "Include app and device details"),
                subtitle: String(localized: "Helps track down problems faster"),
                isOn: Binding(get: { state.includeDetails }, set: { onEvent(FeedbackIntent.DetailsToggled(on: $0)) })
            )
            if state.includeDetails {
                RowDivider()
                DetailsPreview(details: details, open: state.previewOpen) {
                    onEvent(FeedbackIntent.PreviewToggled.shared)
                }
            }
        }
        .animation(.snappy, value: state.includeDetails)
        .animation(.snappy, value: state.previewOpen)
    }
}

/// The message, with its label on the border and a hint under it, both following the kind.
private struct MessageField: View {
    let kind: FeedbackKind
    @Binding var text: String
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            TextField(kind.placeholder, text: $text, axis: .vertical)
                .font(OpenSimmerFont.bodyLarge)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .lineLimit(6...12)
                .focused($focused)
                .padding(.horizontal, 16)
                .padding(.vertical, 16)
                .frame(minHeight: 176, alignment: .topLeading)
                .contentShape(Rectangle())
                .onTapGesture { focused = true }
                .overlay(
                    RoundedRectangle(cornerRadius: 4)
                        .strokeBorder(focused ? OpenSimmerColor.primary : OpenSimmerColor.outline, lineWidth: focused ? 2 : 1)
                )
                .overlay(alignment: .topLeading) {
                    Text(kind.fieldLabel)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(focused ? OpenSimmerColor.primary : OpenSimmerColor.onSurfaceVariant)
                        .padding(.horizontal, 4)
                        .background(OpenSimmerColor.background)
                        .padding(.leading, 12)
                        .offset(y: -8)
                }
            Text(kind.help)
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 16)
        }
        .padding(.top, 8)
    }
}

/// "See what's included", opening the exact text the report adds.
private struct DetailsPreview: View {
    let details: FeedbackDetails
    let open: Bool
    let onToggle: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button(action: onToggle) {
                HStack {
                    Text("See what’s included")
                        .font(OpenSimmerFont.bodyMedium.weight(.medium))
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Image(systemName: open ? "chevron.up" : "chevron.down")
                        .font(.system(size: 14, weight: .semibold))
                }
                .foregroundStyle(OpenSimmerColor.primary)
                .padding(.leading, 56)
                .padding(.trailing, 16)
                .frame(minHeight: 48)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityValue(open ? String(localized: "Expanded") : String(localized: "Collapsed"))
            if open {
                VStack(alignment: .leading, spacing: 8) {
                    Text(ExportedKotlinPackages.dev.juanrincon.opensimmer.about.domain.format(details))
                        .font(.system(.caption, design: .monospaced))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .textSelection(.enabled)
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(OpenSimmerColor.surface, in: RoundedRectangle(cornerRadius: 8))
                        .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
                    Text("Never your server address, account or recipes.")
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.leading, 56)
                .padding(.trailing, 16)
                .padding(.bottom, 16)
                .transition(.opacity)
            }
        }
    }
}

/// Copy and Open GitHub issue, with the note about GitHub accounts. The iPad pane right-aligns them.
private struct FeedbackButtons: View {
    let enabled: Bool
    let pane: Bool
    let onCopy: () -> Void
    let onSend: () -> Void

    var body: some View {
        VStack(alignment: pane ? .trailing : .center, spacing: 8) {
            HStack(spacing: 8) {
                if pane { Spacer(minLength: 0) }
                Button(action: onCopy) {
                    Label("Copy", systemImage: "doc.on.doc")
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(OpenSimmerColor.primary)
                        .padding(.horizontal, 20)
                        .frame(height: 48)
                        .overlay(Capsule().strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
                        .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .opacity(enabled ? 1 : 0.45)
                Button(action: onSend) {
                    HStack(spacing: 8) {
                        Text("Open GitHub issue")
                        Image(systemName: "arrow.up.right")
                    }
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(enabled ? OpenSimmerColor.onPrimary : OpenSimmerColor.onSurface.opacity(0.38))
                    .padding(.horizontal, 24)
                    .frame(maxWidth: pane ? nil : .infinity)
                    .frame(height: 48)
                    .background(enabled ? OpenSimmerColor.primary : OpenSimmerColor.onSurface.opacity(0.1), in: Capsule())
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityHint(String(localized: "Opens GitHub in your browser"))
            }
            .disabled(!enabled)
            Text("Issues are public and need a GitHub account. No account? Copy your message instead.")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .multilineTextAlignment(pane ? .trailing : .center)
                .frame(maxWidth: .infinity, alignment: pane ? .trailing : .center)
        }
    }
}

extension FeedbackKind {
    var label: String {
        switch self {
        case .Problem: return String(localized: "Problem")
        case .Idea: return String(localized: "Idea")
        default: return String(localized: "Other")
        }
    }

    var fieldLabel: String {
        switch self {
        case .Problem: return String(localized: "What happened?")
        case .Idea: return String(localized: "What would help?")
        default: return String(localized: "Your message")
        }
    }

    var placeholder: String {
        switch self {
        case .Problem: return String(localized: "What you did, what you expected, and what happened instead")
        case .Idea: return String(localized: "What you’d like OpenSimmer to do, and when you’d use it")
        default: return String(localized: "Anything on your mind")
        }
    }

    var help: String {
        switch self {
        case .Problem: return String(localized: "Steps to make it happen again help the most.")
        case .Idea: return String(localized: "Say what you were trying to get done, not only the feature.")
        default: return String(localized: "Praise counts too.")
        }
    }
}
