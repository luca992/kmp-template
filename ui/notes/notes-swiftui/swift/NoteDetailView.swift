import KotlinModules
import SwiftUI

struct NoteDetailView: View {
    let onDeleted: () -> Void
    @StateObject private var screen: ScreenModel<NoteDetailViewModel, any NoteDetailUiState>

    init(noteId: String, onDeleted: @escaping () -> Void) {
        self.onDeleted = onDeleted
        _screen = StateObject(wrappedValue: ScreenModel { $0.noteDetail(noteId: noteId) })
    }

    var body: some View {
        NoteDetailContent(
            state: screen.state,
            onEdit: { title, body in screen.viewModel.edit(title: title, body: body) },
            onDelete: { screen.viewModel.delete(onDeleted: onDeleted) }
        )
        .task { await screen.observe() }
    }
}

/// Edits local text seeded once from the first `Editing` state; later states are this editor's own saves.
struct NoteDetailContent: View {
    let state: any NoteDetailUiState
    let onEdit: (_ title: String, _ body: String) -> Void
    let onDelete: () -> Void
    @State private var title = ""
    @State private var noteBody = ""
    @State private var seeded = false

    private var editing: NoteDetailUiStateEditing? { state as? NoteDetailUiStateEditing }

    var body: some View {
        Group {
            if editing != nil {
                VStack(alignment: .leading, spacing: 12) {
                    TextField("Title", text: $title).font(.title2.bold())
                    TextEditor(text: $noteBody).scrollContentBackground(.hidden)
                }
                .padding(.horizontal)
            } else if state is NoteDetailUiStateMissing {
                ContentUnavailableView("This note no longer exists", systemImage: "trash")
            }
        }
        .toolbar {
            if editing != nil {
                Button("Delete", systemImage: "trash", role: .destructive, action: onDelete)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .onChange(of: editing != nil, initial: true) {
            guard let editing, !seeded else { return }
            title = editing.title
            noteBody = editing.body
            seeded = true
        }
        .onChange(of: title) {
            title = title.limited(to: Int(NoteLimits.shared.MAX_TITLE_LENGTH))
            saveIfEdited()
        }
        .onChange(of: noteBody) {
            noteBody = noteBody.limited(to: Int(NoteLimits.shared.MAX_BODY_LENGTH))
            saveIfEdited()
        }
    }

    private func saveIfEdited() {
        guard seeded, let editing, editing.title != title || editing.body != noteBody else { return }
        onEdit(title, noteBody)
    }
}

private extension String {
    /// The longest prefix at most `limit` UTF-16 code units long, which is how Kotlin measures a string's length.
    func limited(to limit: Int) -> String {
        guard utf16.count > limit else { return self }
        var length = 0
        return String(prefix { character in
            length += character.utf16.count
            return length <= limit
        })
    }
}

#Preview("Editing") {
    NavigationStack {
        NoteDetailContent(
            state: NoteDetailUiStateEditing(title: "Groceries", body: "Milk\nEggs\nBread"),
            onEdit: { _, _ in },
            onDelete: {}
        )
    }
}

#Preview("Loading") {
    NavigationStack {
        NoteDetailContent(state: NoteDetailUiStateLoading.shared, onEdit: { _, _ in }, onDelete: {})
    }
}

#Preview("Missing") {
    NavigationStack {
        NoteDetailContent(state: NoteDetailUiStateMissing.shared, onEdit: { _, _ in }, onDelete: {})
    }
}
