# Quo Vadis – agent guide

**Quo Vadis** ("where are you going?") is a type-safe, tree-based navigation library for Kotlin Multiplatform and
Compose Multiplatform (Android, iOS, Desktop JVM). It is published to Maven Central as `io.github.jermeyyy:quo-vadis-*`
(GitHub `jermeyyy/quo-vadis`, MIT). The website, with the Dokka API reference under `/api`, is at
https://jermeyyy.github.io/quo-vadis/. This repository (`NavPlayground`) holds the library modules, a demo app and the docs site.
This file is the shared project context for every Claude Code agent.

Authoritative docs: `docs/*.md` (ARCHITECTURE, ANNOTATIONS, NAVIGATOR, NAV-NODES, TREE-MUTATOR, TRANSITIONS,
DSL-CONFIG, FLOWMVI-KOIN, COMPILER-PLUGIN), `README.md`, `CHANGELOG.md` (Keep a Changelog), `CONTRIBUTING.md`, `PUBLISHING.md`.
Plans live in `plans/NN-<slug>.md` (see the `implementation-plan` skill).

## Module map

| Module | Role | Package |
|---|---|---|
| `quo-vadis-core` | The library: `Navigator`, NavNode tree, `TreeMutator`, registries, Compose rendering (`NavigationHost`), DSL config, predictive back, transitions, results | `com.jermey.quo.vadis.core` |
| `quo-vadis-annotations` | KSP annotations: `@Stack`, `@Destination`, `@Argument`, `@Screen`, `@Tabs`/`@TabItem`, `@TabsContainer`, `@Pane`/`@PaneItem`, `@PaneContainer`, `@Modal`, `@Transition` | `com.jermey.quo.vadis.annotations` |
| `quo-vadis-ksp` | Symbol processor (JVM): extractors → `ValidationEngine` → KotlinPoet generators (navigation config, deep-link handler, screen/container registries) | `com.jermey.quo.vadis.ksp` |
| `quo-vadis-compiler-plugin` | Kotlin compiler plugin (experimental, opt-in alternative to KSP): FIR declares the generated objects, IR reads the annotations, validates and fills the bodies. Runtime logic lives in core's `codegen` package. See `docs/COMPILER-PLUGIN.md` | `com.jermey.quo.vadis.compiler` |
| `quo-vadis-gradle-plugin` | Gradle plugin `io.github.jermeyyy.quo-vadis` that sets up KSP or the compiler plugin. It's an **included build** (`pluginManagement { includeBuild(...) }`) with its own `gradlew` invocation for publishing | – |
| `quo-vadis-core-flow-mvi` | Optional FlowMVI + Koin integration: `NavigationContainer`, `SharedNavigationContainer`, `rememberContainer`, `rememberSharedContainer` | `com.jermey.quo.vadis.flowmvi` |
| `composeApp` | Demo app shared UI (KMP library, Android/iOS/Desktop). Showcases every pattern. Desktop entry `com.jermey.navplayground.Main_desktopKt` | `com.jermey.navplayground.demo` |
| `androidApp` | Android host for the demo, applicationId `com.jermey.navplayground` | |
| `iosApp` | Xcode project, scheme `iosApp`, product `NavPlayground` | |
| `navigation-api`, `feature1..3`, `feature*-api` | Multi-module demo: cross-module destinations and `@TabItem` registration | `com.jermey.navplayground.navigation`, `com.jermey.feature*` |
| `e2e` | Appium smoke suite for the demo app (WebdriverIO + TypeScript), Android emulator and iOS Simulator. Dev-only npm project, not a Gradle module | – |
| `docs/site` | Documentation website (React 19 + Vite + TypeScript, CSS Modules). Deployed to GitHub Pages | – |

## Architecture in one screen

Navigation state is an **immutable tree**: `StackNode` (push/pop), `TabNode` (parallel stacks), `PaneNode` (adaptive
primary/detail) and leaf `ScreenNode`s, all `NavNode`s (`navigation/node/`). `Navigator` (`navigation/navigator/Navigator.kt`)
exposes `state: StateFlow<NavNode>` as the single source of truth. `TreeNavigator` (`navigation/internal/tree/`) is
the implementation, and every mutation goes through the pure functions in `TreeMutator`
(`navigation/internal/tree/TreeMutator.kt`). Rendering starts at `NavigationHost` (`compose/NavigationHost.kt`), which
dispatches to the Stack/Tab/Pane/Screen renderers in `compose/internal/render/`, coordinates animations and predictive
back, and drives node lifecycle (`LifecycleAwareNode`: attachToNavigator → attachToUI ⇄ detachFromUI →
detachFromNavigator, plus `addOnDestroyCallback` used by MVI containers to close their scopes).
Registries (`core/registry/`): `ScreenRegistry`, `ContainerRegistry`, `TransitionRegistry`, `ScopeRegistry`,
`DeepLinkRegistry`, composed by `NavigationConfig` (`navigation/config/`). KSP generates the config, or you build it with the DSL.
CompositionLocals: `LocalNavigator`, `LocalScreenNode`, `LocalContainerNode` (`compose/scope/CompositionLocals.kt`),
`LocalNavRenderScope` (`NavigationHost.kt`). Results: `navigateForResult` / `navigateBackWithResult` with
`ReturnsResult<T>` (`navigation/result/`). Load the `quo-vadis-internals` skill for details and the annotation rules.

## Non-negotiable rules

- **It's a published library:** every change to a public API in `quo-vadis-core`, `-annotations`, `-core-flow-mvi`,
  the generated code or the Gradle plugin is a **public-contract change**. Flag it, keep it source-compatible where
  possible, give every new public API KDoc, and add a `CHANGELOG.md` `[Unreleased]` entry. Internal APIs are
  `internal`, or `@InternalQuoVadisApi` when generated code or sibling modules need them.
- **Immutability:** never mutate `NavNode`s. All tree changes go through `TreeMutator`.
- **Type-safe navigation:** destinations are classes/objects (sealed hierarchies with `@Stack`, data classes with `@Argument`).
  No string routing in APIs. Routes exist only for deep links.
- **`commonMain` stays pure:** no `java.*`, Android or iOS APIs. Platform code goes through expect/actual
  (`androidMain`, `iosMain`/`appleMain`, `desktopMain`).
- **KSP diagnostics:** new annotation rules are validated in `ValidationEngine` with clear compile errors. Remember
  cross-module symbols (from other compilation units) can't be fully inspected (see the 0.5.2 fix).
- **Versions** come from `gradle/libs.versions.toml` only. Don't add dependencies without approval. The core
  library stays free of DI and MVI dependencies.
- **Library version** is `VERSION_NAME` in `gradle.properties`. Only the `release` skill changes it.
- **Secrets:** never read or print `local.properties`, `~/.gradle/gradle.properties`, GPG keys or signing/Maven
  Central credentials. Agents never publish to Maven Central. CI does it from a GitHub Release.
- **Deploys and releases** (tags, pushes, GitHub Releases, `gh workflow run`, Maven Local publish) happen only in the
  main session, and only after the user approves **each** step (HITL). Workers never deploy.

## Code style (detekt-enforced, `config/detekt/detekt.yml`, baselines per module)

Official Kotlin conventions, 4-space indent, max line 120, no wildcard imports, K&R braces. Naming: `*Destination`
for destination hierarchies, `*Screen` for `@Screen` composables, `*Container` for MVI containers, `*Node` for nodes,
`Fake*` for test doubles. Composables take `modifier: Modifier = Modifier` as the first optional parameter and use slot APIs.
Detekt limits to respect: cyclomatic complexity 14, method 60 lines, class 600 lines, 5 function / 6 constructor
params, 11 functions per class/file, 2 returns per function, no magic numbers (except -1, 0, 1, 2), no
`TODO`/`FIXME`/`STOPSHIP` comments. Don't grow the baselines to hide new issues. Commits use conventional
prefixes, optionally scoped: `feat(ksp): …`, `fix: …`, `docs:`, `refactor:`, `test:`, `chore:`.

## Commands (verified)

| Purpose | Command |
|---|---|
| Core tests on JVM (fastest) | `./gradlew :quo-vadis-core:desktopTest` |
| Core Android host tests | `./gradlew :quo-vadis-core:testAndroidHostTest` |
| KSP processor tests | `./gradlew :quo-vadis-ksp:test` |
| Compiler plugin tests | `./gradlew :quo-vadis-compiler-plugin:test` |
| Gradle plugin tests | `./gradlew :quo-vadis-gradle-plugin:test` |
| Demo with the compiler plugin | any Gradle demo command plus `-PquoVadis.backend=compiler`; for `xcodebuild`, add `QUO_VADIS_BACKEND=compiler` |
| iOS compile (one module) | `./gradlew :quo-vadis-core:compileKotlinIosSimulatorArm64` |
| iOS tests | `./gradlew :quo-vadis-core:iosSimulatorArm64Test` |
| All tests, all targets | `./gradlew allTests` (per module) / `./gradlew check` (root, includes detekt) |
| Detekt | `./gradlew detekt` (root) or `:<module>:detekt<SourceSet>SourceSet` |
| CI equivalent | `./gradlew check detektReportMerge --continue`, then `./gradlew assembleDebug linkDebugFrameworkIosArm64` |
| Coverage (Kover) | `./gradlew koverHtmlReport` → `build/reports/kover/html/` |
| Dokka (site API reference) | `./gradlew dokkaGeneratePublicationHtml` → `build/dokka/html/` |
| Demo: desktop | `./gradlew :composeApp:run` (`:composeApp:hotRunDesktop` for hot reload) |
| Demo: Android APK | `./gradlew :androidApp:assembleDebug` |
| Demo: iOS framework | `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64` |
| E2E smoke (Appium; app built, device running) | `cd e2e && npm run e2e:android` / `npm run e2e:ios` (see `e2e/README.md`) |
| Docs site | `cd docs/site && npm ci && npm run build` (the build regenerates the search index), `npm run dev` → http://localhost:5173 |

Trust Gradle over IDE diagnostics: the IDE shows false positives for KMP. Prefer module-scoped tasks over root-wide
ones. **Agents run Gradle through `.claude/scripts/gradlew-serial`** (same arguments as `./gradlew`). It serializes builds
per checkout, so parallel subagents don't collide. Humans can keep using `./gradlew`.

## Testing policy

Tests use **Kotest FunSpec** (`test("…") { }`, `shouldBe`, `shouldThrow`, no `@Test`) in `commonTest` (core) and
`src/test` (ksp). Use the test doubles in `quo-vadis-core/src/commonTest/.../navigation/` (`FakeNavigator`,
`FakeNavRenderScope`, `NavigationTestDsl`). They're test-only, not public API. Unit-test tree operations,
navigator behaviour, result passing, lifecycle transitions, registries, DSL config and every KSP validation rule
(positive and negative cases). Don't write tests that only restate the implementation. Load `kmp-testing`.

Navigation flows of the demo app are covered by the Appium suite in `e2e/`. Add a spec when a change adds a key flow or
fixes a bug only visible in the running app; controls that specs use get a tag in `DemoTestTags.kt`. Load `appium-e2e`.

## Agent harness

Agents live in [.claude/agents](.claude/agents) and skills in [.claude/skills](.claude/skills). Each agent's model is
set by the `model:` alias in its frontmatter. The aliases are pinned to 5.5 ids in `.claude/settings.json`.

| Agent | Model | Role |
|---|---|---|
| `architect` | Opus 5.5 | Orchestrator: HITL requirements, API design decisions, plans in `plans/`, delegation, phase sign-off, releases and deploys. Never writes code |
| `developer-pro` | Opus 5.5 (high effort) | **Only** genuinely complex work that `developer` would likely get wrong (tree/lifecycle/animation invariants, KSP generator redesigns), or tasks `developer` failed twice |
| `developer` | Opus 5.5 (medium effort) | Multi-file or multi-module implementation, KSP processors/validation, renderers, predictive back, non-obvious bugs |
| `developer-lite` | Sonnet 5.5 (medium effort) | Fully specified, pattern-following tasks (≤3 files, one module, no design decisions): tests from given cases, demo screens copying an existing one, renames, KDoc. Also **all e2e work** (Appium specs, page objects and helpers in `e2e/**`, suite runs and debugging) |
| `docs-writer` | Sonnet 5.5 | Documentation updates: `docs/*.md`, `README.md`, `CHANGELOG.md` entries, KDoc wording and `docs/site` page content, kept in sync with the source code; builds the site |
| `explorer` | Haiku 5.5 | Read-only codebase research for the architect |
| `reviewer` | Sonnet 5.5 | Read-only review of changes (correctness, public API/binary compatibility, rules above, tests) |
| `app-verifier` | Haiku 5.5 | Runs the Appium suite (`e2e/`) and ad-hoc Appium specs against the demo app on the Android emulator and iOS Simulator; reports evidence and never edits app code |
| `android-verifier` | Haiku 5.5 | Checks the demo with the `android` CLI where Appium can't: logcat, process death, foldable layouts, recordings; also starts the Desktop demo. Reports evidence and never edits code |

Work items (tasks, bugs, backlog, status) are tracked in Plane, project `QUOVA`, through the `plane` MCP server and the
`plane-tasks` skill. The architect creates and updates them; workers report such items instead of writing to Plane.
`plans/` stays the source of truth for plans and briefs.

Project skills: `plane-tasks`, `implementation-plan`, `kmp-verify`, `kmp-testing`, `kmp-feature-mvi`, `appium-e2e`,
`quo-vadis-internals`, `docs-site`, `android-app-verify`, `ios-sim-verify`. User-invoked workflow skills: `/release <version>`, `/publish-local`,
`/docs-deploy`, `/commit`. Official Google skills (installed with `android skills add --agent=claude-code
--project=. <id>`): `android-cli`, `jetpack-compose-performance`.

Workers report back with a short summary: changed files, verification commands with results, and open issues.
Workers never delegate further. Several workers can run **in parallel**: up to 3 code-writing workers, any number of
read-only ones, and one user per device (Android emulator; iOS Simulator) at a time. Workers edit only the files in
their brief and never run state-changing git in the shared tree. On request, the architect can isolate a worker in a
git worktree. That worker commits on its own branch and the architect merges it. The architect tracks every running
worker on the plan's Dispatch board.
