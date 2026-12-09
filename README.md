# KMP Template

A Kotlin Multiplatform app template: a notes app whose domain, data layer and ViewModels serve three frontends,
Compose Multiplatform on Android, iOS, desktop and web, a SwiftUI iOS app, and an HTML web app on Kotlin/Wasm. Its
variants differ by the modules they depend on: `std`, `pro` (adds a stats feature), and their `-cloud` versions, which
sync notes with a gRPC server instead of an in-memory fake.

**Try it live:** [luca992.github.io/kmp-template](https://luca992.github.io/kmp-template/) links every variant's web
apps.

Built with the [Kotlin Toolchain](https://kotlin-toolchain.org/) (no Gradle),
[Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/) with
[composeunstyled](https://composeunstyled.com), [Metro](https://zacsweers.github.io/metro/),
[SQLDelight](https://sqldelight.github.io/sqldelight/), [Wire](https://square.github.io/wire/),
[kotlinx-rpc](https://kotlin.github.io/kotlinx-rpc/) and [Armeria](https://armeria.dev).

## Layout

```
apps/<variant>/       the apps: Compose (Android, iOS, desktop, web), HTML and SwiftUI
server/               the notes server the cloud variants sync with, and its shared rules
core/domain/          models, interfaces, use cases
core/data/            database, repositories and API clients
core/presentation/    ViewModels shared by every frontend
ui/                   each feature's screens, one module per frontend
templates/            settings shared by modules
tools/                SQLDelight and Wire code generators
packaging/desktop/    the desktop installers' icons and ProGuard rules
scripts/              web runners, web site build, desktop installer, commit review hook
```

## Running

```sh
./kotlin run -m std-desktop                       # desktop
./kotlin run -m pro-android                       # Android
./kotlin run -m std-ios -p iosSimulatorArm64      # iOS simulator, Compose
./kotlin run -m pro-swiftui -p iosSimulatorArm64  # iOS simulator, SwiftUI
scripts/run-web.sh                                # web, HTML (std-html)
scripts/run-web.sh pro-web                        # any other web app
./kotlin run -m notes-server                      # the server the cloud variants call, on port 50051
./kotlin test -p jvm                              # tests
```

Add `--compose-hot-reload` to the desktop command while editing UI. The web apps serve on `WEB_PORT`, set in `.env`
(see `.env.example`), or 8080; in IntelliJ IDEA, `scripts/ide-web-port.sh` adds run configurations that serve on it.
Cloud apps on Android reach the server after `adb reverse tcp:50051 tcp:50051`. To run on an iOS device, set
`DEVELOPMENT_TEAM` in the app's `module.xcodeproj`.

`scripts/build-web-site.sh` builds every web app into `build/site`, which the Pages workflow deploys from `main`.

`scripts/package-desktop.sh [module] [version]` builds a shrunk installer for one desktop app and the current OS (a dmg,
msi or deb, with its own Java runtime) in `build/desktop-dist/<module>/installer`. It needs a JDK 25 or newer. The
installer is unsigned: on macOS, open it once, then allow it under System Settings → Privacy & Security, or sign and
notarize it with a Developer ID.

## Starting a project from the template

Replace:
- `org.example.app` in packages, application ids, bundle ids and each `AppConfig.applicationId`.
- The app names: each `AppConfig.appName`, Android `res/values/strings.xml`, the iOS `Info.plist`
  `CFBundleDisplayName` and Xcode `PRODUCT_NAME`, and the web apps' `resources/index.html` `<title>`.
- The landing page text in `scripts/build-web-site.sh`, and the live site link at the top of this README.
- The desktop installers' icons in `packaging/desktop`.
- Enable GitHub Pages with GitHub Actions as its source, or delete `.github/workflows/pages.yml`.
- The notes server address: each cloud app's `DEVELOPMENT_SERVER`.
- The sample notes code: `Note.sq`, `notes.proto`, the notes feature (`core/presentation/notes-presentation`,
  `ui/notes`), and the stats feature.

To add a variant, copy `apps/std` (or `apps/std-cloud`), rename its modules, packages and app names as above, list
the modules in `project.yaml`, and copy and rename the `.run/` configurations of its iOS apps.

## Agents

`AGENTS.md` (also `CLAUDE.md`) holds the development rules, and a hook reviews each commit against them. The hook's
tests run with `python3 -m unittest discover -s .claude/hooks -p 'test_*.py'`.
