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
                VStack(alignment: .leading, spacing: 4) {
                    Text(note.title).font(.headline).lineLimit(1)
                    if !note.preview.isEmpty {
                        Text(note.preview).font(.subheadline).foregroundStyle(.secondary).lineLimit(1)
                    }
                }
            }
        }
        .overlay {
            if state.notes.isEmpty {
                ContentUnavailableView("No notes yet", systemImage: "note.text")
            }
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

#Preview("Notes") {
    NavigationStack {
        NotesListContent(
            state: NotesUiState(
                appName: "Notes",
                notes: [
                    NoteSummary(id: "1", title: "Groceries", preview: "Milk, eggs, bread"),
                    NoteSummary(id: "2", title: "Untitled", preview: ""),
                ],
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
                notes: [NoteSummary(id: "1", title: "Groceries", preview: "Milk, eggs, bread")],
                noteLimitMessage: "You have 1000 notes, the most allowed. Delete one to add another."
            ),
            onCreateNote: {}
        )
    }
}

#Preview("Empty") {
    NavigationStack {
        NotesListContent(state: NotesUiState(appName: "Notes", notes: [], noteLimitMessage: nil), onCreateNote: {})
    }
}
