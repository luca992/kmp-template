# AGENTS.md

## Engineering Principles

- Pursue safe, worthwhile simplifications even when they require additional work beyond the narrow task.
- When conceptually possible, extend the existing path that handles similar work instead of adding a parallel one.

## Architecture Rules

### Use Cases

- A use case is a `FooUseCase` class in `core/domain`, in its concept's `usecase` package, with one
  `operator fun invoke`. Use case classes add no other public members.
- A use case transforms data or coordinates several dependencies (repositories, APIs, other use cases). It
  never only delegates to a single dependency with no logic of its own; the caller uses that dependency directly.
- A use case returns its operation's result (see Errors).
- Work that outlives one call, such as keeping a server's data in step with this device's, is a domain service
  contributed with `@ContributesBinding`.

### Repositories

- A repository is a `FooRepository` interface in `core/domain` and an implementation in its own
  `core/data/repository/<name>/<name>-repository-<backing>` module.
- A repository only gets and stores one domain concept, or a few tightly coupled ones, and is named for them. It never
  calls a server. Business rules and orchestration across repositories and APIs belong in use cases and domain
  services.

### APIs

- A server API is a `FooApi` interface in `core/domain`, in domain types, implemented in `core/data/api/<name>/`
  modules: one over the real transport, and a fake that needs no server. Transport types and statuses never leave the
  implementation module.
- A server in `server/` and the API's fake apply the same rules, from a shared `server/` module, where use cases hold
  the rules over a store that only stores, as in the app.

### Module Restrictions

- `core/domain` depends on nothing but the standard library, coroutines and Metro's annotations.
- Dependencies point inward: apps → screens (`ui/`) → presentation (`core/presentation/`) → domain, and data
  (`core/data/`) → domain. Presentation never depends on data, no frontend depends on another, and nothing depends on
  an app module.
- Presentation and UI are grouped by layer, then by feature (`core/presentation/<name>-presentation`,
  `ui/<name>/<name>-compose|html|swiftui`). Code a layer's features share goes in its `common` module.
- A variant (`apps/<variant>/`) chooses its features and implementations, such as the fake or real API, by the modules
  it depends on. A new one starts as a copy of `apps/std`, or of `apps/std-cloud` to call a server.
- Security-sensitive platform code follows each platform's own documentation rather than a third-party wrapper. Add a
  dependency only when people maintain and review it, never a generated ("vibe-coded") project.
- The repository is public: commit nothing secret or internal, such as keys, tokens, account details or internal
  hosts.

### Dependency Injection

- Dependencies are wired with Metro at compile time. Every binding is contributed to `AppScope`, so an app's graph
  contains exactly the modules it depends on. A module that uses Metro applies `templates/metro.module-template.yaml`.
- Classes receive built instances through their constructor, never URLs or keys to build their own clients. Values an
  app chooses go in `AppConfig`.

### ViewModels and Frontends

- Each screen has one ViewModel exposing a single `state: StateFlow<FooUiState>`; events are plain functions. State
  that can load or fail is a sealed interface, not nullable fields.
- ViewModels compute display values, so every frontend renders the same ones. Screens take state and callbacks, never
  a ViewModel.
- Compose components build on composeunstyled (no Material) and take colors and text styles from the theme. HTML pages
  are styled by classes in `ui/common/html/web/app.css`. Each component and screen has a preview for each distinct
  state.
- A feature contributes its screens to `AppScope`, and a variant includes a feature by depending on its screen modules.

### Code Style

- Code describes itself through names that say exactly what a value holds or a function does. Comments are avoided.
  One that is absolutely needed names a non-obvious "why" or an external constraint in the absolute minimal amount of
  lines, never a paragraph. Prefer KDoc (`/** */`) on declarations over inline comments unless inline makes more
  sense for the context.
- Only `core/data/` and `server/` modules model external systems, and their code links to the spec it follows.
- Public signatures expose named types, not `Pair` or `Triple`.
- Use the newest Kotlin features that make code plainer or safer, including the experimental ones
  `templates/kotlin.module-template.yaml` enables.

### Prose

- All prose (comments, docstrings, commit messages, PR descriptions, chat) should be concise and literal. No idioms
  or programmer slang. Don't include examples when the meaning is already clear.
- Only ever ask the user one question at a time. Each question must make sense to someone who hasn't followed the
  work: include the concise, high-level context needed to answer it, in plain words.
- Comments and docstrings describe current behavior and constraints only. Don't reference what the code used to do
  or what was just changed; history lives in git.
- Repository documentation is high level and minimal: what the project is, and how to set it up and run it. Behavior
  is documented in KDoc beside the code.
- PR descriptions are written at a high level, in plain words a non-technical reader could follow. They answer three
  questions, each in a few sentences or a short list:
  1. What does it do? The problem it solves, what changes, and the measured impact.
  2. How does it work? The approach, step by step.
  3. Any concerns? Behavior changes, added cost such as extra work on the main thread or larger binaries, and
     anything left unmeasured or untested. Omit it when there are none.

  Leave everything else to the diff.
- Denied punctuation: m-dash (—). The generated `kotlin` and `kotlin.bat` wrappers are exempt.

### Errors

- Expected failures are sealed results, not exceptions; only bugs and cancellation throw. Each operation's
  `FooResult` is declared beside it, with its success, its own failures, and `Failed(CallFailure)` for the failures
  any server call can have.
- Handle results with `when`. APIs and use cases that return results are `@MustUseReturnValues`.
- Results are shaped for Kotlin's planned error union types (KEEP-0462). Don't add an error-handling library such as
  Arrow.

### Database queries

- Persistence is SQLite through SQLDelight, not an ORM. The schema and every query are SQL in `.sq` files, and
  generated queries are suspending on every platform.
- Generated row types never leave the data modules; repositories map rows to domain models. Match the Kotlin type to
  the column's nullability rather than forcing it non-null with `!!`.
- Change a released schema with a numbered `.sqm` migration, and change the `.sq` file's `CREATE TABLE` to match.

### Tests

- Tests are avoided unless they protect meaningful behavior from a plausible, consequential regression. One that
  exists tests stable, essential behavior rather than incidental implementation details, so it stays valuable as
  implementations evolve without avoidable churn.
- Fake only the direct dependencies of the code under test, with small in-memory implementations of their
  interfaces, never their internals. An internal that seems worth faking may deserve a test of its own.
- Tests never touch the OS's real secret stores or show a system prompt unless opted in.

### Toolchain

- Build with the Kotlin Toolchain through `./kotlin` (`./kotlin --help`); there is no Gradle. Modules are listed in
  `project.yaml` and share settings through `templates/`.
- Library versions live in `libs.versions.toml`. The Kotlin version in `templates/kotlin.module-template.yaml`
  changes together with `kotlin-compose-compiler-plugin` and the kotlinx-rpc plugin. The SQLDelight version in
  `tools/sqldelight` must equal the one in `libs.versions.toml`.
- The toolchain doesn't notice edits behind a symlink in `resources/`; after changing one, delete the web apps'
  `build/tasks/_<app>_buildWasmJsApp*` directories.
- Develop UI on the desktop app with Compose Hot Reload and its MCP server
  (`./kotlin compose-hot-reload-mcp-server --help`). Reload only once its `status` tool reports `connected: true`.

### Pre-commit / pre-PR checks

- Each PR has one purpose, stands alone, and keeps its line diff as small as practical, excluding unrelated
  changes. Before building a new feature, look for refactors and improvements that reduce the codebase's
  complexity and make the feature simpler to implement, and put them in their own PRs, stacked beneath it.
- While writing code, run only granular checks scoped to the modules you changed, on the JVM when the code is common:
  `./kotlin build -m <module> -p jvm`, `./kotlin test -m <module> -p jvm`.
- Pre-PR verification keeps the same scope, plus one build of each platform the change touches through platform
  code (`src@ios`, `src@android`, `src@wasmJs`, Swift). iOS and Android builds are expensive; leave the full
  multiplatform matrix to CI.
- Resolve every compiler warning and every IntelliJ inspection warning, weak ones included: they are this project's
  lint (the JetBrains MCP server's `lint_files`). Don't suppress one unless the warning is wrong and the reason is
  stated. IntelliJ doesn't see code that only Metro, the toolchain or Swift uses, so such a declaration carries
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
