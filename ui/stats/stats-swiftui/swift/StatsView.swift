import KotlinModules
import SwiftUI

struct StatsView: View {
    @StateObject private var screen = ScreenModel { $0.stats() }

    var body: some View {
        NavigationStack {
            StatsContent(state: screen.state)
        }
        .task { await screen.observe() }
    }
}

struct StatsContent: View {
    let state: StatsUiState

    var body: some View {
        HStack(spacing: 12) {
            StatTile(label: "Notes", value: state.noteCount)
            StatTile(label: "Words", value: state.wordCount)
        }
        .padding()
        .frame(maxHeight: .infinity, alignment: .top)
        .navigationTitle("Stats")
    }
}

private struct StatTile: View {
    let label: String
    let value: Int32

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(value, format: .number).font(.title.bold())
            Text(label).font(.subheadline).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding()
        .background(.background.secondary, in: .rect(cornerRadius: 12))
    }
}

#Preview {
    NavigationStack {
        StatsContent(state: StatsUiState(noteCount: 12, wordCount: 348))
    }
}
