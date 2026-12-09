# KMP Template

A Kotlin Multiplatform app template built with the [Kotlin Toolchain](https://kotlin-toolchain.org/) (no Gradle).
One codebase ships several **variants** of a notes app through three frontends over the same Kotlin domain, data
and ViewModels: Compose Multiplatform on Android, iOS, desktop and web, a **pure SwiftUI** iOS app, and an **HTML**
web app (Kotlin/Wasm rendering real DOM elements). Notes are saved on the device and sync with a server: the std and
pro variants with an in-memory fake, and their cloud variants with a gRPC server (`server/notes-server`).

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
| Sync | gRPC from one `.proto`: [Wire](https://square.github.io/wire/) 7.2.2 messages; [kotlinx-rpc](https://kotlin.github.io/kotlinx-rpc/) 0.11.0-grpc-191 clients on Android, iOS and desktop; gRPC-Web over `fetch` on web; an [Armeria](https://armeria.dev) 1.43.1 server |

## Layout

```
apps/                                         client apps, one folder per variant
├── std/                                      the standard variant
│   ├── std-shell/                            Compose graph and AppConfig
│   ├── std-android|ios|desktop|web/          Compose entry points
│   ├── std-html/                             HTML app
│   └── std-swiftui/                          SwiftUI app
├── pro/                                      std plus the stats feature
├── std-cloud/                                std, syncing with server/notes-server
└── pro-cloud/                                pro, syncing with server/notes-server
server/
└── notes-server/                             NotesService on Armeria: gRPC and gRPC-Web
core/
├── domain/                                   models, repository interfaces, use cases
├── presentation/                             ViewModels and UI state for every frontend
│   ├── common-presentation/                  the ViewModel factory
│   ├── notes-presentation/
│   └── stats-presentation/
└── data/                                     implementations of the domain interfaces
    ├── db/
    │   └── sqldelight-db/                    SQLite through SQLDelight: schema, drivers
    ├── repository/
    │   └── notes/
    │       └── notes-repository-sqldelight/  the notes repository and its sync
    └── api/
        └── notes/                            the notes server's API
            ├── notes-api/                    contract: NotesApi, records, server rules
            ├── notes-api-fake/               in memory, always online
            ├── notes-api-grpc/               gRPC client: kotlinx-rpc, gRPC-Web on web
            └── notes-proto/                  notes.proto and the Kotlin Wire generates
ui/                                           the frontends
├── common/                                   shells, components, feature plug-in points
│   ├── compose/                              Compose Multiplatform with composeunstyled
│   ├── html/                                 Compose HTML on Kotlin/Wasm
│   └── swiftui/                              Kotlin bridge (src/), SwiftUI views (swift/)
├── notes/                                    the notes feature, one module per frontend
│   └── notes-compose/  notes-html/  notes-swiftui/
└── stats/                                    an optional feature, one module per frontend
    └── stats-compose/  stats-html/  stats-swiftui/
templates/                                    settings shared by module.yaml files
tools/                                        SQLDelight and Wire code generator plugins
scripts/                                      web site build, agent review hook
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

Every screen shows what is in the device's database, so creating, editing and deleting work offline. Each of those
goes through a use case (`EditNoteUseCase` and its siblings) that saves locally, then asks `NoteSync` to sync.
`BackgroundNoteSync` keeps a subscription to the server open: the server sends every note it has, then each change as
it accepts one, and each arrives in the database, which updates the screens. Local changes are pushed when made and
whenever the subscription connects. While the server is unreachable, both retry with a doubling delay. The most
recently updated version of a note wins. The server keeps every note, deleted ones included, so when it comes back
without some (the development server keeps notes in memory), devices push those notes again.

The notes list shows the sync status under its title, with a green, amber or grey dot: "Synced", "Connecting…" or
"Offline", and how many listed notes the server lacks, each of which is marked "Not synced". Screen readers announce
each change. `NoteSync.connection` comes from the subscription: online from the server's first list until the
subscription ends, which 45 seconds without a message from the server also causes.

`NoteLimits` caps a user at 1,000 notes, titles at 200 characters and bodies at 10,000. Creating a note stops at the
limit and the list says why, editors stop accepting text past the limits, and the server refuses anything beyond them;
a refused note stays on the device, unsynced, until it fits.

A variant chooses its server by depending on a `NotesApi` implementation. `core/data/api/notes/notes-api-fake` keeps the
server's notes in memory, so it is always online and never touches the network; std and pro use it. The cloud variants
depend on `core/data/api/notes/notes-api-grpc` and name the server in `AppConfig.notesServer`.

## How the gRPC API works

`core/data/api/notes/notes-proto/proto/notes/v1/notes.proto` defines `NotesService`: `Push`, and `Subscribe`, which
streams. Wire generates its messages, a client and a server interface (`tools/wire` runs Wire's code generator, as
`tools/sqldelight` runs SQLDelight's). Every side sends the same generated messages:

| Side | Transport |
| --- | --- |
| Android, iOS, desktop | kotlinx-rpc's gRPC client, over plain gRPC, with a hand-written `@Grpc` interface that sends Wire's messages |
| Web | gRPC-Web, which browsers can send: Wire's generated client over `fetch`, reading the response as it streams |
| Server | Armeria, serving plain gRPC and gRPC-Web on one port, with the generated server interface implemented over `ServerNotes` |

Lists longer than 50 notes are split across messages, and a quiet subscription carries an empty message every 15
seconds, so a device notices a dropped connection and reconnects. kotlinx-rpc's gRPC support is not released yet; its
builds come from its own repository, which `core/data/api/notes/notes-api-grpc` adds. The server keeps the notes in
memory, so they last until it stops. Browsers open at most six plain HTTP connections to one server, and each open tab
of a cloud web app keeps one for its subscription.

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
./kotlin run -m notes-server                      # the notes server, on port 50051, for the cloud variants
./kotlin run -m pro-cloud-html                    # any cloud app, as above (std-cloud-*, pro-cloud-*)
./kotlin test -p jvm                              # tests
scripts/build-web-site.sh                         # every web app, release build, into build/site
python3 -m http.server -d build/site              # serve build/site at localhost:8000
```

Cloud apps on Android reach the server on your computer after `adb reverse tcp:50051 tcp:50051`; the iOS simulator,
desktop and web apps reach it at `localhost`.

Every push to `main` builds the web apps with `scripts/build-web-site.sh` and deploys them to GitHub Pages
(`.github/workflows/pages.yml`); the cloud web apps are left out, since Pages cannot run their server. CI
(`.github/workflows/build.yml`) builds every app module it finds under `apps/`.

Each `*-ios` and `*-swiftui` module has a `module.xcodeproj` that opens in Xcode. Set `DEVELOPMENT_TEAM` there to run
on a device.

In IntelliJ IDEA, the run configurations in `.run/` build each iOS app and launch it on a simulator (`std-ios`,
`pro-swiftui`, `std-cloud-ios` and so on); IntelliJ adds the other apps' and the server's itself. The Kotlin Toolchain
plugin opens only the first iOS app's Xcode project (`pro-cloud-ios`) and runs that app with its own configuration,
deleting a `.run/` file of the same name, so `.run/` has none for it. Every web app serves on port 8080, so run one at
a time from the IDE, or pass `--port` on the command line.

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
- The notes server address: each cloud app's `DEVELOPMENT_SERVER`.
- The sample notes code: `Note.sq`, `notes.proto`, the notes feature (`core/presentation/notes-presentation`,
  `ui/notes`), and the stats feature.
