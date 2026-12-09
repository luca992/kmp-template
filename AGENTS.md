# AGENTS.md

## Engineering Principles

- Pursue safe, worthwhile simplifications even when they require additional work beyond the narrow task.
- When conceptually possible, extend the existing path that handles similar work instead of adding a parallel one.

## Toolchain

This project uses the [Kotlin Toolchain](https://kotlin-toolchain.org/) through the `./kotlin` wrapper; there is no
Gradle. Run `./kotlin --help`, or `./kotlin <command> --help`, for the available commands. Modules are listed in
`project.yaml`, each declared by its `module.yaml`, and share settings through `templates/*.module-template.yaml`.
Library versions live in `libs.versions.toml`, and the Kotlin, Compose and serialization versions in the templates. The
Kotlin version in `templates/kotlin.module-template.yaml` and `kotlin-compose-compiler-plugin` in `libs.versions.toml`
must change together. The kotlinx-rpc compiler plugin's version is the Kotlin version followed by `kotlinx-rpc-grpc`, so
it changes with either. The toolchain does not notice edits behind a symlink in `resources/`
(`core/data/db/sqldelight-db/web/sqlite`, `ui/common/html/web/app.css`): after changing those files, delete the web
apps' `build/tasks/_<app>_buildWasmJsApp*` directories before building.

### UI Development

Use the Compose Hot Reload MCP server to develop and validate UI changes. It provides tools for interacting with the
app, capturing screenshots, and inspecting the composable semantic tree, and is much faster than an emulator or
simulator. Run `./kotlin compose-hot-reload-mcp-server --help` to learn how to configure it. Prefer headless mode when
available.

Before changing UI code, start a desktop app in the background (`./kotlin run -m std-desktop --compose-hot-reload`,
or `pro-desktop` for features only that variant has), then call the MCP `status` tool. Repeat `status` until it
reports `connected: true` (the first build can take minutes). `status` is the only readiness signal: do not tail the
run log or write sleep loops. If startup fails, check `lastError` in `status` and the MCP `get_logs` tool. Once
connected, edit the UI and apply changes with MCP `reload` (or `await_reload` if `buildContinuous: true`).

## Architecture Rules

### Modules

- `core/domain` holds models, repository interfaces and use cases. It depends on nothing but the standard library,
  coroutines and Metro's annotations.
- `core/data/` implements the domain interfaces, grouped by kind. `db/` holds the databases: `sqldelight-db`, the SQLite
  schema, its migrations and each platform's driver. `repository/<name>/` holds each repository's implementations, one
  module each, named for what backs it and depending only on that (`notes-repository-sqldelight`, with the sync that
  keeps it in step with a server). `api/<name>/` holds each server API's modules. They are the only modules that model
  external systems, and their code links to the spec it follows.
- `core/data/api/<name>/<name>-api` holds a backend's contract, shared by the apps and the server: the `FooApi`
  interface, its records, and the rules the server applies. Each `core/data/api/<name>/<name>-api-<backend>` module
  implements it, and a variant chooses its backend by depending on one of them.
- `core/data/api/<name>/<name>-proto` holds a gRPC API's `.proto` file and the Kotlin Wire generates from it: the
  messages, a client and a server interface, which the gRPC client module and the server share.
- `server/<name>-server` holds a server (JVM). It depends on the API's contract and proto modules, never on app code.
- Presentation and UI are grouped by layer, then by feature. Every screen belongs to a feature, notes included.
- `core/presentation/` holds the ViewModels and their UI state, which depend on no UI toolkit because every
  frontend renders them: `common-presentation` (the ViewModel factory and what every feature shares) and a
  `<name>-presentation` module per feature.
- `ui/common/` holds each frontend's common module: its components, its app shell, and its plug-in point for
  features.
  - `compose`: Compose Multiplatform with composeunstyled for Android, desktop, iOS and web (canvas), plugged into
    by `AppFeature`.
  - `html`: Kotlin/Wasm pages of real DOM elements built with Compose HTML, plugged into by `HtmlFeature`.
    Compose HTML for Wasm is a JetBrains early access build from its development repository, which modules add by
    applying `templates/compose-html.module-template.yaml`; move to the stable release once it ships.
  - `swiftui`: the Kotlin bridge that gives Swift typed ViewModels (`src/`) and what every SwiftUI screen uses
    (`swift/`). Swift reaches Kotlin through the Objective-C framework, because Swift export needs Gradle and the
    Kotlin Toolchain cannot produce it yet. Swift code compiles in Swift 6 language mode.
- `ui/<name>/` holds a feature's screens for each frontend: `<name>-compose`, `<name>-html` and `<name>-swiftui`. A
  frontend without a module simply lacks the feature.
- `apps/<variant>/` holds a variant's apps. `<variant>-shell` declares the Compose graph, which
  `<variant>-android|desktop|ios|web` share; `<variant>-html` and `<variant>-swiftui` declare their own graphs.
  Platform entry points only call the frontend's entry helper.
- `tools/sqldelight` is a local toolchain plugin that runs SQLDelight's code generator, because SQLDelight has no
  official Kotlin Toolchain support (https://github.com/sqldelight/sqldelight/issues/6390). Its `gradle-plugin`
  dependency version must equal `sqldelight` in `libs.versions.toml`. `tools/wire` runs Wire's code generator the
  same way.
- Dependencies point inward: apps → feature screens → common frontends → common presentation → domain, feature screens →
  feature presentation → common presentation, data → domain and api, apps → API implementations → api → domain, and
  servers → api. Nothing depends on an app module, presentation never depends on data, and no frontend depends on
  another.

### Dependency Injection

- Dependencies are wired with Metro at compile time. Every binding is contributed to `AppScope`
  (`@ContributesBinding`, `@ContributesIntoMap`, `@ContributesIntoSet`, `@ContributesTo` with a `@BindingContainer`),
  so a variant's graph contains exactly the modules it depends on.
- Classes receive built instances through their constructor, never URLs or keys to build their own clients. Values a
  variant chooses go in `AppConfig`, which the variant passes to its graph factory.
- A module that uses Metro annotations applies `//templates/metro.module-template.yaml`.

### Repositories and Use Cases

- A repository is a `FooRepository` interface in `core/domain` and an implementation in its own
  `core/data/repository/<name>/<name>-repository-<backing>` module, named for what backs it
  (`SqlDelightNoteRepository`). It gets and stores one domain concept, or a few tightly coupled ones, and is named for
  them. Business rules and orchestration across repositories belong in use cases.
- A use case is a `FooUseCase` class in its domain concept's `usecase` package (`domain.note.usecase`), with one
  `operator fun invoke` and no other public members. It transforms data or coordinates several dependencies; it never
  only delegates to a single dependency.
- A remote API is a `FooApi` interface in `core/data/api/foo/foo-api`, with each implementation in its own module, named
  for what backs it (`FakeNotesApi`). Provider-specific types stay in the implementation module; the repository modules
  see only the interface.
- A gRPC API is defined once, in its `.proto` file; every side sends the messages Wire generates from it. Android,
  iOS and desktop call it with kotlinx-rpc through a `@Grpc` interface whose names match the `.proto`; web apps call
  it over gRPC-Web through Wire's generated client; the server implements Wire's generated server interface and
  registers each method with grpc-java, at the path Wire records from the `.proto`, which Armeria serves as gRPC and
  gRPC-Web. The server tests call every method through the kotlinx-rpc client, so a `@Grpc` name that does not match
  the `.proto` fails them.
- A list longer than `NOTES_PER_MESSAGE` notes is split across messages, so no message nears gRPC's 4 MiB limit, and
  a quiet subscription carries an empty message every `HEARTBEAT_INTERVAL`, so a client notices a lost connection.

### Sync

- Notes are saved on the device first, so every change works offline. A change that must reach the server goes
  through a use case that saves it, then calls `NoteSync.requestSync()`.
- Screens show only what is in the database. `BackgroundNoteSync` keeps `NotesApi.subscribe()` open, which sends
  every note, then each change, and `NoteSyncer` stores what arrives. It pushes the notes marked unsynced when asked
  and whenever the subscription connects. Both retry with a doubling delay while the server is unreachable, and a
  push that takes longer than 30 seconds counts as failed.
- `NoteSync.connection` reports whether the server is reachable, as the subscription determines. Every frontend's notes
  list shows it with the count of unsynced notes, marks each unsynced note, and announces changes to screen readers.
- The server keeps every note, deleted ones included, so a synced note missing from its first list is one it lost
  (it keeps notes in memory); `NoteSyncer` marks such notes unsynced, so the next push restores them.
- `NoteLimits` bounds how many notes a user keeps and how long titles and bodies are. Use cases apply it (creating
  stops at the limit, editing cuts text off), each frontend caps its inputs and shows why New is gone at the limit,
  and the server refuses records beyond it. A refused note stays unsynced and goes with each later push, so it
  reaches the server once it fits.
- The most recently updated version of a note wins, on the device and on the server (`ServerNotes`). A change always
  gets a later time than the version it replaces, so it wins even when another device's clock is ahead. A deleted
  note stays as a record marked deleted until the deletion is pushed.
- Each server record is stored with one guarded statement, never a read followed by a write, so a change made while
  records arrive is never overwritten.

### Database

- Persistence is SQLite through SQLDelight, not an ORM. The schema and every query are SQL in
  `core/data/db/sqldelight-db/sqldelight/**/*.sq`; SQL strings in Kotlin are limited to driver setup such as `PRAGMA
  user_version`.
- Generated queries are suspending (`generateAsync`) because the web driver is asynchronous; every platform runs
  the same API.
- Repositories map rows to domain models with a mapper function (`newestFirst(::toNote)`). Generated row types never
  leave the data modules.
- Match column nullability to the Kotlin type rather than forcing a nullable value non-null with `!!`.
- Change a released schema with a numbered migration (`<version>.sqm` upgrades a database from that version) next to
  the `.sq` files, and change the `.sq` file's `CREATE TABLE` to match, since new databases are created from it.
- Each platform opens its driver in its `actual fun openSqlDriver` in `core/data/db/sqldelight-db/src@<platform>/db`.
  Wiring that lives outside the data modules, which a new app module must copy from `apps/std`:
  - Android apps register `ApplicationContextInitializer` in their manifest; the toolchain does not merge library
    manifests.
  - iOS apps link SQLite with `OTHER_LDFLAGS = -lsqlite3` in their Xcode project.
  - Web apps symlink `resources/sqlite` to `core/data/db/sqldelight-db/web/sqlite`: the SQLite wasm build (from
    `@sqlite.org/sqlite-wasm`) and the worker that stores the database in the origin private file system.

### ViewModels and Screens

- Each screen has one ViewModel exposing a single `state: StateFlow<FooUiState>`, built with
  `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`. Events are plain functions; a one-shot
  result such as a created id is returned through a callback parameter.
- ViewModels are contributed with `@ContributesIntoMap(AppScope::class)` and `@ViewModelKey`. A ViewModel that needs
  an argument uses `@AssistedInject` with a nested `@AssistedFactory` `ManualViewModelAssistedFactory`.
- State that can load or fail is a sealed interface (`Loading`, `Missing`, `Editing(...)`), not nullable fields.
- Display values (labels, fallbacks such as "Untitled", previews) are computed in `core/presentation/`, so every
  frontend renders identical values without re-deriving them.
- Composable screens, in `compose` and `html` alike, take state and callbacks, never a ViewModel. The navigation
  entry or `HtmlPage` that hosts a screen obtains the ViewModel with `metroViewModel()` or
  `assistedMetroViewModel()`.
- The SwiftUI app reaches a ViewModel through an accessor in `ScreenViewModels` that returns a
  `ViewModelState<ViewModel, UiState>`. It is a class because Objective-C export keeps the type parameters of
  classes but drops those of functions, which keeps the state typed in Swift. A feature's `<name>-swiftui` module
  adds its accessors as extension functions, which Swift calls as methods.
- A SwiftUI screen is a view that owns its `ScreenModel` and observes it from `.task`, and a `…Content` view that
  takes state and callbacks, as Compose screens do.

### Compose UI

- Components are built on composeunstyled primitives (`UnstyledButton`, `UnstyledTextField`, ...). Material is not a
  dependency.
- Colors and text styles come from the theme (`color(AppColors.X)`, `textStyle(AppText.X)`); add a token to
  `ui/common/compose/src/theme/AppTheme.kt` rather than hard-coding a value in a screen.
- Every component and screen has a private `@Preview` for each distinct state at the end of its file, wrapped in
  `AppPreview`. Every SwiftUI `…Content` view has a `#Preview` for each distinct state. IntelliJ renders previews
  of shared code only with the Kotlin Multiplatform plugin; SwiftUI previews render in Xcode.

### HTML UI

- Pages are built from Compose HTML elements (`Div`, `Button`, `TextInput`, ...) and styled by class names from
  `ui/common/html/web/app.css`, which each HTML app serves through a symlink. Add a class there rather than an inline
  style.
- A page's address is the URL fragment (`#/notes/42`), so links, reloads and the browser's back button work.
  `HtmlNavigator` opens and replaces pages.

### Features and Variants

- A feature's screen modules contribute its screens with `@ContributesIntoSet(AppScope::class)`: an
  `AppFeature` (Compose, with `@Serializable` `NavKey` routes registered in `registerRoutes()`) and an
  `HtmlFeature` (`HtmlPage`s). The shells open on the tab with the lowest `order`; the HTML one shows it at
  `ROOT_PATH`. A SwiftUI app shows a feature's views from its app scene.
- A variant includes a feature by depending on the feature's screen modules: `<name>-compose` from
  `<variant>-shell`, `<name>-html` from `<variant>-html`, and `<name>-swiftui` from `<variant>-swiftui`, whose
  Xcode project also adds the module's `swift/` folder as a synchronized folder.
- To add a variant, copy `apps/std`, or `apps/std-cloud` for one that syncs with the server (keeping the
  `resources/` symlinks), rename the modules, packages, `AppConfig`, application ids, bundle ids and app names
  (Android `strings.xml`, iOS `Info.plist` and `PRODUCT_NAME`, web `<title>`), list the new modules in
  `project.yaml`, and copy and rename the `.run/<app>.run.xml` IntelliJ configurations for its iOS apps (file name,
  `name` attribute and `module` option), except for the first iOS module in `project.yaml`, which the Kotlin
  Toolchain plugin runs through its Xcode project and whose `.run/` file it deletes. CI builds every app module it
  finds under `apps/`, and the web site every web app except those of variants named `*-cloud`, so neither needs
  changes.

### Code Style

- Code describes itself through names that say exactly what a value holds or a function does. Comments are avoided.
  One that is absolutely needed names a non-obvious "why" or an external constraint in the absolute minimal amount of
  lines, never a paragraph. Prefer KDoc (`/** */`) on declarations over inline comments unless inline makes more
  sense for the context.
- Public signatures expose named types, not `Pair` or `Triple`.
- Use the newest Kotlin features that make code read more plainly, including the experimental ones that
  `templates/kotlin.module-template.yaml` enables: enum entries and sealed subtypes without their type's name where
  the type is known (`Loading ->`, `emphasis = Quiet`), `[...]` collection literals, `companion {}` blocks rather
  than `companion object`, explicit backing fields (`field = MutableStateFlow(...)`) rather than a second private
  property, and `[a, b]` for position-based destructuring.

### Prose

- All prose (comments, docstrings, commit messages, PR descriptions, chat) should be concise and literal. No idioms
  or programmer slang. Don't include examples when the meaning is already clear.
- Only ever ask the user one question at a time. Each question must make sense to someone who hasn't followed the
  work: include the concise, high-level context needed to answer it, in plain words.
- Comments and docstrings describe current behavior and constraints only. Don't reference what the code used to do
  or what was just changed; history lives in git.
- PR descriptions are written at a high level, in plain words a non-technical reader could follow. They answer three
  questions, each in a few sentences or a short list:
  1. What does it do? The problem it solves, what changes, and the measured impact.
  2. How does it work? The approach, step by step.
  3. Any concerns? Behavior changes, added cost such as extra work on the main thread or larger binaries, and
     anything left unmeasured or untested. Omit it when there are none.

  Leave everything else to the diff.
- Denied punctuation: m-dash (—). The generated `kotlin` and `kotlin.bat` wrappers are exempt, because
  `./kotlin update` rewrites them.

### Tests

- Tests are avoided unless they protect meaningful behavior from a plausible, consequential regression. One that
  exists tests stable, essential behavior rather than incidental implementation details, so it stays valuable as
  implementations evolve without avoidable churn.
- Fake only the direct dependencies of the code under test, with small in-memory implementations of their
  interfaces, never their internals. An internal that seems worth faking may deserve a test of its own.

### Pre-commit / pre-PR checks

- Each PR has one purpose, stands alone, and keeps its line diff as small as practical, excluding unrelated
  changes. Before building a new feature, look for refactors and improvements that reduce the codebase's
  complexity and make the feature simpler to implement, and put them in their own PRs, stacked beneath it.
- While writing code, run only granular checks scoped to the modules you changed, on the JVM platform when the code
  is common: `./kotlin build -m <module> -p jvm`, `./kotlin test -m <module> -p jvm`.
- Pre-PR verification keeps the same scope, plus one build of each platform the change touches through platform
  code (`src@ios`, `src@android`, `src@wasmJs`, Swift). iOS and Android builds are expensive; leave the full
  multiplatform matrix to CI.
- Resolve every compiler warning and every IntelliJ inspection warning, which is this project's lint (the JetBrains
  MCP server runs it with `lint_files`). Don't suppress one unless the warning is wrong and the reason is stated.
  IntelliJ does not see code that only Metro, the toolchain or Swift uses, so such a declaration carries
  `@Suppress("unused")` with a comment naming its user.
- PRs target the `main` branch unless explicitly specified to target a different branch.
- Before committing or finalizing a PR, run scoped checks and obtain independent review against the user's goals and
  every rule in this file. The commit hooks review the full branch, then changes since the last valid approval
  and affected dependencies. Each client launches its own independent reviewer. Set `AGENT_REVIEW_BASE` for a
  different PR base. Trust the project hooks before submitting requirements.
  Share requirements and check evidence, not reviewer opinions. Seek simpler code and smaller diffs, and for a new
  feature weigh alternative designs.
  Approve when requirements and checks are satisfied; otherwise identify supported defects, missing evidence, or
  an approach that requires redesign. Expand only for unresolved risk; the hook permits one fresh review at higher
  effort per attempt. Validate findings before editing, then verify fixes and regressions. Repeat only for changes or
  new evidence. Stop on approval; unchanged retries reuse approval or denial.
