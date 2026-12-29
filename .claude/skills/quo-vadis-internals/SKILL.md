---
name: quo-vadis-internals
description: How the Quo Vadis library works inside - NavNode tree and TreeMutator operations, TreeNavigator, node lifecycle (LifecycleAwareNode), registries and NavigationConfig (KSP-generated or DSL), NavigationHost rendering pipeline, CompositionLocals, results, annotation semantics (@Stack/@Destination/@Screen/@Tabs/@TabItem/@Pane/@Modal/@Transition), the KSP pipeline (extractors → ValidationEngine → generators), FlowMVI containers and the Gradle plugin. Use before changing core, ksp, annotations or flow-mvi code.
---

# Quo Vadis internals

Paths are relative to `quo-vadis-core/src/commonMain/kotlin/com/jermey/quo/vadis/core/` unless stated. The long-form
docs are `docs/ARCHITECTURE.md`, `NAV-NODES.md`, `TREE-MUTATOR.md`, `NAVIGATOR.md`, `ANNOTATIONS.md`,
`DSL-CONFIG.md`, `TRANSITIONS.md` and `FLOWMVI-KOIN.md`. Where this skill and the code disagree, the code wins.

## Tree model (`navigation/node/`)

```
StackNode (root)
├── TabNode (MainTabs)
│   ├── StackNode (HomeTab) ── ScreenNode (Home), ScreenNode (Detail)
│   └── StackNode (ProfileTab) ── ScreenNode (Profile)
└── PaneNode (adaptive) ── StackNode (primary), StackNode (detail)
```

- `NavNode` is the sealed base, with a `key` (`NodeKey`) and a `parentKey`. Leaf `ScreenNode` holds a
  `NavDestination`. `StackNode` has an ordered child list (the back stack). `TabNode` has one stack per tab plus the
  active index. `PaneNode` has role-keyed stacks (primary/detail/…) and the focused pane. `ScopeKey` drives scoped
  navigation. Type checks are in `NavNodeTypeChecks.kt`.
- Nodes are **immutable** values. Every change produces a new tree via `TreeMutator`
  (`navigation/internal/tree/TreeMutator.kt`): `push`, `pop`, `popTo`, `switchTab`, `navigateToPane`, `popPane`, …
  These delegate to `internal/tree/operations/` (`PushOperations`, `PopOperations`, `TabOperations`,
  `PaneOperations`, `BackOperations`, `TreeNodeOperations`). Keys come from `NavKeyGenerator`.
- **Scope-aware push:** a destination whose class belongs to another container's scope (`ScopeRegistry`) is routed to
  that container's stack automatically. **Container-aware push:** pushing a `@Tabs`/`@Pane` destination builds the
  whole container subtree from `NavigationConfig.buildNavNode(...)`.

## Navigator (`navigation/navigator/`)

`Navigator` is the public interface. It exposes `state: StateFlow<NavNode>`, `currentDestination`,
`previousDestination`, `canNavigateBack` and `config: NavigationConfig`, and provides `navigate`, `navigateBack`,
`navigateAndClearTo`, `navigateAndReplace`, `navigateAndClearAll` (active stack only), `setRootDestination` (whole
tree), `handleDeepLink`, `getDeepLinkRegistry` and `updateState`. `PaneNavigator` adds pane operations and `BackPressHandler` handles back dispatch.
`TreeNavigator(config, initialState)` (`navigation/internal/tree/TreeNavigator.kt`) is the implementation. It works
together with `TreeDiffCalculator` + `LifecycleNotifier` (which nodes appeared or disappeared → lifecycle calls),
`TransitionManager`/`TransitionController` and `ScreenKeyCollector`. In the demo the navigator is created in
`composeApp/.../demo/DI.kt` from the generated config (`navigationConfig.buildNavNode(MainTabs::class, null)`).

Results (`navigation/result/`): a destination implements `ReturnsResult<T>`, the caller does
`navigator.navigateForResult(dest)` (suspends, returns `T?`, `null` when the destination is popped without a result),
and the callee calls `navigator.navigateBackWithResult(value)`. Bookkeeping lives in `NavigationResultManager`.

## Lifecycle (`navigation/navigator/LifecycleAwareNode.kt`, `node/LifecycleDelegate.kt`)

`ScreenNode`, `TabNode` and `PaneNode` are `LifecycleAwareNode`s:

```
[Created] → attachToNavigator() → [Attached] → attachToUI() → [Displayed]
                                     ▲                            │
                                     └──── detachFromUI() ◄───────┘
[Attached] → detachFromNavigator() → [Destroyed]   (fires addOnDestroyCallback callbacks)
```

`composeSavedState` keeps saveable state across UI detach. MVI containers and Koin scopes register destroy
callbacks to close themselves. Leaking a callback or skipping `detachFromNavigator` for a removed node is a bug
(see the "lifecycle callback leaks" fix in git history).

## Configuration and registries

`NavigationConfig` (`navigation/config/NavigationConfig.kt`) bundles `ScreenRegistry`, `ContainerRegistry`,
`TransitionRegistry`, `ScopeRegistry`, `ModalRegistry` and `DeepLinkRegistry` (`registry/`). Configs compose with `+`
(`CompositeNavigationConfig`, used for multi-module apps: each module's generated config is combined in the app).
You get a config in one of two ways:

- **KSP:** generates `<ModulePrefix>NavigationConfig` objects plus a deep-link handler per module.
- **DSL:** `navigationConfig { … }` (`dsl/NavigationConfigBuilder.kt`, with builders for stacks, tabs, panes and
  containers, and `Dsl*Registry` implementations).

## Rendering (`compose/`)

`NavigationHost(navigator, modifier, enablePredictiveBack = true, windowSizeClass = null)` reads the registries from
`navigator.config`. An overload takes explicit registries. It collects `state` and hands the tree to
`compose/internal/render/NavTreeRenderer`, which dispatches to `StackRenderer` (incl. `@Modal` draw-behind),
`TabRenderer`, `PaneRenderer` (adaptive with `WindowSizeClass`) and `ScreenRenderer`. `AnimatedNavContent` runs the
transitions. `AnimationCoordinator`, `PredictiveBackController`/`BackAnimationController` and `compose/internal/navback/`
handle gesture-driven back (Android 13+ predictive back, iOS swipe). `ComposableCache` and saveable state keep
screens alive across switches. CompositionLocals: `LocalNavigator`, `LocalScreenNode`, `LocalContainerNode`, `LocalContainerDestination`
(`compose/scope/CompositionLocals.kt`) and `LocalNavRenderScope` (`NavigationHost.kt`). These are hot paths, so keep
parameters stable and allocations out of composition (see the `jetpack-compose-performance` skill).

## Annotations (`quo-vadis-annotations`)

- `@Stack(name, startDestination = X::class)` on a sealed `NavDestination` hierarchy. `@Destination(route = "a/{id}")`
  on each member. `@Argument` on data-class properties (serialized for deep links). Routes exist only for deep links.
- `@Screen(Dest::class)` on a `@Composable` function. Parameters may include the destination instance, `navigator`
  and shared-element/animated scopes (see `ScreenExtractor` for what's accepted).
- `@Tabs(name)` declares a tab container, with no items list. Each tab declares its parent with
  `@TabItem(parent = Tabs::class, isDefault = …)`. **At most one `isDefault = true` per parent** (KSP error
  otherwise). Without a default, the first discovered tab is initial. Tab item types: `DESTINATION` (flat screen),
  `STACK` (nested stack), `TABS` (nested tabs). Tabs can be registered from other modules (cross-module `@TabItem`).
  `@Tabs` can also sit on a data class with arguments (KSP validates duplicate argument keys and optional args without
  defaults, and skips that check for cross-module symbols).
- `@TabsContainer` / `@PaneContainer`: custom wrapper composables (tab bar, pane chrome).
- `@Pane` + `@PaneItem`: adaptive multi-pane layouts.
- `@Modal` (marker, no params): draw-behind rendering. Must co-exist with `@Destination`, `@Tabs`, `@Stack` or
  `@Pane`. The library renders the background + modal in a `Box`. The user controls the visuals. Dismiss is a normal
  `navigateBack()`.
- `@Transition(type = TransitionType.…)` per destination. Custom transitions use the `customTransition { }` builder.

## KSP pipeline (`quo-vadis-ksp/src/main/kotlin/com/jermey/quo/vadis/ksp/`)

`QuoVadisSymbolProcessor` → **extractors** (`extractors/`: Stack, Destination, Screen, Tab, Pane, Container, Modal,
Transition) build **models** (`models/*Info`) → **`validation/ValidationEngine`** reports errors through the KSP
logger with the offending symbol → **generators** (`generators/dsl/`: `NavigationConfigGenerator` + per-block
generators for screens, containers, wrappers, scopes, transitions, modals and deep links; `DeepLinkHandlerGenerator`;
`generators/base/` holds the shared templates) emit KotlinPoet code. Fully-qualified names live in
`QuoVadisClassNames.kt`. Keep it in sync when core types move. When adding an annotation feature, change
annotation → extractor/model → validation (+ tests) → generator → demo usage → docs, in that order.

Symbols from other modules (other compilation units) expose less information (no default-value or source details).
Validation must not report false errors for them.

## Gradle plugin (`quo-vadis-gradle-plugin`, included build)

Plugin id `io.github.jermeyyy.quo-vadis` configures KSP for KMP modules. The `quoVadis { useLocalKsp = true }` block
in demo modules uses the in-repo processor. Published to Maven Central by its own job (`publish-gradle-plugin`) in
`publish-release.yml`).

## FlowMVI integration (`quo-vadis-core-flow-mvi`, `com.jermey.quo.vadis.flowmvi`)

- `NavigationContainer<S, I, A>(scope: NavigationContainerScope)`: screen-scoped. The scope gives `navigator`,
  `screenKey` and `coroutineScope`. Used via `rememberContainer<C, S, I, A>()`.
- `SharedNavigationContainer<S, I, A>(scope: SharedContainerScope)`: Tab/Pane-scoped, shared by all screens in the
  container. The scope gives `navigator`, `containerKey` and `containerScope`. Used via `rememberSharedContainer<…>()`
  in the container wrapper, then provided to children through a `CompositionLocal`.
- Koin: `Module.navigationContainer<C> { scope -> C(scope) }` and `Module.sharedNavigationContainer<C> { … }`
  (`ContainerComposables.kt`). Container scopes close on the node's destroy callback.
