# Quo Vadis Navigation Library

<p align="center">
  <img src="art/logo.jpg" alt="Quo Vadis Logo" width="256"/>
</p>

[![Maven Central](https://img.shields.io/maven-central/v/io.github.jermeyyy/quo-vadis-core)](https://central.sonatype.com/artifact/io.github.jermeyyy/quo-vadis-core)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Kotlin](https://img.shields.io/badge/kotlin-2.5.0-blue.svg?logo=kotlin)](http://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4.svg?logo=jetpackcompose)](https://www.jetbrains.com/lp/compose-multiplatform/)

<p align="center">
  <b>📚 <a href="https://jermeyyy.github.io/quo-vadis/">View Full Documentation</a></b>
</p>

**"Quo Vadis"** (Latin for "Where are you going?") - A comprehensive, type-safe navigation library for Kotlin Multiplatform and Compose Multiplatform using a **tree-based navigation architecture**.

## 🎯 Project Overview

Quo Vadis provides a powerful navigation solution with:

1. **`quo-vadis-core`** - The navigation library (reusable, no external dependencies)
2. **`quo-vadis-annotations`** - KSP annotations (`@Stack`, `@Destination`, `@Screen`, `@Tabs`, `@Pane`)
3. **`quo-vadis-ksp`** - Code generator for zero-boilerplate navigation
4. **`quo-vadis-compiler-plugin`** - Experimental alternative to KSP that generates the same code inside the Kotlin compiler
5. **`quo-vadis-gradle-plugin`** - Gradle plugin that sets up code generation
6. **`quo-vadis-core-flow-mvi`** - Optional FlowMVI integration
7. **`composeApp`** - Demo application showcasing all navigation patterns

## ✨ Key Features

- ✅ **NavNode Tree Architecture** - Hierarchical navigation state as a tree of nodes
- ✅ **Annotation-based API** - KSP code generation for zero-boilerplate navigation
- ✅ **Type-Safe Navigation** - Compile-time safety with no string-based routing
- ✅ **Multiple Container Types** - `@Stack`, `@Tabs`, and `@Pane` for different navigation patterns
- ✅ **Type-Safe Arguments** - `@Argument` annotation with automatic deep link serialization
- ✅ **Multiplatform** - Works on Android, iOS, Desktop
- ✅ **Predictive Back Navigation** - Smooth animated back gestures (Android 13+ & iOS)
- ✅ **Shared Element Transitions** - Material Design shared elements (forward & back!)
- ✅ **Tabbed Navigation** - Independent backstacks per tab with `@Tabs` + `@TabItem`
- ✅ **Adaptive Layouts** - Multi-pane layouts with `@Pane` + `@PaneItem`
- ✅ **Custom Transitions** - `@Transition` annotation with preset and custom animations
- ✅ **Modal Navigation** - Draw-behind rendering for bottom sheets, dialogs, and overlays via `@Modal`
- ✅ **Deep Link Support** - URI-based navigation with automatic parameter extraction
- ✅ **Hierarchical Rendering** - True parent-child composition with coordinated animations
- ✅ **Navigation Results** - Type-safe result passing between screens
- ✅ **DI Framework Support** - Easy integration with Koin, Kodein, etc.
- ✅ **Testable** - `FakeNavigator` for unit testing
- ✅ **Lifecycle Management** - Proper lifecycle state for screens and containers
- ✅ **FlowMVI Integration** - Screen and container-scoped MVI containers

## 📦 Project Structure

```
NavPlayground/
├── quo-vadis-core/              # Core navigation library
│   └── src/
│       ├── commonMain/          # Core navigation logic (Navigator, NavNode, TreeNavigator)
│       ├── androidMain/         # Android-specific features (predictive back)
│       └── iosMain/             # iOS-specific features (swipe back)
├── quo-vadis-annotations/       # Annotation definitions
│   └── src/commonMain/          # @Stack, @Destination, @Screen, @Tabs, @Pane, etc.
├── quo-vadis-ksp/               # KSP code generator
│   └── src/main/                # Processor implementation
├── quo-vadis-compiler-plugin/   # Kotlin compiler plugin (experimental alternative to KSP)
│   └── src/main/                # Plugin implementation
├── quo-vadis-gradle-plugin/     # Gradle plugin that sets up code generation
│   └── src/main/                # Plugin implementation
├── quo-vadis-core-flow-mvi/     # FlowMVI integration (optional)
│   └── src/commonMain/          # NavigationContainer, SharedNavigationContainer
├── composeApp/                  # Demo application
│   └── src/
│       ├── commonMain/          # Demo screens & examples
│       ├── androidMain/         # Android app entry point
│       └── iosMain/             # iOS app entry point
├── iosApp/                      # iOS app wrapper
└── docs/
    ├── refactoring-plan/        # Architecture documentation
    └── site/                    # Documentation website
```

## 🚀 Quick Start

### Installation

Add the library to your Kotlin Multiplatform project:

#### Option 1: Using Gradle Plugin (Recommended)

The simplest way to set up Quo Vadis with KSP:

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

// build.gradle.kts
plugins {
    kotlin("multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp") version "2.3.16"
    id("io.github.jermeyyy.quo-vadis") version "0.5.2"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.jermeyyy:quo-vadis-core:0.5.2")
            implementation("io.github.jermeyyy:quo-vadis-annotations:0.5.2")
        }
    }
}

// Optional: Configure the plugin
quoVadis {
    // Override module prefix (defaults to project.name in PascalCase)
    modulePrefix = "MyApp"
}
```

The plugin automatically:
- Configures KSP with the correct processor dependency
- Sets up the module prefix for generated class names
- Registers generated source directories
- Configures proper task dependencies for KMP

To generate the code with the experimental compiler plugin instead of KSP, set
`backend = QuoVadisBackend.COMPILER` and leave out the KSP plugin. See [docs/COMPILER-PLUGIN.md](docs/COMPILER-PLUGIN.md)
for the differences and limits.

#### Option 2: Manual Configuration

For more control, configure KSP manually:

```kotlin
// build.gradle.kts
plugins {
    kotlin("multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp") version "2.3.16"
}

repositories {
    mavenCentral()
    google()
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.jermeyyy:quo-vadis-core:0.5.2")
            implementation("io.github.jermeyyy:quo-vadis-annotations:0.5.2")
        }
    }
    
    // Configure KSP module prefix
    ksp {
        arg("quoVadis.modulePrefix", "MyApp")
    }
}

dependencies {
    // KSP code generator (all targets)
    add("kspCommonMainMetadata", "io.github.jermeyyy:quo-vadis-ksp:0.5.2")
}

// Required for KMP: Register generated sources
kotlin.sourceSets.commonMain {
    kotlin.srcDir("build/generated/ksp/metadata/commonMain/kotlin")
}

// Make compilation wait for the KSP-generated sources
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    if (!name.startsWith("ksp") && !name.contains("Test", ignoreCase = true)) {
        dependsOn("kspCommonMainKotlinMetadata")
    }
}

// Per-target KSP tasks read commonMain, which includes the generated directory; Gradle 9.9 / KSP 2.3.14
// reject that without an explicit dependency on the metadata KSP task
tasks.withType<com.google.devtools.ksp.gradle.KspAATask>().configureEach {
    if (name != "kspCommonMainKotlinMetadata" && !name.contains("Test", ignoreCase = true)) {
        dependsOn("kspCommonMainKotlinMetadata")
    }
}
```

#### Desktop (JVM) setup

Desktop apps must add `kotlinx-coroutines-swing` (matching your kotlinx-coroutines version). Since Compose Multiplatform 1.12 it is no longer on the desktop runtime classpath transitively, and the navigator uses `Dispatchers.Main`. Without it the app fails with "Module with the Main dispatcher is missing". Quo Vadis does not ship this dependency; the official Compose Multiplatform project template already includes it.

```kotlin
kotlin {
    sourceSets {
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
        }
    }
}
```

### Basic Stack Navigation

Define destinations using `@Stack` and `@Destination` annotations:

```kotlin
// 1. Define a navigation stack with destinations
@Stack(name = "home", startDestination = Feed::class)
sealed class HomeDestination : NavDestination {

    @Destination(route = "home/feed")
    data object Feed : HomeDestination()

    @Destination(route = "home/article/{articleId}")
    data class Article(
        @Argument val articleId: String,
        @Argument(optional = true) val showComments: Boolean = false
    ) : HomeDestination()

    @Destination(route = "home/settings")
    data object Settings : HomeDestination()
}
```

### Screen Binding with `@Screen`

Bind Composable functions to destinations:

```kotlin
// Simple screen (data object destination)
@Screen(HomeDestination.Feed::class)
@Composable
fun FeedScreen(navigator: Navigator) {
    Column {
        Text("Feed")
        Button(onClick = { 
            navigator.navigate(HomeDestination.Article(articleId = "123"))
        }) {
            Text("View Article")
        }
    }
}

// Screen with arguments (data class destination)
@Screen(HomeDestination.Article::class)
@Composable
fun ArticleScreen(destination: HomeDestination.Article, navigator: Navigator) {
    Column {
        Text("Article: ${destination.articleId}")
        if (destination.showComments) {
            Text("Comments visible")
        }
        Button(onClick = { navigator.navigateBack() }) {
            Text("Back")
        }
    }
}
```

### Setting Up Navigation

```kotlin
@Composable
fun App() {
    val config = GeneratedNavigationConfig
    
    // Build the initial NavNode tree from your root destination
    val initialState = remember {
        config.buildNavNode(
            destinationClass = HomeDestination::class,
            parentKey = null
        )!!
    }
    
    // Create the navigator with config
    val navigator = remember {
        TreeNavigator(
            config = config,
            initialState = initialState
        )
    }
    
    // Render the navigation tree - config read from navigator
    NavigationHost(
        navigator = navigator,
        screenRegistry = config.screenRegistry
    )
}
```

## 📱 Navigation Patterns

### Tabbed Navigation with `@Tabs`

Create bottom navigation or tab bars with independent backstacks:

```kotlin
// Define each tab as @TabItem + @Stack
@TabItem(label = "Home", icon = "home")
@Stack(name = "homeStack", startDestination = HomeTab.Feed::class)
sealed class HomeTab : NavDestination {
    @Destination(route = "home/feed")
    data object Feed : HomeTab()
    
    @Destination(route = "home/article/{id}")
    data class Article(@Argument val id: String) : HomeTab()
}

@TabItem(label = "Explore", icon = "explore")
@Stack(name = "exploreStack", startDestination = ExploreTab.Root::class)
sealed class ExploreTab : NavDestination {
    @Destination(route = "explore/root")
    data object Root : ExploreTab()
}

// Define the tabs container
@Tabs(
    name = "mainTabs",
    initialTab = HomeTab::class,
    items = [HomeTab::class, ExploreTab::class]
)
object MainTabs
```

#### Tab Container UI

Provide the tab bar UI with `@TabsContainer`:

```kotlin
@TabsContainer(MainTabs::class)
@Composable
fun MainTabsWrapper(scope: TabsContainerScope, content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                scope.tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = index == scope.activeIndex,
                        onClick = { scope.switchTab(index) },
                        icon = { Icon(tabIcon(tab.icon), tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            content()
        }
    }
}
```

### Adaptive Pane Layouts with `@Pane`

Create responsive list-detail layouts:

```kotlin
@Pane(name = "catalog", backBehavior = PaneBackBehavior.PopUntilContentChange)
sealed class CatalogPane : NavDestination {

    @PaneItem(role = PaneRole.PRIMARY, rootGraph = ProductListGraph::class)
    @Destination(route = "catalog/list")
    data object List : CatalogPane()

    @PaneItem(
        role = PaneRole.SECONDARY,
        adaptStrategy = AdaptStrategy.OVERLAY,
        rootGraph = ProductDetailGraph::class
    )
    @Destination(route = "catalog/detail/{id}")
    data class Detail(@Argument val id: String) : CatalogPane()
}
```

### Custom Transitions with `@Transition`

Specify transition animations per destination:

```kotlin
@Stack(name = "home", startDestination = "List")
sealed class HomeDestination : NavDestination {

    // Default transition
    @Destination(route = "list")
    data object List : HomeDestination()

    // Horizontal slide for detail screens
    @Transition(type = TransitionType.SlideHorizontal)
    @Destination(route = "details/{id}")
    data class Details(@Argument val id: String) : HomeDestination()

    // Vertical slide for modals
    @Transition(type = TransitionType.SlideVertical)
    @Destination(route = "filter")
    data object Filter : HomeDestination()

    // Fade for overlays
    @Transition(type = TransitionType.Fade)
    @Destination(route = "help")
    data object Help : HomeDestination()
}
```

## 🏗 Architecture: NavNode Tree

Quo Vadis uses a tree-based navigation architecture where the navigation state is represented as a tree of nodes:

```
NavNode (root)
├── StackNode (main stack)
│   ├── ScreenNode (Home)
│   ├── ScreenNode (List)
│   ├── ScreenNode (Detail)
│   └── ScreenNode (Menu @Modal)    ← draw-behind rendering
├── TabNode (bottom tabs)
│   ├── StackNode (Tab 1 stack)
│   │   └── ScreenNode
│   └── StackNode (Tab 2 stack)
│       └── ScreenNode
└── PaneNode (adaptive layout)
    ├── StackNode (primary)
    └── StackNode (detail)
```

### Node Types

| Node | Purpose | Annotation |
|------|---------|------------|
| `ScreenNode` | Single screen/destination | `@Destination` |
| `StackNode` | Stack of screens (push/pop) | `@Stack` |
| `TabNode` | Tab container with independent stacks | `@Tabs` |
| `PaneNode` | Adaptive multi-pane layout | `@Pane` |

> **Note:** Modal nodes use the same node types above. `@Modal` is a rendering flag, not a new node type.

### Navigator Interface

```kotlin
interface Navigator {
    val state: StateFlow<NavNode>
    val currentDestination: StateFlow<NavDestination?>
    val canNavigateBack: StateFlow<Boolean>
    
    // Basic navigation
    fun navigate(destination: NavDestination)
    fun navigateBack(): Boolean
    
    // Advanced navigation
    fun navigateAndClearTo(destination: NavDestination)
    fun navigateAndReplace(destination: NavDestination)
    fun setRootDestination(destination: NavDestination)
    
    // Pane navigation
    fun navigateToPane(role: PaneRole, destination: NavDestination)
    fun switchPane(role: PaneRole)
    
    // Deep links
    fun handleDeepLink(uri: String): Boolean
}
```

## 🎨 Shared Element Transitions

Enable beautiful shared element animations:

```kotlin
@Screen(HomeDestination.Article::class)
@Composable
fun ArticleScreen(
    destination: HomeDestination.Article,
    navigator: Navigator,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    // Use shared elements when scopes are available
    if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        Image(
            modifier = Modifier.quoVadisSharedElement(
                key = "article-image-${destination.articleId}",
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
        )
    }
}
```

**Key rules:**
- Use `quoVadisSharedElement()` for icons/images
- Use `quoVadisSharedBounds()` for text/containers
- Keys must match exactly between source and destination screens
- Works in both forward and backward navigation

## 🧠 MVI Architecture

Quo Vadis integrates with FlowMVI for state management. Add the optional module:

```kotlin
implementation("io.github.jermeyyy:quo-vadis-core-flow-mvi:0.5.2")
```

### Screen-Scoped Containers

Create MVI containers for individual screens:

```kotlin
class ProfileContainer(scope: NavigationContainerScope) :
    NavigationContainer<ProfileState, ProfileIntent, ProfileAction>(scope) {
    
    override val store = store(ProfileState()) {
        reduce { intent ->
            when (intent) {
                is ProfileIntent.LoadProfile -> loadProfile()
                is ProfileIntent.NavigateToSettings -> navigator.navigate(SettingsDestination)
            }
        }
    }
    
    private suspend fun loadProfile() {
        updateState { copy(isLoading = true) }
        // Load data...
    }
}

@Composable
fun ProfileScreen() {
    val store = rememberContainer<ProfileContainer, ProfileState, ProfileIntent, ProfileAction>()
    
    with(store) {
        val state by subscribe()
        // Render UI
        Button(onClick = { intent(ProfileIntent.LoadProfile) }) {
            Text("Load")
        }
    }
}
```

### Shared Containers (Tab/Pane-Scoped)

Share state across all screens within a Tab or Pane container:

```kotlin
class MainTabsContainer(scope: SharedContainerScope) :
    SharedNavigationContainer<TabsState, TabsIntent, TabsAction>(scope) {
    
    override val store = store(TabsState(badgeCount = 0)) {
        reduce { intent ->
            when (intent) {
                is TabsIntent.IncrementBadge -> updateState { copy(badgeCount = badgeCount + 1) }
            }
        }
    }
}

// In tabs wrapper
@TabsContainer(MainTabs::class)
@Composable
fun MainTabsWrapper(scope: TabsContainerScope, content: @Composable () -> Unit) {
    val store = rememberSharedContainer<MainTabsContainer, TabsState, TabsIntent, TabsAction>()
    
    CompositionLocalProvider(LocalMainTabsStore provides store) {
        val state by store.subscribe()
        Scaffold(
            bottomBar = { TabBar(badgeCount = state.badgeCount) }
        ) {
            content()
        }
    }
}

// Child screens can access the shared store
@Composable
fun HomeScreen() {
    val tabsStore = LocalMainTabsStore.current
    Button(onClick = { tabsStore?.intent(TabsIntent.IncrementBadge) }) {
        Text("Update Badge")
    }
}
```

### Koin Module Setup

```kotlin
val mviModule = module {
    navigationContainer<ProfileContainer> { scope ->
        ProfileContainer(scope)
    }
    
    sharedNavigationContainer<MainTabsContainer> { scope ->
        MainTabsContainer(scope)
    }
}
```

## 🛠 Technology Stack

- **Kotlin**: 2.5.0 (Multiplatform)
- **Compose Multiplatform**: 1.13.0
- **KSP**: 2.3.16
- **Android**: Min SDK 24, Target SDK 37, Compile SDK 37.2
- **iOS**: iosArm64, iosSimulatorArm64
- **Desktop**: JVM target (Java 11+)
- **Gradle**: 9.9.4
- **AGP**: 9.5.3

### Key Dependencies

- `kotlinx-serialization-json`: 1.13.0 - Deep link serialization
- `kotlinx-coroutines`: 1.11.0 - Async navigation
- `FlowMVI`: 3.4.0 - MVI integration (optional)
- `Koin`: 4.2.2 - DI support (optional)

## 🔌 Gradle Plugin

The `quo-vadis-gradle-plugin` simplifies KSP configuration for Kotlin Multiplatform projects.

### Plugin Features

| Feature | Description |
|---------|-------------|
| **Auto KSP Setup** | Configures `kspCommonMainMetadata` dependency automatically |
| **Module Prefix** | Generates class names like `MyAppNavigationConfig` |
| **Source Registration** | Registers generated source directories for KMP |
| **Task Dependencies** | Ensures KSP runs before compilation |

### Configuration Options

```kotlin
quoVadis {
    // Module prefix for generated class names
    // Default: project.name converted to PascalCase
    // Example: "feature-one" → "FeatureOne" → "FeatureOneNavigationConfig"
    modulePrefix = "CustomPrefix"
    
    // What generates the code: QuoVadisBackend.KSP (default) or QuoVadisBackend.COMPILER (experimental)
    // Default: the quoVadis.backend Gradle property ("ksp" or "compiler"), or KSP without it
    backend = QuoVadisBackend.KSP

    // Use the local KSP processor or compiler plugin (for library development)
    // Default: false (uses Maven Central artifact)
    useLocalKsp = true
}
```

### Generated Classes

Both backends generate these classes based on your module prefix:

| Generated Class | Purpose |
|----------------|---------|
| `{Prefix}NavigationConfig` | Main navigation configuration object |
| `{Prefix}DeepLinkHandler` | Deep link handling implementation |

For example, with `modulePrefix = "MyApp"`:
- `MyAppNavigationConfig` - Use with `NavigationHost`
- `MyAppDeepLinkHandler` - Handle URI-based navigation

### Multi-Module Setup

Each module can have its own navigation config that can be combined:

```kotlin
// In app module
val combinedConfig = AppNavigationConfig + 
    Feature1NavigationConfig + 
    Feature2NavigationConfig

NavigationHost(
    navigator = navigator,
    config = combinedConfig
)
```

## 📱 Platform Support

| Platform | Target | Status | Features |
|----------|--------|--------|----------|
| **Android** | `androidLibrary` | ✅ Production | Predictive back, deep links, system integration |
| **iOS** | `iosArm64` `iosSimulatorArm64` | ✅ Production | Swipe back, universal links |
| **Desktop** | `jvm("desktop")` | ✅ Production | Native windows (macOS, Windows, Linux) |

## 🎮 Demo Application

The `composeApp` module showcases all navigation patterns:

- **Tabbed Navigation** - Bottom navigation with `@Tabs`
- **Stack Navigation** - Push/pop with `@Stack`
- **Master-Detail** - Adaptive layouts with `@Pane`
- **Auth Flows** - Scope-aware navigation
- **Deep Links** - URI parameter handling
- **Transitions** - Custom animations
- **Result Handling** - Navigation results

### Running the Demo

```bash
# Android
./gradlew :composeApp:installDebug

# iOS (Apple Silicon simulator)
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
open iosApp/iosApp.xcodeproj

# Desktop
./gradlew :composeApp:run
```

## 🧪 Testing

```kotlin
@Test
fun `navigate to details screen`() {
    val config = GeneratedNavigationConfig
    val initialState = config.buildNavNode(HomeDestination::class, null)!!
    // For testing, config can be passed or use defaults (NavigationConfig.Empty)
    val navigator = TreeNavigator(config = config, initialState = initialState)
    
    navigator.navigate(HomeDestination.Article(articleId = "123"))
    
    assertEquals(
        HomeDestination.Article(articleId = "123"),
        navigator.currentDestination.value
    )
}
```

## 📚 Documentation

- **Website**: [https://jermeyyy.github.io/quo-vadis/](https://jermeyyy.github.io/quo-vadis/)
- **API Reference**: Auto-generated via Dokka

```bash
# Generate API docs
./gradlew :quo-vadis-core:dokkaGenerate
open quo-vadis-core/build/dokka/html/index.html
```

## 🔧 Build Commands

```bash
# Full build
./gradlew clean build

# Run tests
./gradlew test

# Build library only
./gradlew :quo-vadis-core:build

# Lint check
./gradlew lint
```

### Platform-Specific Builds

```bash
# Android
./gradlew :composeApp:assembleDebug
./gradlew :composeApp:installDebug

# iOS
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64

# Desktop
./gradlew :composeApp:run
```

## 🤝 Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for guidelines.

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
