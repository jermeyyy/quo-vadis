# Plan 02: Compiler plugin backend

## Overview

Add a K2 compiler plugin that generates `<Prefix>NavigationConfig` and `<Prefix>DeepLinkHandler` from the existing
annotations during normal compilation. Modules choose it instead of KSP. KSP stays the default. The implementation is
new, and the `compiler-plugin` branch ([PR 40](https://github.com/jermeyyy/quo-vadis/pull/40)) is reference only.
Annotation semantics are in `docs/ANNOTATIONS.md`, runtime config in `docs/DSL-CONFIG.md`.

## Requirements

From Karol (2026-12-28):

- Build the compiler plugin from scratch. The earlier branch may be consulted.
- Analyze and decompose first, create the tasks in Plane, then implement step by step.
- Dependency versions may need updating first. That is separate work, and this plan starts on top of it.

Assumed, not yet confirmed:

- KSP keeps working and stays the default. The plugin is opt-in and marked experimental.
- Switching backends needs no source change: same annotations, same generated names and package, same behaviour.
- Targets are the library's current ones: Android, Desktop JVM and iOS.

## Out of scope

- Removing or deprecating KSP.
- Automatic multi-module discovery (`@NavigationRoot`, `navigationConfig<T>()`) from the old branch. Done later in
  another way, see "Multi-module discovery".
- Mixing both backends in one module. It is a build error.
- JS and Wasm targets.

## Analysis

### What KSP produces today

`<Prefix>NavigationConfig` (object, package `com.jermey.quo.vadis.generated`) holds a lazy `navigationConfig { }` DSL
config for containers, scopes, transitions and modals. Screens, container wrappers and pane roles are `when` blocks.
`<Prefix>DeepLinkHandler` holds a route table with a factory per route, plus `createUri`. About 25 validation rules live
in `ValidationEngine` and the extractors. KSP runs only on `commonMain`.

### What the old branch teaches

It is about 7,300 lines of plugin code plus tests, for the older feature set. It lacks `@Modal`, `isDefault` on
tabs and `@Tabs` arguments.

| Seen there | What this plan does |
|---|---|
| Whole registries built as IR trees (`DeepLinkHandlerIrGenerator` 1,030 lines, `ContainerRegistryIrGenerator` 802) | Runtime logic moves into `quo-vadis-core` as ordinary tested Kotlin. IR only emits data and calls |
| Handled Compose already having transformed screen functions | Run before Compose with `-Xcompiler-plugin-order` |
| Copy of the plugin module for Kotlin/Native | Not needed: Kotlin 2.5.0's `KotlinCompilerPluginSupportPlugin` has a single artifact |
| Golden IR files were committed empty | Tests run the compiled config and compare behaviour with KSP |
| Consumers in this repo resolved the published plugin | Local project switch, as `useLocalKsp` does for KSP |
| Extra features (aggregation, registry, call rewriting) mixed in | Parity first |

### Findings that shape the design

1. **Annotation retention.** `@Destination`, `@Screen`, `@Pane`, `@PaneItem`, `@Modal` and `@Argument` have `SOURCE`
   retention, so they are invisible to a module that consumes them. Cross-module `@TabItem` needs them: move to `BINARY`.
2. **Incremental compilation loses destinations.** Confirmed in the spike below. Incremental compilation was turned off
   for Kotlin JVM tasks in modules that use this backend. B2 solved it, see "Incremental compilation".
3. **IDE.** Running third-party compiler plugins in the IDE needs a registry option, and from 2026.3 special manifest
   attributes ([Kotlin Slack](https://slack-chats.kotlinlang.org/t/34271519/has-there-been-any-movement-towards-some-kind-of-ide-compile)).
   Without them the generated objects can show as unresolved although the build passes. The old docs promised better IDE
   support. Solved in QUOVA-48, see "IDE support".
4. **Existing KSP differences** the parity tests will meet:
   - `@Pane` declares `PopUntilScaffoldValueChange` as its default `backBehavior`, but KSP omits it and the builder then
     falls back to `PopLatest`.
   - A `@PaneItem` that isn't a `data object` silently gets no root (KSP writes a TODO comment).
   - A pane without a primary role generates `PaneRole.SECONDARY`, which doesn't exist in core (`Supporting`).
   - Deep link routes with a parameter never match in the generated handler. `buildRegex()` calls `Regex.escape(pattern)`,
     which wraps the whole pattern in `\Q…\E`, and then looks for `\{param\}`, which isn't there. Confirmed on the JVM by
     running the same code: `home/detail/{id}` doesn't match `home/detail/42`.
   - Query placeholders whose name differs from the parameter (`?q={query}`) and defaults of non-null arguments
     (`page: Int = 1`) are documented on `@Argument`, but the KSP handler ignores both. A malformed number throws.
   - The KDoc of `@Destination` documents a `paneRole` parameter that doesn't exist. KSP still tries to read it.
   The plugin follows the annotation contract. The KSP fixes are a separate task (B3).

### Spike results (task 1.1, 2026-12-28)

Throwaway KMP project: Kotlin 2.5.0, Compose runtime 1.13.0, Gradle 9.3.1. The plugin declares one object in FIR and
fills a `@Composable` dispatch function in IR.

| Question | Result |
|---|---|
| Is the generated object usable from `commonMain` and `jvmMain`? | Yes, when declared only in the session without `dependsOn` dependencies |
| Can IR emit plain calls to `@Composable` functions? | Yes, with `-Xcompiler-plugin-order=<ours>>androidx.compose.compiler.plugins.kotlin`. Screens ran and `remember` worked |
| And after Compose? | No. The backend crashes: "No argument for parameter ... `$composer`" |
| Incremental JVM build after editing a `commonMain` file | Correct: new and changed screens were present |
| Incremental JVM build after editing only a `jvmMain` file | **Wrong: build passes, config is empty.** It stays empty on the next build too |
| Same edits with `incremental = false` | Correct |
| Kotlin/Native | Yes, with the same plugin artifact: `iosArm64` compiles, and a `linuxX64` executable links and prints the right screens. Linking for iOS needs macOS |

### Incremental compilation (B2, 2026-12-29)

Kotlin 2.5.0 allows it. An incremental build only passes affected files to the compiler, so the plugin saw a part of the
module and wrote an incomplete config. Kotlin has a hook for this: files reported with
`ICFileMappingTracker.recordSourceReferencedByCompilerPlugin` are added to each later incremental build. FIR's
`getSymbolsByPredicate` calls it too. The plugin calls it in IR instead, for exactly the files that the model reads.

Checked with a multiplatform project (Gradle 9.9.4) that has annotations in `commonMain` and `desktopMain`:

| Question | Result |
|---|---|
| Is the config complete after editing, adding and removing destinations in both source sets? | Yes. Without the hook, the same tests fail |
| Random edits compared with clean builds | Same classes and config, except after moving a file to a platform source set (see below) |
| What does a platform-only edit compile? | If common files have annotations: the whole module, because Kotlin rebuilds it when any common file is compiled (KT-62686). Otherwise only the affected and the annotated files |
| And with `kotlin.jvm.enableIncrementalCompilationOfCommonSources=true`? | Only the affected and the annotated files, always |
| A changed `@Tabs` name in a dependency | Picked up, because the item's file refers to the class |
| A changed `transition` property of a custom transition in a dependency | Missed at first: the build passed and the app failed with `NoSuchMethodError`. The plugin now records a lookup for it |
| Only the classpath changes, and no file is affected | **The plugin isn't called.** Fine today, because the model only depends on annotated files. Anything read from the classpath itself needs a compiler plugin option, which makes Kotlin rebuild the module |
| A file moves from a common to a platform source set | Kotlin 2.5.0 can lose its classes, also in a project without any compiler plugin. Not fixable here, documented |

Not done: an index of destinations from earlier builds, so that annotated files aren't recompiled. It would keep
platform-only edits incremental by default, but the index can become stale. The Gradle plugin also doesn't turn on
Kotlin's option for common sources, because that is the app's decision.

### Multi-module discovery (B1, 2026-12-29)

Karol chose `withDependencies()` for both backends, with `+` kept. Each generated config lists the configs that the
compiler sees in the package `com.jermey.quo.vadis.generated`, and `withDependencies()` walks from module to module.

- **Why not only from the app, as `@NavigationRoot` did:** for a module behind an `implementation` dependency, the
  compiler sees the config on iOS but not on the JVM. The module between them sees it on both.
- **Listing the package** works through FIR's `symbolNamesProvider`. The IR plugin API only finds classes by name.
- **Incremental builds:** a new config in a dependency affects no file, so Kotlin wouldn't call the plugin. The Gradle
  plugin registers the names of the configs in the module's libraries as a task input. Kotlin rebuilds the module when
  that input changes, and only then.

### IDE support (QUOVA-48, 2026-12-29)

IDEs before 2026.3 load only bundled compiler plugins, unless `kotlin.k2.only.bundled.compiler.plugins.enabled` is off.
From 2026.3 (build 263) they also load a plugin whose manifest has `Kotlin-Compiler-Plugin-Since-Build` and, optionally,
`Kotlin-Compiler-Plugin-Until-Build` around the IDE's build number. Read from the Kotlin plugin of the IDEs, and tried
with a small project and the demo:

| IDE | Its Kotlin compiler | Result |
|---|---|---|
| IntelliJ IDEA 2026.3.2 | 2.5.0-ij263-78 | Resolved with the attributes, unresolved without them |
| IntelliJ IDEA 2026.2.5 | 2.4.20-ij262-52 | Resolved with the option off |
| Android Studio 2026.3.2 Canary 2 | 2.5 development build | Resolved with the attributes |
| Android Studio 2026.2.3 Patch 1 | 2.4 development build | Resolved with the option off |

The attributes alone weren't enough:

- **Modules with several targets** got no plugin for `commonMain`. The IDE reads its compiler arguments from the
  metadata compilation `main`, so the Gradle plugin now adds the plugin there too. Builds skip that compilation.
- **An inspection failed on the import**, because the generated package had no files in any library. `quo-vadis-core` now
  has an internal object in it.
- **The IDE keeps one plugin instance** while it creates many FIR sessions, so `DependencyConfigs` must not keep them.

The IDE only runs the FIR part. The range is one IDE release, because the next one contains another compiler. Extend it
when the Kotlin version changes, after checking the plugin with the new IDEs. JetBrains' DevKit for compiler plugins
can build variants for several IDE versions, but it is experimental and one range is enough for now.

## Technical approach

```
annotations ──► FIR: declares the two generated objects + local diagnostics
                 │
                 ▼
                IR: collect NavigationModel ─► module-wide checks ─► fill bodies ─► Compose plugin ─► backend
                                                                       │
quo-vadis-core: GeneratedNavigationConfig, GeneratedDeepLinkRegistry ◄─┘ (all runtime logic)
```

- **Runtime base classes in core**, `@InternalQuoVadisApi`: `GeneratedNavigationConfig` (registries, `buildNavNode`,
  `plus`, wrapper keys, pane roles) and `GeneratedDeepLinkRegistry` (matching, `resolve`, `handle`, `createUri`). The
  generated objects extend them and override a few abstract members.
- **FIR** declares the objects only in the root source set's session, so a KMP hierarchy doesn't declare them twice.
- **IR** builds a compiler-independent `NavigationModel` from the module, then emits straight-line builder calls and
  `when` dispatch to `@Composable` functions.
- **Diagnostics:** rules about one declaration are FIR checkers. Rules across declarations (duplicate routes, missing
  `@Screen`, cyclic tabs) run on the `NavigationModel` in IR, which sees every source set of the compilation.
- **Gradle:** `quoVadis { backend = QuoVadisBackend.COMPILER }`, default `KSP`, and the `quoVadis.backend` property for
  switching a whole build. The KSP plugin is no longer required when the compiler backend is selected.

Rejected: generating source text from the plugin (that is KSP); overriding registries individually in IR (what made the
old branch large); replacing KSP in one step (compiler plugin APIs are unstable and tied to one Kotlin version).

## Public API impact

- New: Gradle `backend` option and property; artifact `quo-vadis-compiler-plugin`; internal-API runtime classes in core.
- Changed: retention of six annotations from `SOURCE` to `BINARY`. Source compatible.
- Generated code keeps its names, package and members.
- The plugin artifact works with the Kotlin version it was built for.
- Docs: new `docs/COMPILER-PLUGIN.md`, `README.md`, `docs/ANNOTATIONS.md`, `docs/ARCHITECTURE.md`, `CHANGELOG.md`, site page.

## Phases and tasks

### Phase 0: Prerequisite

- **0.1 Versions updated** in its own thread. Target Kotlin 2.5.0 with kctfork 0.16.0, which is built for it.

### Phase 1: Foundation (exit: an empty generated config compiles and is usable from `commonMain`)

| Task | Work | Files | Tier | Depends on |
|---|---|---|---|---|
| 1.1 Prove the risky parts | Throwaway spike on the target Kotlin: FIR-generated object, plugin order against Compose, incremental builds. Record results here | none kept | developer-pro (unknown compiler behaviour) | 0.1 |
| 1.2 Runtime support in core | `GeneratedNavigationConfig`, `GeneratedDeepLinkRegistry`, tests | `quo-vadis-core/.../core/codegen/` | developer | 0.1 |
| 1.3 Annotation retention | `BINARY` for the six annotations, changelog | `quo-vadis-annotations` | developer-lite | 0.1 |
| 1.4 Plugin module and test harness | Module, registrar, options, kctfork harness with Compose, detekt, publishing metadata | `quo-vadis-compiler-plugin`, `settings.gradle.kts`, `libs.versions.toml` | developer | 1.1 |
| 1.5 Declare generated objects | FIR extension for both objects | `compiler/fir` | developer-pro (KMP sessions) | 1.2, 1.4 |

### Phase 2: Generation (exit: every annotation behaves as with KSP on the JVM)

| Task | Work | Tier | Depends on |
|---|---|---|---|
| 2.1 Navigation model | Read all annotations from IR, including route and argument data | developer | 1.3, 1.5 |
| 2.2 Containers and registries | Stacks, tabs, panes, scopes, transitions, modals, pane roles, roots | developer | 2.1 |
| 2.3 Screens and container wrappers | `@Composable` dispatch, before Compose | developer-pro (Compose interplay) | 2.1 |
| 2.4 Deep links | Route factories with argument conversion, `createUri` | developer | 2.1 |
| 2.5 Tabs across modules | `@TabItem` whose `@Tabs` parent is in a dependency | developer | 2.2 |

### Phase 3: Diagnostics (exit: every `ValidationEngine` rule has an equivalent with tests)

| Task | Work | Tier | Depends on |
|---|---|---|---|
| 3.1 Checks on one declaration | Sealed containers, `@TabItem` and `@Modal` combinations, arguments, custom transitions | developer | 1.5 |
| 3.2 Checks across the module | Duplicate routes, missing or duplicate `@Screen`, `@Pane` without a primary pane (`PaneNode` requires one), default tab, cyclic or deep tabs, `apiModule` | developer | 2.1 |

### Phase 4: Integration (exit: demo runs on both backends)

| Task | Work | Tier | Depends on |
|---|---|---|---|
| 4.1 Gradle backend switch | `backend` option, main compilations only (a test compilation would generate a second, empty config), subplugin, plugin order, incremental setting, local project switch, functional tests | developer | 1.4 |
| 4.2 Parity tests | The same fixtures compiled with KSP and the plugin, behaviour compared | developer | 2.2–2.5 |
| 4.3 Demo on the compiler backend | All demo modules on Desktop, Android and iOS | developer | 4.1, 2.x |
| 4.4 CI | Build and test both backends | developer-lite | 4.3 |

### Phase 5: Release readiness (exit: a release can include the plugin)

| Task | Work | Tier | Depends on |
|---|---|---|---|
| 5.1 Documentation | Guide, limits (IDE, incremental, Kotlin version), changelog, site page | docs-writer | 4.3 |
| 5.2 Publishing | New artifact in the publish workflow, `publish-local.sh`, `PUBLISHING.md` | developer | 4.1 |

### Backlog

- **B1** Automatic multi-module config discovery. Done (QUOVA-28), see "Multi-module discovery".
- **B2** Incremental compilation for the compiler backend. Done, see "Incremental compilation" above.
- **B3** Fix the KSP differences listed in finding 4: deep links done, panes in review (QUOVA-30).

## Verification

Per task: `:quo-vadis-compiler-plugin:test`, `:quo-vadis-core:desktopTest`, `:quo-vadis-ksp:test` and detekt for touched
modules. Phase 4 adds demo builds for all targets. iOS linking needs macOS, so it is checked by CI.

## Risks

- Compiler APIs change with each Kotlin release → small FIR/IR surface, logic in core, one supported Kotlin version.
- Incremental builds drop destinations → B2, with functional tests that change both source sets (`IncrementalBuildTest`).
- Another plugin conflicts with ours (Koin's compiler plugin is in the demo) → covered by 4.3.
- Generated objects collide across KMP source sets → solved in the 1.1 spike, tested in 1.5.

## Status

| Task | Status | Plane |
|---|---|---|
| 0.1 | in review (PR 76), merged into this branch | QUOVA-8 |
| 1.1 | done | |
| 1.2 | done | QUOVA-11. Package is `core.codegen`, because the coverage filter skips `*.generated.*` |
| 1.3 | done | QUOVA-12 |
| 1.4 | done | QUOVA-13 |
| 1.5 | done | QUOVA-14 |
| 2.1–2.5 | done | QUOVA-15 to QUOVA-19 |
| 3.1, 3.2 | done | QUOVA-20, QUOVA-21 |
| 4.1 | done | QUOVA-22 |
| 4.2 | done | QUOVA-23. `GeneratedNavigationTest` in `composeApp` runs on both backends. QUOVA-49 added `BackendParityTest`, which compiles shared fixtures with both. The remaining differences are in `docs/COMPILER-PLUGIN.md` |
| 4.3 | done | QUOVA-24. The demo runs on Desktop, the Android emulator and the iOS Simulator |
| 4.4 | done | QUOVA-25 |
| 5.1 | done | QUOVA-26. `docs/COMPILER-PLUGIN.md` |
| 5.2 | done | QUOVA-27. The publish workflow already covers all root modules |
| B2 | done | QUOVA-29. Tested by `IncrementalBuildTest` |
