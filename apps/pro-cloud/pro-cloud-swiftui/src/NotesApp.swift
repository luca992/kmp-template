import SwiftUI

@main
struct NotesApp: App {
    var body: some Scene {
        WindowGroup {
            TabView {
                Tab("Notes", systemImage: "note.text") { NotesStack() }
                Tab("Stats", systemImage: "chart.bar") { StatsView() }
            }
        }
    }
}
