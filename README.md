# KMP Template

A Kotlin Multiplatform app template built with the [Kotlin Toolchain](https://kotlin-toolchain.org/) (no Gradle).
One codebase ships several **variants** of a notes app through three frontends over the same Kotlin domain, data
and ViewModels: Compose Multiplatform on Android, iOS, desktop and web, a **pure SwiftUI** iOS app, and an **HTML**
web app (Kotlin/Wasm rendering real DOM elements).

**Try it live:** [luca992.github.io/kmp-template](https://luca992.github.io/kmp-template/) links every variant's web
apps, built and deployed from `main` by the Pages workflow.

| | |
| --- | --- |
| Build | Kotlin Toolchain 0.14.1 (`./kotlin`), Kotlin 2.5.0 |
| UI | Compose Multiplatform 1.13.0 with [composeunstyled](https://composeunstyled.com) 2.10.2 (no Material); SwiftUI; Compose HTML on Kotlin/Wasm (early access 0.0.2+dev8) |
| Navigation | Navigation 3 (1.2.0), ViewModels scoped to each entry |
| DI | [Metro](https://zacsweers.github.io/metro/) 1.6.1, compile-time, as a Kotlin compiler plugin |
| State | AndroidX ViewModel 2.11.0 with `StateFlow`, shared by every frontend |
| Database | SQLite through [SQLDelight](https://sqldelight.github.io/sqldelight/) 2.4.1, on every platform including web |

## Layout

```
core/domain             models, repository interfaces and use cases
core/data/              implementations of the domain interfaces, contributed to the graph with Metro
  db/sqldelight-db        the SQLite database through SQLDelight: schema, migrations, each platform's driver
  repository/notes/       the notes repository's implementations
    notes-repository-sqldelight  SqlDelightNoteRepository and its sync
  api/notes/              the notes server's API: its contract and the modules that implement it
    notes-api               the notes server contract: NotesApi, its records, the rules a server applies
    notes-api-fake          a NotesApi held in memory: always online, no network
core/presentation/      ViewModels and UI state, rendered by every frontend
  common-presentation     the ViewModel factory
  notes-presentation      the notes feature's ViewModels
  stats-presentation      the stats feature's ViewModel
ui/                     the frontends
  common/                 each frontend's common module
    compose                 Compose: composeunstyled design system, app shell, AppFeature plug-in point
    html                    HTML: Compose HTML components, app shell, HtmlFeature plug-in point
    swiftui                 SwiftUI: Kotlin bridge (src/) and common SwiftUI views (swift/)
  notes/                  the notes feature, the first tab: notes-compose|html|swiftui
  stats/                  an optional feature: stats-compose|html|swiftui
apps/std/               the standard variant
  std-shell               the Compose graph and AppConfig
  std-android|ios|desktop|web   Compose entry points
  std-html                the HTML app
  std-swiftui             the SwiftUI app
apps/pro/               the std apps plus the stats feature
templates/              settings shared by module.yaml files (Kotlin, Compose, Compose HTML, Metro, Android,
                        serialization, iOS SQLite linking)
tools/sqldelight/       local toolchain plugin that generates the SQLDelight database code
```

## How variants work

Each variant app declares a Metro `@DependencyGraph(AppScope::class)`: `<variant>-shell` for the Compose apps, and
`<variant>-html` and `<variant>-swiftui` for theirs. Every screen belongs to a feature, notes included. A feature's
screen module contributes its tab to `AppScope` (an `AppFeature` or `HtmlFeature`), so a variant gets the feature in
a frontend simply by depending on that module; the common frontend modules never reference features, and open on
the tab with the lowest `order`. A SwiftUI app shows a feature's views from its app scene, and its
Xcode project includes the feature's `swift/` folder. The Compose platform modules are a few lines each and call
`runDesktopApp`, `runWebApp`, `composeViewController` or `setContent` with the variant.

## How the database works

The schema and queries are SQL in `core/data/sqldelight`. SQLDelight has no official Kotlin Toolchain support yet
([sqldelight#6390](https://github.com/sqldelight/sqldelight/issues/6390)), so `tools/sqldelight` runs its code
generator as a local plugin, the same way its Gradle plugin does. The generated API is suspending, and each platform
opens its own driver:

| Platform | Driver | Database file |
| --- | --- | --- |
| Android | `AndroidSqliteDriver` | the app's databases directory |
| iOS | `NativeSqliteDriver` (system SQLite) | `Library/Application Support/databases` |
| Desktop | `JdbcSqliteDriver` | the OS application data folder, under the app's id |
| Web | `WebWorkerDriver` + the official SQLite wasm build | the browser's origin private file system |

On web the database persists across reloads. Each app keeps its own storage pool, so apps served from one origin
never contend; when an app opens in a second tab, the newer tab takes its database over and the older tab stops
saving.

## How sync works

Notes are saved on the device first, so creating, editing and deleting work offline. Each of those goes through a use
case (`EditNoteUseCase` and its siblings) that saves locally, then asks `NoteSync` to sync. `BackgroundNoteSync`
sends the notes the server has not seen and pulls the changes it has, on request and every 30 seconds, retrying with
a doubling delay while the server is unreachable. The most recently updated version of a note wins.

A variant chooses its server by depending on a `NotesApi` implementation. `core/data/api/notes/notes-api-fake` keeps the
server's notes in memory, so it is always online and never touches the network; std and pro use it.

## How the HTML apps work

`ui/common/html` builds pages of real DOM elements with Compose HTML on Kotlin/Wasm. Each `HtmlPage` obtains its
ViewModel with `metroViewModel()` or `assistedMetroViewModel()` and collects its state, as the Compose navigation
entries do, and passes state and callbacks to a screen composable. Pages are addressed by the URL fragment
(`#/notes/42`), each page gets its own ViewModel store, and `ui/common/html/web/app.css` styles every app.

Compose HTML supports Wasm only in a JetBrains early access build, published to its
[development repository](https://packages.jetbrains.team/maven/p/cmp/dev) rather than Maven Central;
`templates/compose-html.module-template.yaml` adds that repository and applies the Compose compiler without Compose
UI, so the HTML apps do not ship Skia.

## How the SwiftUI apps use Kotlin

`ScreenViewModels` gives each SwiftUI screen its own ViewModel store and returns each ViewModel with its state as a
`ViewModelState`, a generic class so the state stays typed in Swift. `ScreenModel` (Swift) mirrors that state into
`@Published` while the view's `.task` runs, so the collection stops when the view disappears; releasing a screen
clears its ViewModels, as leaving a Compose navigation entry does.

Each SwiftUI screen splits into a view that owns its `ScreenModel` and a `…Content` view that takes state and
callbacks, so Xcode previews render without Kotlin ViewModels. Common views live in `ui/common/swiftui/swift` and
each feature's in `ui/<name>/<name>-swiftui/swift`; each SwiftUI app's Xcode project includes the folders it needs.

## Previews

Every Compose component and screen has `@Preview`s at the end of its file. IntelliJ IDEA renders previews of shared
code with the [Kotlin Multiplatform plugin](https://plugins.jetbrains.com/plugin/14936-kotlin-multiplatform);
Android Studio renders them too. SwiftUI previews render in Xcode.

## Running

```sh
./kotlin run -m std-desktop                       # desktop (add --compose-hot-reload while editing UI)
./kotlin run -m pro-android                       # Android device or emulator
./kotlin run -m std-ios -p iosSimulatorArm64      # iOS simulator, Compose (also: pro-ios)
./kotlin run -m pro-swiftui -p iosSimulatorArm64  # iOS simulator, SwiftUI (also: std-swiftui)
./kotlin run -m pro-web                           # web, Compose (Kotlin/Wasm canvas)
./kotlin run -m pro-html                          # web, HTML (Kotlin/Wasm DOM)
./kotlin test -p jvm                              # tests
scripts/build-web-site.sh                         # every web app, release build, into build/site
python3 -m http.server -d build/site              # serve build/site at localhost:8000
```

Every push to `main` builds the web apps with `scripts/build-web-site.sh` and deploys them to GitHub Pages
(`.github/workflows/pages.yml`). CI (`.github/workflows/build.yml`) builds every app module it finds under `apps/`.

Each `*-ios` and `*-swiftui` module has a `module.xcodeproj` that opens in Xcode. Set `DEVELOPMENT_TEAM` there to run
on a device.

In IntelliJ IDEA, the run configurations in `.run/` (`std-ios`, `pro-ios`, `std-swiftui`, `pro-swiftui`) build each
iOS app and launch it on a simulator. The Kotlin Toolchain plugin opens only the first iOS app's Xcode project, so the
plugin's Xcode run configurations cover only that app.
Every web app serves on port 8080, so run one at a time from the IDE, or pass `--port` on the command line.

## Agents

`AGENTS.md` (also `CLAUDE.md`) holds the project rules. Claude Code, Codex and Grok run the same commit review hook
(`scripts/agent-review-hook.py`): before `git commit`, an independent reviewer checks the branch against the user's
requests and `AGENTS.md`. The hook's tests run with
`python3 -m unittest discover -s .claude/hooks -p 'test_*.py'`.

## Starting a project from the template

Replace:
- `org.example.app` in packages, application ids, bundle ids and each `AppConfig.applicationId`.
- The app names: each `AppConfig.appName`, Android `res/values/strings.xml`, the iOS `Info.plist`
  `CFBundleDisplayName` and Xcode `PRODUCT_NAME`, and the web apps' `resources/index.html` `<title>`.
- The landing page text in `scripts/build-web-site.sh`, and the live site link at the top of this README.
- Enable GitHub Pages with GitHub Actions as its source, or delete `.github/workflows/pages.yml`.
- The sample notes code: `Note.sq`, the notes feature (`core/presentation/notes-presentation`, `ui/notes`), and the
  stats feature.
