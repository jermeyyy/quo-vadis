---
name: kmp-testing
description: How Quo Vadis writes tests - Kotest FunSpec in commonTest (core) and src/test (ksp), what is worth testing, FakeNavigator / FakeNavRenderScope / NavigationTestDsl test doubles, testing TreeMutator operations, lifecycle, results, registries and KSP validation rules, and how to run a single spec. Use when adding or fixing tests.
---

# Testing (Quo Vadis)

## What to test

Test logic that is **easy to get wrong**: `TreeMutator` operations (push/pop/popTo/switchTab/pane navigation,
including nested Tab-in-Pane and modal cases), `TreeNavigator` behaviour and `StateFlow` emissions, back handling
and `canNavigateBack`, result passing (`navigateForResult` / `navigateBackWithResult`, cancellation),
`LifecycleAwareNode` transitions and destroy callbacks, registries and the DSL config (incl. cross-module
composition), deep-link matching, and **every KSP validation rule** (one accepted and one rejected input, plus the
error text). Skip tests that restate the implementation or check constants.

## Layout and style

- Core: `quo-vadis-core/src/commonTest/kotlin/com/jermey/quo/vadis/core/<area>/<Subject>Test.kt` (areas:
  `navigation/core`, `navigation/internal/tree[/operations|/result]`, `navigation/node`, `compose/…`, `dsl`).
  `desktopTest/` only for JVM-specific checks.
- KSP: `quo-vadis-ksp/src/test/kotlin/com/jermey/quo/vadis/ksp/<area>/` (`validation/ValidationEngine*Test`,
  `extractors/…`, `models/…`).
- **Kotest FunSpec**, no `@Test`:

```kotlin
class SomethingTest : FunSpec({
    test("navigate pushes onto the active stack") {
        // arrange: build a tree (node constructors or NavigationTestDsl), act, assert
        actual shouldBe expected
    }

    context("nested tabs") {
        test("pop inside the active tab only affects that tab") { /* … */ }
    }
})
```

Copy the shape of the closest existing spec: `navigation/core/TreeMutator{Push,Pop,Tab,Pane,BackHandling,EdgeCases}Test`,
`navigation/internal/tree/operations/*`, or `ksp/validation/ValidationEngine*Test`.

- Assertions: `shouldBe`, `shouldNotBe`, `shouldBeInstanceOf<T>()`, `shouldThrow<T> { }`, `shouldBeNull()`,
  collections matchers. Use descriptive test names ("navigate pushes onto the active stack").
- Test doubles (commonTest of `quo-vadis-core/.../navigation/`): `FakeNavigator`, `FakeNavRenderScope`
  (`withFakeNavigator()`), `FakeSaveableStateHolder`, `EmptyScreenRegistry`, plus `navigation/testing/NavigationTestDsl`.
  Reuse and extend them; don't introduce a mocking library. They're **test-only**, not public API.
- Internal APIs: opt in with `@file:OptIn(InternalQuoVadisApi::class)`.
- Coroutines: `kotlinx-coroutines-test` (`runTest`, `advanceUntilIdle`) inside the Kotest test body when flows or
  suspend APIs are involved.

## Running

- Core spec: `.claude/scripts/gradlew-serial :quo-vadis-core:desktopTest --tests "<fqcn>"`
- KSP spec: `.claude/scripts/gradlew-serial :quo-vadis-ksp:test --tests "<fqcn>"`
- iOS: `.claude/scripts/gradlew-serial :quo-vadis-core:iosSimulatorArm64Test`
  (runs every spec; `--tests` has no effect there). Kotest specs run on iOS only in modules that apply the `ksp` and
  `kotest` Gradle plugins, which generate the entry point. Without them the task finds no tests.
- Coverage: `.claude/scripts/gradlew-serial koverHtmlReport` → `build/reports/kover/html/index.html`
