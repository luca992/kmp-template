import KotlinModules
import SwiftUI

struct NotesListView: View {
    @Binding var path: [String]
    @StateObject private var screen = ScreenModel { $0.notes() }

    var body: some View {
        NotesListContent(
            state: screen.state,
            onCreateNote: { screen.viewModel.createNote { noteId in path.append(noteId) } }
        )
        .task { await screen.observe() }
    }
}

struct NotesListContent: View {
    let state: NotesUiState
    let onCreateNote: () -> Void

    var body: some View {
        List(state.notes, id: \.id) { note in
            NavigationLink(value: note.id) {
                HStack(alignment: .firstTextBaseline) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(note.title).font(.headline).lineLimit(1)
                        if !note.preview.isEmpty {
                            Text(note.preview).font(.subheadline).foregroundStyle(.secondary).lineLimit(1)
                        }
                    }
                    if let syncLabel = note.syncLabel {
                        Spacer()
                        Text(syncLabel).font(.caption).foregroundStyle(Color.warning)
                    }
                }
            }
        }
        .overlay {
            if state.notes.isEmpty {
                ContentUnavailableView("No notes yet", systemImage: "note.text")
            }
        }
        .safeAreaInset(edge: .top) {
            SyncStatusLine(sync: state.sync)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal)
                .padding(.vertical, 6)
                .background(.bar)
        }
        .safeAreaInset(edge: .bottom) {
            if let message = state.noteLimitMessage {
                Text(message).font(.footnote).foregroundStyle(.secondary).padding()
            }
        }
        .navigationTitle(state.appName)
        .toolbar {
            if state.noteLimitMessage == nil {
                Button("New", systemImage: "square.and.pencil", action: onCreateNote)
            }
        }
    }
}

/// Whether the server is reachable and the notes are in step with it.
struct SyncStatusLine: View {
    let sync: SyncIndicator

    var body: some View {
        HStack(spacing: 6) {
            Circle().fill(dotColor).frame(width: 8, height: 8).accessibilityHidden(true)
            Text(sync.label).font(.footnote).foregroundStyle(.secondary)
        }
        .onChange(of: sync.label) { AccessibilityNotification.Announcement(sync.label).post() }
    }

    private var dotColor: Color {
        switch sync.state {
        case .synced: .positive
        case .waiting: .warning
        default: .secondary
        }
    }
}

#Preview("Notes") {
    NavigationStack {
        NotesListContent(
            state: NotesUiState(
                appName: "Notes",
                notes: [
                    NoteSummary(id: "1", title: "Groceries", preview: "Milk, eggs, bread", syncLabel: nil),
                    NoteSummary(id: "2", title: "Untitled", preview: "", syncLabel: nil),
                ],
                sync: SyncIndicator(label: "Synced", state: .synced),
                noteLimitMessage: nil
            ),
            onCreateNote: {}
        )
    }
}

#Preview("At the limit") {
    NavigationStack {
        NotesListContent(
            state: NotesUiState(
                appName: "Notes",
                notes: [NoteSummary(id: "1", title: "Groceries", preview: "Milk, eggs, bread", syncLabel: nil)],
                sync: SyncIndicator(label: "Synced", state: .synced),
                noteLimitMessage: "You have 1000 notes, the most allowed. Delete one to add another."
            ),
            onCreateNote: {}
        )
    }
}

#Preview("Offline") {
    NavigationStack {
        NotesListContent(
            state: NotesUiState(
                appName: "Notes",
                notes: [
                    NoteSummary(id: "1", title: "Groceries", preview: "Milk, eggs, bread", syncLabel: "Not synced"),
                    NoteSummary(id: "2", title: "Ideas", preview: "A notes app", syncLabel: nil),
                ],
                sync: SyncIndicator(label: "Offline · 1 note not synced", state: .offline),
                noteLimitMessage: nil
            ),
            onCreateNote: {}
        )
    }
}

#Preview("Empty") {
    NavigationStack {
        NotesListContent(
            state: NotesUiState(
                appName: "Notes",
                notes: [],
                sync: SyncIndicator(label: "Connecting…", state: .waiting),
                noteLimitMessage: nil
            ),
            onCreateNote: {}
        )
    }
}
