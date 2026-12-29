---
name: kmp-verify
description: Verification ladder for Quo Vadis - which Gradle tasks to run (core JVM tests, KSP tests, iOS compile/tests, detekt, demo app builds, Dokka, full CI-equivalent check), in what order, and how to read failures. Use after any Kotlin/Gradle change and before reporting a task as done.
---

# Verification ladder (Quo Vadis)

Run the **narrowest** step that covers your change, then climb only as far as the change requires. Run from the
repo root and always use module paths.

**Agents always call Gradle through `.claude/scripts/gradlew-serial`.** It takes the same arguments as `./gradlew`
and holds a per-checkout lock, so parallel workers queue instead of fighting over build outputs and starting extra
8 GB daemons. `another agent is building; waiting for build lock…` is normal. Each worktree has its own lock.

| Step | When | Command |
|---|---|---|
| 1a. Core JVM tests (fastest; compiles common + desktop) | Any change in `quo-vadis-core` | `.claude/scripts/gradlew-serial :quo-vadis-core:desktopTest` |
| 1b. KSP tests | Any change in `quo-vadis-ksp` or `quo-vadis-annotations` | `.claude/scripts/gradlew-serial :quo-vadis-ksp:test` |
| 1c. Other modules | `quo-vadis-core-flow-mvi`, demo modules | `.claude/scripts/gradlew-serial :<module>:compileKotlinDesktop` (+ its tests if it has any) |
| 2. iOS compile | Changes to `commonMain`/`appleMain`/`iosMain`, expect/actual, new APIs used from common code | `.claude/scripts/gradlew-serial :<module>:compileKotlinIosSimulatorArm64` |
| 3. Android host tests | Android-specific code (`androidMain`, predictive back on Android) | `.claude/scripts/gradlew-serial :quo-vadis-core:testAndroidHostTest` |
| 4. Generated code end-to-end | KSP generator/validation changes, annotation changes, public API changes | `.claude/scripts/gradlew-serial :composeApp:compileKotlinDesktop` (runs KSP over the demo + feature modules) |
| 5. Detekt | Before reporting any Kotlin change | `.claude/scripts/gradlew-serial :<module>:detektCommonMainSourceSet` (KSP: `:quo-vadis-ksp:detektMainSourceSet`) or root `detekt` |
| 6. Demo apps | Renderer/demo/manifest/DI changes | `:androidApp:assembleDebug`, `:composeApp:linkDebugFrameworkIosSimulatorArm64` |
| 7. iOS tests | End of phase for core changes | `.claude/scripts/gradlew-serial :quo-vadis-core:iosSimulatorArm64Test` |
| 8. CI equivalent | End of phase / before sign-off | `.claude/scripts/gradlew-serial check detektReportMerge --continue`, then `.claude/scripts/gradlew-serial assembleDebug linkDebugFrameworkIosArm64` |
| 9. Docs | KDoc/public API changes before a release | `.claude/scripts/gradlew-serial dokkaGeneratePublicationHtml` |

Combine tasks into one invocation when you need several, e.g.
`.claude/scripts/gradlew-serial :quo-vadis-core:desktopTest :quo-vadis-ksp:test`.
Single spec: `.claude/scripts/gradlew-serial :quo-vadis-core:desktopTest --tests "com.jermey.quo.vadis.core.navigation.core.TreeMutatorPushTest"`
(Kotest specs are filtered by class name with `--tests`).
`--tests` has no effect on `iosSimulatorArm64Test`: it always runs every spec.

## Facts and pitfalls

- **Trust Gradle, not IDE diagnostics:** KMP shows false IDE errors.
- The Gradle plugin is an **included build**. Changes in `quo-vadis-gradle-plugin/` are picked up by the next
  demo build. Verify with step 4.
- Detekt has per-module baselines (`detekt-baseline.xml`). New code must not add entries. Fix the issue instead.
  If a suppression is truly justified, use a targeted `@Suppress("RuleName")` with a reason, and say so in your report.
- Never run `clean` or stop the Gradle daemons. Other workers may be building at the same time. Stale outputs are
  almost never the real cause; read the first error first. Configuration cache is on. If a build fails only with a
  configuration-cache error, retry once with `--no-configuration-cache` and report it.
- KSP errors show up as `e: [ksp] …` lines. Read the message, because it usually names the annotated symbol.
- Test reports: `<module>/build/reports/tests/<task>/index.html`. XML in `<module>/build/test-results/<task>/`.
- Use `--console=plain -q` to keep output short. When a build fails, look for the first `e: file://…` line or
  `FAILED`.
- For on-device flow checks, see `appium-e2e`. For device logs and builds, see `android-app-verify` and `ios-sim-verify`.

## Reporting

Always report each command you ran with PASS/FAIL. On FAIL, include the first relevant error lines (not the whole
log).
