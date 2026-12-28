# Plan 01: Dependency upgrade (November 2026)

## Overview
Quo Vadis has not been maintained since v0.5.2 (2026-03-31). The version catalog is ~8 months behind and Compose
Multiplatform is still on a pre-release (`1.11.0-alpha01`). Bring the toolchain, library dependencies, demo
dependencies and docs-site tooling to the latest **stable** releases (detekt: newest 2.x alpha, by user decision),
fix the resulting breakages and refresh version information in docs.

## Requirements (validated with user)
- Latest stable versions everywhere (as of 2026-11-22, Maven Central / Google Maven / Gradle):

  | Key (`libs.versions.toml`) | From | To |
  |---|---|---|
  | agp | 9.1.0 | 9.5.2 |
  | kotlin, kotlinStdlib | 2.3.20 | 2.4.21 |
  | composeMultiplatform (incl. `ui-backhandler`) | 1.11.0-alpha01 | 1.12.2 |
  | ksp, symbolProcessingApi | 2.3.4 | 2.3.14 |
  | kotlinx-coroutines | 1.10.2 | 1.11.0 |
  | kotlinx-serialization-json | 1.10.0 | 1.13.0 |
  | kotlinx-datetime | 0.7.1 | **removed** (unused) |
  | androidx-lifecycle (JetBrains) | 2.10.0 | 2.11.0 |
  | navigationevent (JetBrains) | 1.0.1 | 1.1.0 |
  | androidx-material3-windowsizeclass | 1.4.0 | 1.5.0 |
  | detekt | 2.0.0-alpha.2 | 2.0.0-alpha.6 (no stable 2.x; user approved pre-release) |
  | dokka | 2.1.0 | 2.3.0 |
  | kotlinpoet | 2.2.0 | 2.4.0 |
  | vanniktechMavenPublish | 0.35.0 | 0.37.0 |
  | koin | 4.2.0 | 4.2.2 |
  | koin-compiler-plugin | 0.4.1 | 1.2.3 (demo only, major) |
  | haze | 1.7.2 | 2.1.0 (demo only, major) |
  | coil | 3.4.0 | 3.6.3 |
  | ktor | 3.4.1 | 3.6.1 |
  | kotest | 6.1.9 | 6.2.7 |
  | kover | 0.9.8 | 0.9.11 |
  | android-compileSdk / targetSdk | 36 / 36 | 37 / 37 (minSdk stays 24) |
  | Gradle wrapper | 9.3.1 | 9.9.2 |
  | Unchanged (already latest stable) | activity 1.13.0, androidx.test ext 1.3.0 / runner 1.7.0 / core 1.7.0, security-crypto 1.1.0, flowmvi 3.2.1, junit 4.13.2 | |
- Demo-only majors (Haze 2, Koin compiler plugin 1.x) are migrated in this effort.
- Clean-ups: drop unused `kotlinx-datetime` from `quo-vadis-core-flow-mvi`; move hard-coded
  `androidx.compose.ui:ui-tooling(-preview):1.10.0` in `androidApp/build.gradle.kts` into the catalog (or align it
  with the Compose version); fix stale "Compose 1.9.0" comment in `composeApp/build.gradle.kts`.
- Docs version refresh: README badge + tech-stack table, `docs/site/src/data/constants.ts` (`KSP_VERSION`), stale
  `0.3.4` coordinates and "Kotlin 2.2.20+" on site pages, `docs/FLOWMVI-KOIN.md` requirements, CHANGELOG `[Unreleased]`.
- Docs-site npm dependencies to latest stable, deploy-pages workflow Node 20 → current LTS.
- Done = `check detektReportMerge --continue` + `assembleDebug linkDebugFrameworkIosArm64` green, Dokka builds,
  demo smoke-tested on Android emulator, Desktop and iOS Simulator. Commit locally; release is a separate step.

## Out of scope
- JVM bytecode target (stays 11), `minSdk` (stays 24), iOS deployment target (stays 18.2).
- Library version bump / release / push (later via `/release`, likely 0.6.0 because consumer minimums change).
- Pre-release versions (CMP 1.13 rc, Kotlin 2.5 RC, etc.), except detekt.
- Dropping `android.builtInKotlin=false` / `android.newDsl=false` opt-outs, unless AGP 9.5 forces it (then: BLOCKED → ask).

## Technical approach
- One owner for the catalog and Gradle wrapper (task 1.1): everything is bumped at once because Kotlin, Compose
  compiler, KSP, AGP and the Koin compiler plugin are coupled. Library modules are made green first; the demo
  (which needs the Koin compiler plugin and Haze migrations) follows in Phase 2. Between 1.1 and 2.1 the demo
  modules are allowed to be broken.
- The Gradle plugin included build reads the root catalog, so it's covered by 1.1.
- Detekt alpha.6 may rename rules or flag new issues: config renames are fixed in `config/detekt/detekt.yml`; new
  findings are fixed in code, **not** added to baselines (2.3). If a rule's semantics changed and fixes would be
  large, report it instead.
- Site tooling (1.2) is independent of Gradle and runs in parallel.

## Public API impact
- No intended source/API change in `quo-vadis-core`, `-annotations`, `-core-flow-mvi`, generated code or the Gradle
  plugin. Deprecation fixes must not change public signatures; if one is unavoidable → BLOCKED.
- **Consumer-facing requirement change:** published artifacts built with Kotlin 2.4.21 / CMP 1.12.2 / compileSdk 37,
  `api` deps bumped (`kotlinx-serialization-json` 1.13.0 in core; FlowMVI 3.2.1 / Koin 4.2.2 in flow-mvi).
  CHANGELOG `[Unreleased]` gets a "Changed – minimum requirements" entry.
- `-core-flow-mvi` no longer depends on `kotlinx-datetime` (was `implementation`, not exposed).
- **Gradle plugin fix:** per-target KSP tasks now depend on `kspCommonMainKotlinMetadata` (Gradle 9.9 / KSP 2.3.14
  rejected the implicit dependency). Additive; CHANGELOG "Fixed". User approved 2026-11-23.
- **Desktop consumers** must add `kotlinx-coroutines-swing` (no longer transitive with CMP 1.12 / lifecycle 2.11);
  the library does NOT ship it (user decision). Demo adds it; README/site/CHANGELOG note.
- **Breaking (platforms):** the `iosX64` target is removed from all modules, because Compose Multiplatform ≥ 1.11
  doesn't publish it. Intel-Mac iOS Simulator consumers must stay on 0.5.x. CHANGELOG "Removed" entry (task 2.2).

## Phases and tasks

### Phase 1: Toolchain + library modules — exit criteria: library modules build and test green on JVM, Android host and iOS compile; Gradle plugin builds; site builds on new tooling

#### 1.1 Bump catalog, wrapper and SDK; fix library fallout
- **Tier:** developer
- **Files:** `gradle/libs.versions.toml`, `gradle/wrapper/*` (+ `gradlew`, `gradlew.bat` via wrapper task),
  `gradle.properties` (only if a flag must change), `settings.gradle.kts` (foojay plugin version only),
  `androidApp/build.gradle.kts` (ui-tooling → catalog), `composeApp/build.gradle.kts` (stale comment only),
  `quo-vadis-core-flow-mvi/build.gradle.kts` (drop datetime), any source/build file under `quo-vadis-core/`,
  `quo-vadis-annotations/`, `quo-vadis-ksp/`, `quo-vadis-core-flow-mvi/`, `quo-vadis-gradle-plugin/` needed to fix
  compile errors, test failures or deprecations.
- **Depends on:** —
- **Parallel:** wave A (with 1.2)
- **Acceptance criteria:**
  - [ ] Catalog matches the table above; wrapper 9.9.2 (run `wrapper --gradle-version 9.9.2` and then once more so the scripts are regenerated)
  - [ ] Android SDK platform 37 available (install with the `android` CLI / sdkmanager if missing)
  - [ ] No public signature changes in published modules
  - [ ] Verify (all green): `:quo-vadis-core:desktopTest`, `:quo-vadis-core:testAndroidHostTest`, `:quo-vadis-ksp:test`,
        `:quo-vadis-core:compileKotlinIosSimulatorArm64`, `:quo-vadis-core-flow-mvi:compileKotlinDesktop`,
        `:quo-vadis-core-flow-mvi:compileKotlinIosSimulatorArm64`, plugin included build `build`
  - [ ] Report: new deprecation warnings left in place (if any) and any build-flag change

#### 1.2 Upgrade docs-site npm deps and Node LTS
- **Tier:** developer-lite
- **Files:** `docs/site/package.json`, `docs/site/package-lock.json`, site tool configs (`vite.config.*`,
  `tsconfig*.json`, `eslint.config.*`), `.github/workflows/deploy-pages.yml` (Node version only)
- **Depends on:** —
- **Parallel:** wave A (with 1.1)
- **Acceptance criteria:**
  - [ ] All deps on latest stable; where a major (Vite 8, TypeScript 7, ESLint 10) isn't supported by its plugins
        (e.g. typescript-eslint), use the newest compatible stable and report why
  - [ ] No page/component source changes beyond minimal config-driven fixes
  - [ ] Verify: `cd docs/site && npm install && npm run build && npm run lint`

### Phase 2: Demo migration, integration, docs — exit criteria: CI-equivalent green, Dokka builds, demo verified on 3 platforms, docs refreshed

#### 2.1 Migrate demo to Koin compiler plugin 1.2.3, Haze 2.1 and new deps
- **Tier:** developer
- **Files:** `composeApp/**`, `feature1/**`, `feature2/**`, `feature3/**`, `feature*-api/**`, `navigation-api/**`,
  `androidApp/**` (sources + build files); catalog only for artifact-coordinate renames (report them)
- **Depends on:** 1.1
- **Parallel:** wave A (with 2.2)
- **Acceptance criteria:**
  - [ ] Koin compiler plugin 1.2.3 configured (DSL changes e.g. `koinCompiler {}`), DI graph works at runtime
  - [ ] Haze 2.x API migration (MainTabsUI, NavigationMenuScreen, feature1 explore screens/components, glassmorphism)
        keeps the same visual effect
  - [ ] targetSdk 37 behaviour changes checked for the demo app (edge-to-edge, predictive back, etc.)
  - [ ] Phase 1 review leftover: remove the stale `@Suppress("DEPRECATION")` now on `iosArm64 { }` in `feature1/build.gradle.kts:45`
  - [ ] Verify: `:composeApp:compileKotlinDesktop`, `:androidApp:assembleDebug`, `:composeApp:linkDebugFrameworkIosSimulatorArm64`, `:composeApp:desktopTest` (if present)

#### 2.2 Refresh version info in docs and CHANGELOG
- **Tier:** docs-writer
- **Files:** `README.md` (badge, install snippets, tech-stack table), `docs/site/src/data/constants.ts`,
  `docs/site/src/pages/Features/DIIntegration/**`, `docs/site/src/pages/**/Multiplatform.tsx`, `docs/site/src/pages/**/Demo.tsx`,
  `docs/FLOWMVI-KOIN.md`, `CHANGELOG.md` `[Unreleased]`, `PUBLISHING.md`,
  `docs/site/src/components/PlatformSupportGrid/PlatformSupportGrid.tsx`
- **Phase 1 review leftovers:** stale `iosX64` mentions (README.md:579,653; PUBLISHING.md:256,329;
  PlatformSupportGrid.tsx:149; Multiplatform.tsx:215); `@FlowMVIDSL` in signature snippets in docs/FLOWMVI-KOIN.md:418,489
- **Depends on:** 1.1 (versions final), 1.2 (site tooling)
- **Parallel:** wave A (with 2.1)
- **Acceptance criteria:**
  - [ ] All user-visible versions match the catalog; `0.3.4` coordinates → `LIBRARY_VERSION`-based / 0.5.2
  - [ ] CHANGELOG `[Unreleased]`: "Changed" – dependency/toolchain upgrade incl. new consumer minimums; "Removed" – datetime dependency of flow-mvi
  - [ ] Verify: `cd docs/site && npm run build && npm run lint`

#### 2.3 CI-equivalent integration, detekt alpha.6 fallout, Dokka
- **Tier:** developer
- **Files:** `config/detekt/detekt.yml`, root `build.gradle.kts` (detekt/dokka/kover config only), source files with
  new detekt findings (any module), `*/detekt-baseline.xml` (only to **remove** stale entries)
- **Depends on:** 2.1
- **Parallel:** after 2.1
- **Acceptance criteria:**
  - [ ] detekt.yml: fix the alpha.6-rejected properties (`Deprecation>excludeImportStatements`,
        `SpacingAfterPackageDeclaration` → `SpacingAfterPackageAndImports`) and remove `'iosX64'` (line ~350)
  - [ ] `check detektReportMerge --continue` green; baselines not grown
  - [ ] `assembleDebug linkDebugFrameworkIosArm64` green
  - [ ] `dokkaGeneratePublicationHtml` builds
  - [ ] `koverHtmlReport` runs

## Verification at phase end
- Phase 1: reviewer on `git diff <phase-1 base>` (focus: no public API drift, build-flag changes, deprecation fixes).
- Phase 2: reviewer on phase diff; app-verifier smoke test: Android emulator, Desktop, iOS Simulator (launch, tabs,
  stack push/pop, back, pane, modal, deep link, Haze blur on tabs/explore, a FlowMVI/Koin screen). iOS swipe-back
  and Android predictive-back gestures → manual check by user.

## Risks & mitigations
- Koin compiler plugin 0.4 → 1.2 changes DSL/semantics → developer task with runtime check by app-verifier.
- Haze 2 API overhaul → visual check by app-verifier screenshots + user.
- AGP 9.5 may drop the `builtInKotlin=false` / `newDsl=false` opt-outs → BLOCKED → architect/user decision.
- detekt alpha.6 (built against Kotlin 2.4.10) vs Kotlin 2.4.21 → acceptable (same minor); if analysis crashes, report.
- Compose 1.12 behaviour changes in animations/shared transitions/predictive back → covered by core tests + device smoke.
- Consumer minimum versions rise → CHANGELOG entry; release as minor bump later.

## Phase 1 report (2026-11-22)
- Reviewer: APPROVE. No public API change (`@FlowMVIDSL` removal is source/binary neutral). Minor findings routed
  to 2.1 / 2.2 / 2.3 above. Optional: `.gitattributes` for `*.bat eol=crlf` (pre-existing, out of scope).
- Verified: core desktopTest 1597 ✓, androidHostTest 1584 ✓, ksp test ✓, iOS arm64 + simulatorArm64 compile ✓,
  flow-mvi desktop + iOS compile ✓, core/flow-mvi/annotations assemble ✓, POM generation ✓, gradle plugin build ✓,
  site build + lint ✓ (4 warnings).

## Phase 2 report (2026-11-23)
- Tasks: 2.1 demo migration (+ plugin KSP wiring fix, coroutines-swing), 2.2 docs/CHANGELOG (+3 follow-ups),
  2.3 CI-equivalent + detekt alpha.6 + Dokka (flow-mvi now aggregated), 2.4 Android compose resources
  (`androidResources { enable = true }`, reflection workaround removed).
- Verified: `check detektReportMerge` ✓, `assembleDebug linkDebugFrameworkIosArm64` ✓, dokka ✓, kover ✓, CC reuse ✓.
  Reviewer APPROVE. iOS smoke ✓ (incl. swipe-back). Android smoke partial ✓ (launch, tabs, blur, Explore, Profile).
  Desktop launch ✓ (no visual evidence).
- **Accepted by user without verification** (to cover at release smoke test): Android detail push/back,
  Master-Detail, Process Flow, modal, pane, result return, root back, predictive-back gesture; Auth Flow
  "Something got tangled" message seen once after a mis-tap; Desktop visuals; iOS bottom-bar blur visibility.
- Follow-ups (not in this plan): 4 stale entries in `quo-vadis-core/lint-baseline.xml`; docs-site 4 react-hooks
  lint warnings; TypeScript 7 once typescript-eslint supports it; AGP 9.5 deprecations (`android.builtInKotlin=false`,
  `android.newDsl=false`, `org.jetbrains.kotlin.android` in androidApp); Material3 deprecations in the demo;
  Koin compiler plugin verified only up to Kotlin 2.4.20; optional `.gitattributes` for `gradlew.bat` CRLF.

## Open questions
- Next release number (0.6.0 suggested) – user, at release time.

## Status
| Task | Tier | Status | Notes |
|---|---|---|---|
| 1.1 | developer | done | ui-tooling 1.12.1 in catalog; @FlowMVIDSL removed from 4 top-level fns (no-op under Kotlin 2.4, KT-81567); AGP 9.5 deprecation warnings for gradle.properties flags + kotlin.android plugin noted |
| 1.3 | developer | done | Remove iosX64 from all modules (CMP ≥1.11 has no iosX64). User decision 2026-11-22 |
| 1.2 | developer-lite | done | TS 7 deferred until typescript-eslint supports it; 4 lint warnings in TableOfContents/SearchModal left as follow-up |
| 2.1 | developer | done | + plugin KSP wiring fix, coroutines-swing (demo) |
| 2.2 | docs-writer | done | README tech-stack table fully refreshed; PUBLISHING iosX64 tasks removed |
| 2.3 | developer | done | |
| 2.4 | developer | done | Android compose resources (added after the Android smoke test failed) |

## Dispatch board
Phase 1 base: `f39adfd`
| Wave | Task | Agent (tier) | Agent id | Isolation | Status | Started | Result |
|---|---|---|---|---|---|---|---|
| A | 1.1 | developer (Opus) | a3c8e75f8df3b46f7 | shared | done | 2026-11-22 | DONE · all verify PASS · open: CMP ≥1.11 dropped iosX64 → compileKotlinIosX64 fails; detekt alpha.6 rejects 2 config props (→2.3) |
| B | 1.3 | developer (Opus) | aee2241301d53db84 | shared | done | 2026-11-22 | DONE · iosX64 removed (10 modules); core/flow-mvi compileSdk+minSdk now read from the catalog; assemble, iOS, desktopTest 1597, androidHostTest 1584, POM all PASS. Leftover for 2.3: config/detekt/detekt.yml:350 'iosX64' |
| — | Phase 1 | — | — | — | committed `b852a72` | 2026-11-22 | user sign-off ✓ |
| P2-A | 2.1 | developer (Opus) | a30018367f8e3d256 | shared | done | 2026-11-22 | Phase 2 base: `b852a72`. Haze 2 (haze-materials → haze-blur + haze-blur-materials) + Koin 1.2.3 (no source change). Plugin: `withType<KspAATask>` → dependsOn kspCommonMainKotlinMetadata. coroutines-swing in composeApp desktopMain. All demo builds + core 1597 / ksp 41 tests + CC reuse + desktop smoke PASS |
| P2-B | 2.3 | developer (Opus) | adc06966c9b08aa10 | shared | done | 2026-11-23 | DONE · check+detektReportMerge, assembleDebug+linkIosArm64, dokka (now incl. flow-mvi), kover all PASS · 3 detekt.yml migrations · 2 LongMethod splits in feature1 · @Suppress RememberInComposition in ComposableCache.kt (Compose 1.12 lint; reviewer to confirm) · follow-up: 4 stale quo-vadis-core lint-baseline entries |
| P2-V | review | reviewer (Sonnet) | a153c24dcdc578b65 | — | done | 2026-11-23 | APPROVE · plugin wiring OK (test KSP tasks fine, no cycles, CC-safe, KspAATask in KSP 2.3.4+2.3.14) · ComposableCache suppression = false positive · Haze equivalent · 3 doc MINORs → 2.2 follow-up #3 · nit `contains("Test")` left as-is (mirrors existing filter) |
| P2-V | verify | app-verifier (Haiku) | abcbd3f5ba153e461 | Android emulator + Desktop (released) | FAIL | 2026-11-23 | Android crash at launch: MissingResourceException (feature1 logo.jpg); APK has 0 composeResources entries; suspect the reflection "TEMPORARY WORKAROUND" in feature1/build.gradle.kts no longer works with AGP 9.5. Desktop launched OK (Koin 24 defs, no dispatcher error); screenshots blocked (no Screen Recording permission) |
| P2-C | 2.4 | developer (Opus) | aaea36ab2b1062276 | shared + emulator (released) | done | 2026-11-23 | DONE · root cause: KMP android-library modules need `androidResources { enable = true }` (CMP 1.12 plugin wires the assets itself); reflection workaround removed in feature1 + composeApp; APK has composeResources; launch OK; detekt + assembleDebug + linkIosArm64 PASS |
| P2-V2 | verify | app-verifier (Haiku) | a21c537fa8b106111 | Android emulator (released) | partial | 2026-11-23 | PASS: launch, top/bottom bar blur, all 5 tabs, Explore images + frosted overlays, Profile, result picker opens. NOT DONE (emulator offline; com.jermey.tasker being driven concurrently): detail push/back, Master-Detail, Process Flow, modal, pane, result return, root back. Observed once: Auth Flow "Something got tangled" after mis-tap (unconfirmed) |
| P2-V | verify | app-verifier (Haiku) + architect | a6ebaa583fc91587b | iOS Simulator (released) | done | 2026-11-23 | build/install/cold launch PASS (verifier); architect drove the iPhone 17 Pro sim: tabs, Explore images (Ktor Darwin) + frosted card overlays, top-bar blur, detail push, left-edge swipe-back pop, Profile (FlowMVI/Koin) PASS. Bottom-bar blur not conclusive (content doesn't visibly pass under the bar; Haze call mapping is 1:1) |
| P2-B | 2.2b | docs-writer (Sonnet) | aebdf5e3a6d19305d | shared | done | 2026-11-23 | DONE · README + codeExamples.ts manual snippet uses lazy withType wiring (a)+(b); site build PASS; snippet not compiled → reviewer to check |
| P2-A | 2.2 | docs-writer (Sonnet) | aebdf5e3a6d19305d | shared | done | 2026-11-23 | DONE · Fixed entry + desktop swing note (README, Multiplatform, GettingStarted) · site build PASS. TODO after 2.1: the manual KSP config snippet (README ~168, codeExamples.ts manualKspConfiguration) must mirror the plugin's new wiring | 2026-11-22 | DONE · site build PASS, lint 4 known warnings · iosX64 grep clean · CHANGELOG Changed/Removed(Breaking) |
| A | 1.2 | developer-lite (Sonnet) | a83247bfeeb492160 | shared | done | 2026-11-22 | DONE · build+lint PASS · TS held at 6.0.3 (typescript-eslint peer <6.1), Node 26 LTS, 4 new hook-lint rules → warn |
