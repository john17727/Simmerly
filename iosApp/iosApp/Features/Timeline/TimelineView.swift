import SwiftUI
import Shared

/// The recipe's timeline: last made, type filters, sort, and the entries on a rail. Mirrors
/// timeline/presentation/TimelineScreen.kt; wide screens keep a single centered column.
struct TimelineView: View {
    let state: TimelineState
    let onEvent: (TimelineIntent) -> Void
    let onEdit: (String) -> Void
    let onRefresh: () async -> Void

    var body: some View {
        Group {
            if state.isLoading {
                ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
            } else if state.hasError {
                ContentUnavailableView {
                    EmptyStateLabel("Couldn't load the timeline", systemImage: "exclamationmark.triangle")
                } description: {
                    Text(String(localized: "timeline_load_failed"))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                } actions: {
                    Button("Try again") { onEvent(TimelineIntent.Refresh.shared) }
                }
            } else {
                content
            }
        }
        .background(OpenSimmerColor.background)
        .navigationTitle("Timeline")
        .navigationSubtitle(state.recipeName)
        .navigationBarTitleDisplayMode(.inline)
        .confirmationDialog(
            "Delete this entry?",
            isPresented: Binding(
                get: { state.pendingDeleteId != nil },
                set: { if !$0 { onEvent(TimelineIntent.DeleteDismissed.shared) } }
            ),
            titleVisibility: .visible
        ) {
            Button("Delete entry", role: .destructive) {
                onEvent(TimelineIntent.DeleteConfirmed.shared)
            }
        } message: {
            Text("This can't be undone.")
        }
    }

    private var content: some View {
        let events = state.visibleEvents
        return ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                if let lastMade = state.lastMade {
                    lastMadeCard(lastMade)
                }
                filters
                sortRow(count: events.count)
                if events.isEmpty {
                    Text("No events match these filters. Turn a type back on to see more.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 24)
                        .padding(.horizontal, 16)
                } else {
                    VStack(spacing: 0) {
                        ForEach(Array(events.enumerated()), id: \.element.id) { index, event in
                            TimelineRow(
                                event: event,
                                isLast: index == events.count - 1,
                                onEdit: { onEdit(event.id) },
                                onDelete: { onEvent(TimelineIntent.DeleteClicked(eventId: event.id)) }
                            )
                            .onAppear {
                                if event.id == events.last?.id { onEvent(TimelineIntent.LoadMore.shared) }
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 8)
                }
                if state.isLoadingMore {
                    ProgressView().frame(maxWidth: .infinity).padding(.vertical, 8)
                }
            }
            .padding(.bottom, 24)
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
        }
        .refreshable { await onRefresh() }
    }

    private func lastMadeCard(_ lastMade: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text("Last made")
                .font(OpenSimmerFont.labelMedium)
                .tracking(0.5)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Text(lastMade).font(OpenSimmerFont.titleMedium)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        .padding(.horizontal, 16)
        .padding(.top, 4)
    }

    private var filters: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach([TimelineEventType.Comment, .Info, .System], id: \.self) { type in
                    let selected = state.visibleTypeSet.contains(type)
                    Button {
                        AppHaptics.toggle(!selected)
                        onEvent(TimelineIntent.ToggleType(type: type))
                    } label: {
                        HStack(spacing: 8) {
                            if selected {
                                Image(systemName: "checkmark").font(.system(size: 14, weight: .semibold))
                            }
                            Text(type.title)
                        }
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(selected ? OpenSimmerColor.onPrimaryContainer : OpenSimmerColor.onSurfaceVariant)
                        .padding(.leading, selected ? 8 : 16)
                        .padding(.trailing, 16)
                        .frame(height: 32)
                        .background(selected ? OpenSimmerColor.primaryContainer : Color.clear, in: RoundedRectangle(cornerRadius: 8))
                        .overlay(
                            RoundedRectangle(cornerRadius: 8)
                                .strokeBorder(OpenSimmerColor.outline, lineWidth: selected ? 0 : 1)
                        )
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(selected ? .isSelected : [])
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 8)
        }
    }

    private func sortRow(count: Int) -> some View {
        HStack {
            Text(count == 1 ? "1 event" : "\(count) events")
                .font(OpenSimmerFont.labelMedium)
                .tracking(0.5)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Spacer()
            Button {
                onEvent(TimelineIntent.ToggleSort.shared)
            } label: {
                Label(
                    state.newestFirst ? "Newest first" : "Oldest first",
                    systemImage: state.newestFirst ? "arrow.down" : "arrow.up"
                )
                .font(OpenSimmerFont.labelLarge)
                .foregroundStyle(OpenSimmerColor.primary)
                .padding(.horizontal, 12)
                .frame(height: 40)
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 8)
        .padding(.vertical, 4)
    }
}

extension TimelineEventType {
    var title: String {
        switch self {
        case .Info: return String(localized: "Info")
        case .Comment: return String(localized: "Comment")
        case .System: return String(localized: "System")
        }
    }

    var symbol: String {
        switch self {
        case .Info: return "info.circle"
        case .Comment: return "fork.knife"
        case .System: return "gearshape"
        }
    }

    @MainActor var dotBackground: Color {
        switch self {
        case .Info: return OpenSimmerColor.tertiaryContainer
        case .Comment: return OpenSimmerColor.primaryContainer
        case .System: return OpenSimmerColor.surfaceContainer
        }
    }

    @MainActor var dotForeground: Color {
        switch self {
        case .Info: return OpenSimmerColor.onTertiaryContainer
        case .Comment: return OpenSimmerColor.onPrimaryContainer
        case .System: return OpenSimmerColor.onSurfaceVariant
        }
    }
}

/// A type's dot, shared with the edit screen's header.
struct TimelineTypeDot: View {
    let type: TimelineEventType

    var body: some View {
        Image(systemName: type.symbol)
            .font(.system(size: 15, weight: .medium))
            .foregroundStyle(type.dotForeground)
            .frame(width: 32, height: 32)
            .background(type.dotBackground, in: Circle())
            .accessibilityHidden(true)
    }
}

private struct TimelineRow: View {
    let event: TimelineEventUi
    let isLast: Bool
    let onEdit: () -> Void
    let onDelete: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            VStack(spacing: 0) {
                TimelineTypeDot(type: event.type)
                Rectangle()
                    .fill(isLast ? Color.clear : OpenSimmerColor.outlineVariant)
                    .frame(width: 2)
                    .padding(.vertical, 4)
                    .frame(maxHeight: .infinity)
            }
            if event.type == .System {
                compact
            } else {
                card
            }
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private var compact: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(event.subject)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Text(event.date)
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity, minHeight: 32, alignment: .topLeading)
        .padding(.top, 6)
        .padding(.bottom, 16)
    }

    private var card: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Text(event.authorInitials)
                    .font(.custom("DM Serif Display", size: 13))
                    .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
                    .frame(width: 32, height: 32)
                    .background(OpenSimmerColor.primaryContainer, in: Circle())
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 0) {
                    Text(event.subject).font(OpenSimmerFont.titleSmall)
                    Text(event.date)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if event.canEdit {
                    Menu {
                        Button("Edit", systemImage: "pencil", action: onEdit)
                        Button("Delete", systemImage: "trash", role: .destructive, action: onDelete)
                    } label: {
                        Image(systemName: "ellipsis")
                            .rotationEffect(.degrees(90))
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .frame(width: 40, height: 40)
                    }
                    .padding(.vertical, -4)
                    .padding(.trailing, -8)
                    .accessibilityLabel("Event options")
                }
            }
            if let image = event.image {
                RemoteImage(url: image, targetSize: CGSize(width: 300, height: 180)) {
                    OpenSimmerColor.surfaceContainer
                }
                .frame(height: 180)
                .frame(maxWidth: .infinity)
                .clipShape(RoundedRectangle(cornerRadius: 8))
            }
            if let message = event.message, !message.isEmpty {
                Text(message)
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        .padding(.bottom, 16)
    }
}
