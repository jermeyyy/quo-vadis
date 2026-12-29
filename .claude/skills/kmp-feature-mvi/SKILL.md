---
name: kmp-feature-mvi
description: How to add or extend a screen in the Quo Vadis demo app - @Destination/@Stack hierarchy, @Screen composable, FlowMVI NavigationContainer or SharedNavigationContainer (State/Intent/Action), Koin annotations wiring, Home card and test tags. Use when creating or modifying demo screens, destinations, containers or demo feature modules.
---

# Demo screens with Quo Vadis + FlowMVI + Koin

Always copy the shape of the closest existing screen:

| You need | Copy |
|---|---|
| Plain screen, local state | `composeApp/.../demo/ui/screens/process/` |
| Screen with an MVI container | `BackHandlerDemoScreen.kt` + `backhandler/BackHandlerDemoContainer.kt` |
| Loading/content/error state, repository | `feature1/.../profile/` (contract, container, screen, repository) |
| Navigation with a result | `feature1/.../resultdemo/` |
| State shared by all tabs of a container | `composeApp/.../screens/tabs/` (`DemoTabsContainer`, `TabsDemoWrapper`) |
| A tab contributed by another module | `feature3/` (`ShowcaseTab`) |

`composeApp/...` stands for `composeApp/src/commonMain/kotlin/com/jermey/navplayground/`. Background:
`docs/FLOWMVI-KOIN.md` and `docs/ANNOTATIONS.md`; library behaviour is in the `quo-vadis-internals` skill.

## 1. Destination

- Destinations that several modules open live in `navigation-api/src/commonMain/.../navigation/`; a feature's own API
  goes in its `feature*-api` module. Features never depend on other features, only on those API modules.
- One flow = one `@Stack` on a sealed `NavDestination` hierarchy, with a `@Destination(route = "…")` on each member.
  Arguments are constructor parameters with `@Argument`. A single screen can be a lone `@Destination` data object.
- Name it `*Destination` (tabs: `*Tab`). Set `@Transition` only when the default doesn't fit.

## 2. Container (MVI)

```kotlin
data class FooState(val text: String = "") : MVIState
sealed interface FooIntent : MVIIntent { data class Update(val text: String) : FooIntent; data object Close : FooIntent }
sealed interface FooAction : MVIAction

@Scoped
@Scope(NavigationContainerScope::class)
@Qualifier(FooContainer::class)
class FooContainer(
    @Provided scope: NavigationContainerScope,
) : NavigationContainer<FooState, FooIntent, FooAction>(scope) {

    override val store = store(initial = FooState()) {
        configure { name = "FooStore" }
        reduce { intent ->
            when (intent) {
                is FooIntent.Update -> updateState { copy(text = intent.text) }
                FooIntent.Close -> navigator.navigateBack()
            }
        }
    }
}
```

- State is an immutable `data class` (or sealed interface) and changes only through `updateState { }`.
- The container navigates through its `navigator`; the screen only sends intents.
- Launch long-running work in the container's `coroutineScope`. It is closed when the screen leaves the tree, so don't
  keep references to it elsewhere.
- Shared state for a `@Tabs`/`@Pane` container: extend `SharedNavigationContainer`, scope it to
  `SharedContainerScope`, create it in the `@TabsContainer` wrapper with `rememberSharedContainer` and pass it down
  through a `CompositionLocal`.

## 3. Screen

```kotlin
@Screen(FooDestination::class)
@Composable
fun FooScreen(
    modifier: Modifier = Modifier,
    container: Store<FooState, FooIntent, FooAction> = rememberContainer(qualifier<FooContainer>()),
) {
    val state by container.subscribe()
    …
}
```

- A destination with arguments is passed in as the `destination: FooDestination.Detail` parameter. Screens without a
  container take `navigator: Navigator = koinInject()`.
- Icon-only buttons need a `contentDescription` (the back arrow is always `"Back"`; the e2e suite finds it by that).
- Shared-element and enter/exit animations use `rememberTransitionScope()`; see `masterdetail/`.

## 4. Wiring

1. **Koin:** containers are found by `@ComponentScan`. A new package in `composeApp` needs a `@Module` with
   `@ComponentScan("<package>")` in `demo/DI.kt`, added to `NavPlaygroundKoinApp.kt`. `feature1` scans itself.
2. **New module:** `include(...)` in `settings.gradle.kts`, a dependency in `composeApp/build.gradle.kts`, the
   `quoVadis { useLocalKsp = true }` block, and its generated `<Module>NavigationConfig` added to
   `navigationConfig()` in `demo/DI.kt`. Forgetting the last one compiles, then fails at runtime.
3. **Entry point:** a `NavigationPatternCard` in `feature1/.../home/HomeScreen.kt` or an item in
   `NavigationBottomSheetContent.kt`.
4. **Test tags:** controls an e2e spec uses get a tag in `DemoTestTags.kt`, mirrored in `e2e/src/tags.ts`.

`demo/DI.kt`, `settings.gradle.kts` and `HomeScreen.kt` are hotspots: in a plan, give each to one task per wave.

## 5. Verify

- `.claude/scripts/gradlew-serial :composeApp:compileKotlinDesktop` runs KSP over the demo and the feature modules.
- `.claude/scripts/gradlew-serial :composeApp:desktopTest` checks the generated navigation and deep links.
- The demo must also build with the compiler plugin: add `-PquoVadis.backend=compiler`.
- Key flows get an Appium spec (`appium-e2e` skill).

## Done checklist

- [ ] Destination in the right API module, route set, arguments annotated
- [ ] Container scoped, qualified and covered by a `@ComponentScan`; a new module's config added in `demo/DI.kt`
- [ ] Reachable from Home or the menu
- [ ] No feature → feature dependency, no platform APIs in `commonMain`
- [ ] Verified with the commands above, detekt included
