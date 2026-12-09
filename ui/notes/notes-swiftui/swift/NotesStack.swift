import KotlinModules
import SwiftUI

/// The notes list and the notes it opens, in one navigation stack.
struct NotesStack: View {
    @State private var path: [String] = []

    var body: some View {
        NavigationStack(path: $path) {
            NotesListView(path: $path)
                .navigationDestination(for: String.self) { noteId in
                    NoteDetailView(noteId: noteId, onDeleted: { path.removeLast() })
                }
        }
    }
}
