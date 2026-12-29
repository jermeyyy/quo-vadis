// src/data/codeExamples.ts
import { LIBRARY_VERSION, KSP_VERSION, GRADLE_PLUGIN_ID, getArtifactCoordinate } from './constants';

// ============================================================================
// STACK & DESTINATION EXAMPLES
// ============================================================================

/**
 * Basic stack definition with destinations - used in quickstarts and overviews
 */
export const stackDestinationBasic = `@Stack(name = "home", startDestination = Feed::class)
sealed class HomeDestination : NavDestination {

    @Destination(route = "home/feed")
    data object Feed : HomeDestination()

    @Destination(route = "home/article/{articleId}")
    data class Article(
        @Argument val articleId: String,
        @Argument(optional = true) val showComments: Boolean = false
    ) : HomeDestination()
}`;

/**
 * Extended stack definition with settings - used in Getting Started
 */
export const stackDestinationWithSettings = `import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.NavDestination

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
}`;

/**
 * Comprehensive destination example with multiple parameter types
 */
export const stackDestinationComprehensive = `@Stack(name = "home", startDestination = HomeDestination.Feed::class)
sealed class HomeDestination : NavDestination {

    // Simple destination (no arguments)
    @Destination(route = "home/feed")
    data object Feed : HomeDestination()

    // Destination with a path parameter
    @Destination(route = "home/article/{articleId}")
    data class Article(@Argument val articleId: String) : HomeDestination()

    // Destination with multiple parameters
    @Destination(route = "home/user/{userId}/post/{postId}")
    data class UserPost(
        @Argument val userId: String,
        @Argument val postId: String
    ) : HomeDestination()
}`;

// ============================================================================
// SCREEN BINDING EXAMPLES
// ============================================================================

/**
 * Basic screen binding with navigator
 */
export const screenBindingBasic = `@Screen(HomeDestination.Feed::class)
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

@Screen(HomeDestination.Article::class)
@Composable
fun ArticleScreen(
    destination: HomeDestination.Article,
    navigator: Navigator
) {
    Column {
        Text("Article: \${destination.articleId}")
        Button(onClick = { navigator.navigateBack() }) {
            Text("Back")
        }
    }
}`;

/**
 * Screen binding with full imports
 */
export const screenBindingWithImports = `import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.Screen
import com.jermey.quo.vadis.core.navigation.navigator.Navigator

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

@Screen(HomeDestination.Article::class)
@Composable
fun ArticleScreen(
    destination: HomeDestination.Article,
    navigator: Navigator
) {
    Column {
        Text("Article: \${destination.articleId}")
        if (destination.showComments) {
            Text("Comments visible")
        }
        Button(onClick = { navigator.navigateBack() }) {
            Text("Back")
        }
    }
}`;

// ============================================================================
// NAVIGATION HOST SETUP EXAMPLES
// ============================================================================

/**
 * Basic NavigationHost setup
 */
export const navigationHostBasic = `@Composable
fun App() {
    val config = GeneratedNavigationConfig
    
    val initialState = remember {
        config.buildNavNode(
            destinationClass = HomeDestination::class,
            parentKey = null
        )!!
    }
    
    val navigator = remember {
        TreeNavigator(
            config = config,
            initialState = initialState
        )
    }
    
    NavigationHost(
        navigator = navigator,
        screenRegistry = config.screenRegistry
    )
}`;

/**
 * NavigationHost setup with full imports
 */
export const navigationHostWithImports = `import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.jermey.quo.vadis.core.compose.NavigationHost
import com.jermey.quo.vadis.core.navigation.navigator.TreeNavigator

@Composable
fun App() {
    // Generated config combines all registries
    val config = GeneratedNavigationConfig
    
    // Build initial navigation state
    val initialState = remember {
        config.buildNavNode(
            destinationClass = HomeDestination::class,
            parentKey = null
        )!!
    }
    
    // Create the navigator
    val navigator = remember {
        TreeNavigator(
            config = config,
            initialState = initialState
        )
    }
    
    // Render navigation
    NavigationHost(
        navigator = navigator,
        screenRegistry = config.screenRegistry
    )
}`;

// ============================================================================
// TABS ANNOTATION EXAMPLES
// ============================================================================

/**
 * Basic tabs annotation
 */
export const tabsAnnotationBasic = `// Tab container declaration
@Tabs(name = "mainTabs")
class MainTabs : NavDestination {
    companion object : NavDestination  // Wrapper key for @TabsContainer
}

// Tab items declare their parent
@TabItem(parent = MainTabs::class, isDefault = true)
@Destination(route = "main/home")
@Transition(type = TransitionType.Fade)
data object HomeTab : NavDestination

@TabItem(parent = MainTabs::class)
@Destination(route = "main/explore")
@Transition(type = TransitionType.Fade)
data object ExploreTab : NavDestination

@TabItem(parent = MainTabs::class)
@Destination(route = "main/profile")
@Transition(type = TransitionType.Fade)
data object ProfileTab : NavDestination`;

/**
 * Extended tabs with nested stack and transitions
 */
export const tabsAnnotationWithNestedStack = `@Tabs(name = "mainTabs")
class MainTabs : NavDestination {
    companion object : NavDestination
}

// Flat tab (single screen, no back stack)
@TabItem(parent = MainTabs::class, isDefault = true)
@Destination(route = "main/home")
@Transition(type = TransitionType.Fade)
data object HomeTab : NavDestination

// Stack tab (nested navigation with back stack)
@TabItem(parent = MainTabs::class)
@Stack(name = "exploreStack", startDestination = ExploreTab.Feed::class)
@Transition(type = TransitionType.Fade)
sealed class ExploreTab : NavDestination {
    @Destination(route = "explore/feed")
    data object Feed : ExploreTab()

    @Destination(route = "explore/detail/{id}")
    data class Detail(@Argument val id: String) : ExploreTab()
}

@TabItem(parent = MainTabs::class)
@Destination(route = "main/profile")
@Transition(type = TransitionType.Fade)
data object ProfileTab : NavDestination

// Stack tab in a feature module (cross-module registration)
// In feature1 module:
@TabItem(parent = MainTabs::class)
@Stack(name = "settingsStack", startDestination = SettingsTab.Main::class)
sealed class SettingsTab : NavDestination {
    @Destination(route = "settings/main")
    data object Main : SettingsTab()
}`;

/**
 * TabsContainer wrapper example
 */
export const tabsContainerWrapper = `@TabsContainer(MainTabs::class)
@Composable
fun MainTabsWrapper(
    scope: TabsContainerScope,
    content: @Composable () -> Unit
) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                // Icons and labels come from the container, not annotations
                scope.tabs.forEach { tab ->
                    val (label, icon) = when (tab) {
                        is HomeTab -> "Home" to Icons.Default.Home
                        is ExploreTab -> "Explore" to Icons.Default.Explore
                        is ProfileTab -> "Profile" to Icons.Default.Person
                        else -> "Tab" to Icons.Default.Circle
                    }
                    NavigationBarItem(
                        selected = tab == scope.activeTab,
                        onClick = { scope.switchTab(tab) },
                        icon = { Icon(icon, label) },
                        label = { Text(label) },
                        enabled = !scope.isTransitioning
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            content()
        }
    }
}`;

/**
 * Cross-module tabs example - feature modules register as tabs
 */
export const crossModuleTabsExample = `// Shared API module (navigation-api)
@Tabs(name = "mainTabs")
class MainTabs : NavDestination {
    companion object : NavDestination
}

// App module
@TabItem(parent = MainTabs::class, isDefault = true)
@Destination(route = "main/home")
data object HomeTab : NavDestination

// Feature module (feature1)
@TabItem(parent = MainTabs::class)
@Stack(name = "featureStack", startDestination = FeatureDestination.Main::class)
sealed class FeatureDestination : NavDestination {
    @Destination(route = "feature/main")
    data object Main : FeatureDestination()
}`;

// ============================================================================
// PANE ANNOTATION EXAMPLES
// ============================================================================

/**
 * Basic pane annotation
 */
export const paneAnnotationBasic = `@Pane(name = "messagesPane", backBehavior = PaneBackBehavior.PopUntilContentChange)
sealed class MessagesPane : NavDestination {

    @PaneItem(role = PaneRole.PRIMARY)
    @Destination(route = "messages/conversations")
    data object ConversationList : MessagesPane()

    @PaneItem(role = PaneRole.SECONDARY)
    @Destination(route = "messages/conversation/{conversationId}")
    data class ConversationDetail(
        @Argument val conversationId: String
    ) : MessagesPane()
}`;

/**
 * PaneContainer wrapper example
 */
export const paneContainerWrapper = `@PaneContainer(MessagesPane::class)
@Composable
fun MessagesPaneContainer(
    scope: PaneContainerScope,
    content: @Composable () -> Unit
) {
    if (scope.isExpanded) {
        // Expanded: Two-column layout
        Row(modifier = Modifier.fillMaxSize()) {
            scope.paneContents.filter { it.isVisible }.forEach { pane ->
                val weight = when (pane.role) {
                    PaneRole.Primary -> 0.4f
                    PaneRole.Supporting -> 0.6f
                    else -> 0.25f
                }
                Box(modifier = Modifier.weight(weight).fillMaxHeight()) {
                    if (pane.hasContent) pane.content()
                    else EmptyPlaceholder()
                }
            }
        }
    } else {
        // Compact: Single pane
        content()
    }
}`;

// ============================================================================
// GENERATED CODE USAGE EXAMPLES
// ============================================================================

/**
 * Generated NavigationConfig usage - type-safe navigation
 */
export const generatedConfigUsage = `// Generated NavigationConfig usage
val navigator = TreeNavigator(
    config = GeneratedNavigationConfig,
    initialState = GeneratedNavigationConfig.buildNavNode(
        HomeDestination::class, 
        null
    )!!
)

// Type-safe navigation (generated)
navigator.navigate(HomeDestination.Article(articleId = "123"))
navigator.navigate(MainTabs.ProfileTab)`;

// ============================================================================
// GRADLE/BUILD CONFIGURATION EXAMPLES
// ============================================================================

/**
 * Version catalog configuration (libs.versions.toml)
 */
export const versionCatalogConfig = `[versions]
quoVadis = "${LIBRARY_VERSION}"
ksp = "${KSP_VERSION}"

[libraries]
quo-vadis-core = { module = "${getArtifactCoordinate('core').split(':').slice(0, 2).join(':')}", version.ref = "quoVadis" }
quo-vadis-annotations = { module = "${getArtifactCoordinate('annotations').split(':').slice(0, 2).join(':')}", version.ref = "quoVadis" }

[plugins]
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
quo-vadis = { id = "${GRADLE_PLUGIN_ID}", version.ref = "quoVadis" }`;

/**
 * Gradle plugin installation (recommended)
 */
export const gradlePluginInstallation = `// settings.gradle.kts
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
    id("com.google.devtools.ksp") version "${KSP_VERSION}"
    id("${GRADLE_PLUGIN_ID}") version "${LIBRARY_VERSION}"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("${getArtifactCoordinate('core')}")
            implementation("${getArtifactCoordinate('annotations')}")
        }
    }
}

// Optional: Configure the plugin
quoVadis {
    modulePrefix = "MyApp"  // Generates MyAppNavigationConfig
}`;

/**
 * Manual KSP configuration
 */
export const manualKspConfiguration = `// build.gradle.kts
plugins {
    kotlin("multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp") version "${KSP_VERSION}"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("${getArtifactCoordinate('core')}")
            implementation("${getArtifactCoordinate('annotations')}")
        }
    }
    
    ksp {
        arg("quoVadis.modulePrefix", "MyApp")
    }
}

dependencies {
    add("kspCommonMainMetadata", "${getArtifactCoordinate('ksp')}")
}

// Register generated sources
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
}`;

// ============================================================================
// DSL CONFIGURATION EXAMPLES
// ============================================================================

/**
 * NavigationConfig interface definition
 */
export const navigationConfigInterface = `interface NavigationConfig {
    val screenRegistry: ScreenRegistry
    val scopeRegistry: ScopeRegistry
    val transitionRegistry: TransitionRegistry
    val containerRegistry: ContainerRegistry
    val deepLinkRegistry: DeepLinkRegistry
    val paneRoleRegistry: PaneRoleRegistry
    
    fun buildNavNode(
        destinationClass: KClass<out NavDestination>,
        key: String? = null,
        parentKey: String? = null
    ): NavNode?
    
    operator fun plus(other: NavigationConfig): NavigationConfig
}`;

/**
 * DSL-style tabs configuration
 */
export const tabsAnnotationDSL = `navigationConfig {
    tabs<MainTabs>("main-tabs") {
        initialTab = 0
        
        // Simple flat tabs
        tab(HomeTab, title = "Home", icon = Icons.Default.Home)
        tab(SearchTab, title = "Search", icon = Icons.Default.Search)
        
        // Tab with nested navigation stack
        tab(ProfileTab, title = "Profile", icon = Icons.Default.Person) {
            screen<ProfileScreen>()
            screen<EditProfileScreen>()
            screen<ProfileSettingsScreen>()
        }
    }
}`;

/**
 * DSL-style panes configuration
 */
export const panesAnnotationDSL = `navigationConfig {
    panes<ListDetailPanes>("list-detail") {
        initialPane = PaneRole.Primary
        backBehavior = PaneBackBehavior.PopUntilScaffoldValueChange
        
        primary(weight = 0.4f, minWidth = 300.dp) {
            root(ListScreen)
            alwaysVisible()
        }
        
        secondary(weight = 0.6f) {
            root(DetailPlaceholder)
        }
    }
}`;

// ============================================================================
// ARCHITECTURE & CORE CONCEPTS EXAMPLES
// ============================================================================

/**
 * Navigator interface definition - central navigation controller
 */
export const navigatorInterfaceCode = `interface Navigator {
    // Core state
    val state: StateFlow<NavNode>
    val transitionState: StateFlow<TransitionState>
    val currentDestination: StateFlow<NavDestination?>
    val canNavigateBack: StateFlow<Boolean>
    
    // Navigation operations
    fun navigate(destination: NavDestination, transition: NavigationTransition? = null)
    fun navigateBack(): Boolean
    fun navigateAndClearTo(destination: NavDestination, clearRoute: String?, inclusive: Boolean)
    fun navigateAndReplace(destination: NavDestination, transition: NavigationTransition?)
    fun navigateAndClearAll(destination: NavDestination)
    fun setRootDestination(destination: NavDestination, transition: NavigationTransition? = null)
    
    // Deep linking
    fun handleDeepLink(deepLink: DeepLink)
    
    // State manipulation (advanced)
    fun updateState(newState: NavNode, transition: NavigationTransition?)
}`;

/**
 * TreeNavigator class - concrete Navigator implementation
 */
export const treeNavigatorCode = `class TreeNavigator(
    private val deepLinkHandler: DeepLinkHandler = DefaultDeepLinkHandler(),
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    initialState: NavNode? = null,
    private val scopeRegistry: ScopeRegistry = ScopeRegistry.Empty,
    private val containerRegistry: ContainerRegistry = ContainerRegistry.Empty
) : Navigator {
    // Immutable state management
    private val _state = MutableStateFlow<NavNode>(initialState ?: ScreenNode.empty())
    override val state: StateFlow<NavNode> = _state.asStateFlow()
    
    // Derived state computed synchronously
    override val currentDestination: StateFlow<NavDestination?>
    override val canNavigateBack: StateFlow<Boolean>
}`;

/**
 * TreeMutator object - pure functions for tree manipulation
 */
export const treeMutatorCode = `object TreeMutator {
    // Push operations - return new immutable tree
    fun push(
        root: NavNode,
        destination: NavDestination,
        scopeRegistry: ScopeRegistry = ScopeRegistry.Empty,
        keyGenerator: () -> String
    ): NavNode
    
    // Pop operations
    fun pop(root: NavNode, behavior: PopBehavior = PopBehavior.RemoveEmptyStacks): PopResult
    fun popTo(root: NavNode, predicate: (NavNode) -> Boolean, inclusive: Boolean = false): NavNode
    
    // Tab operations
    fun switchTab(root: NavNode, nodeKey: String, tabIndex: Int): NavNode
    
    // Pane operations
    fun navigateToPane(root: NavNode, nodeKey: String, role: PaneRole, destination: NavDestination): NavNode
}`;

/**
 * Tree structure example - ASCII representation of NavNode hierarchy
 */
export const treeStructureExample = `StackNode (root)
├── TabNode (MainTabs)
│   ├── StackNode (HomeTab)
│   │   ├── ScreenNode (Home)
│   │   └── ScreenNode (Detail)
│   └── StackNode (ProfileTab)
│       └── ScreenNode (Profile)
├── ScreenNode (Menu @Modal)
└── PaneNode (adaptive layout)
    ├── StackNode (primary)
    └── StackNode (detail)`;

/**
 * Tree traversal extensions - querying and navigating the tree
 */
export const treeTraversalCode = `// Find node by key
val node = rootNode.findByKey("screen-123")

// Get active path from root to leaf
val path: List<NavNode> = rootNode.activePathToLeaf()

// Get deepest active screen
val activeScreen: ScreenNode? = rootNode.activeLeaf()

// Get active stack (for push/pop operations)
val stack: StackNode? = rootNode.activeStack()

// Get all screens in subtree
val screens: List<ScreenNode> = rootNode.allScreens()

// Check if node can handle back internally
val canHandleBack: Boolean = rootNode.canHandleBackInternally()`;

/**
 * Navigator back operations - high-level back navigation methods
 */
export const navigatorBackCode = `// Simple back navigation
navigator.navigateBack()

// Navigate and clear to specific point
navigator.navigateAndClearTo(
    destination = HomeDestination.Feed,
    clearRoute = "auth/login",
    inclusive = true
)

// Replace current screen
navigator.navigateAndReplace(
    destination = ProfileDestination.Edit,
    transition = NavigationTransitions.Fade
)

// Clear the active stack (surrounding tabs stay)
navigator.navigateAndClearAll(ProcessDestination.Start)

// Replace the whole tree, for example after logout
navigator.setRootDestination(AuthDestination.Login)`;

/**
 * TreeMutator operations - advanced tree manipulation examples
 */
export const treeMutatorOperationsCode = `// Push onto active stack
val newTree = TreeMutator.push(currentTree, destination)
navigator.updateState(newTree, transition)

// Pop from active stack
val newTree = TreeMutator.pop(currentTree, PopBehavior.CASCADE)

// Pop to specific destination type
val newTree = TreeMutator.popToDestination<HomeDestination>(currentTree, inclusive = false)

// Pop to route string
val newTree = TreeMutator.popToRoute(currentTree, "home/feed", inclusive = false)

// Push multiple destinations
val newTree = TreeMutator.pushAll(currentTree, listOf(
    OrderListDestination,
    OrderDetailDestination("123"),
    TrackingDestination("123")
))

// Clear and push
val newTree = TreeMutator.clearAndPush(currentTree, HomeDestination.Feed)

// Replace current
val newTree = TreeMutator.replaceCurrent(currentTree, DashboardDestination)`;

/**
 * Tab operations - TreeMutator tab switching
 */
export const tabOperationsCode = `// Switch to specific tab
val newTree = TreeMutator.switchTab(currentTree, tabNodeKey, newIndex)

// Switch active TabNode's tab
val newTree = TreeMutator.switchActiveTab(currentTree, 0)`;

/**
 * Pane operations - multi-pane navigation
 */
export const paneOperationsCode = `// Navigate within specific pane
val newTree = TreeMutator.navigateToPane(
    root = currentTree,
    nodeKey = paneNode.key,
    role = PaneRole.Supporting,
    destination = ItemDetailDestination(itemId),
    switchFocus = true
)

// Pop from specific pane
val newTree = TreeMutator.popPane(currentTree, paneNode.key, PaneRole.Supporting)

// Switch pane focus
val newTree = TreeMutator.switchActivePane(currentTree, paneNode.key, PaneRole.Primary)`;

/**
 * Back with tab awareness - handling back navigation with tabs
 */
export const backWithTabsCode = `fun handleBack(): Boolean {
    val result = TreeMutator.popWithTabBehavior(
        root = navigator.state.value,
        isCompact = windowSizeClass.isCompact
    )
    
    return when (result) {
        is BackResult.Handled -> {
            navigator.updateState(result.newState, null)
            true
        }
        is BackResult.DelegateToSystem -> false
        is BackResult.CannotHandle -> false
    }
}`;

/**
 * BackResult types - sealed class for pop operation results
 */
export const backResultCode = `sealed class BackResult {
    data class Handled(val newState: NavNode) : BackResult()
    data object DelegateToSystem : BackResult()
    data object CannotHandle : BackResult()
}`;

/**
 * Check back availability - querying back navigation state
 */
export const checkBackCode = `// Simple check
val canGoBack = navigator.canNavigateBack.value

// Or via TreeMutator
val canHandle = TreeMutator.canHandleBackNavigation(navigator.state.value)`;

// ============================================================================
// MODAL NAVIGATION EXAMPLES
// ============================================================================

/**
 * Basic modal destination with @Modal annotation
 */
export const modalAnnotationBasic = `@Modal
@Destination(route = "navigation_menu")
data object NavigationMenuDestination : NavDestination

@Screen(NavigationMenuDestination::class)
@Composable
fun NavigationMenuScreen(navigator: Navigator = koinInject()) {
    GlassBottomSheet(
        onDismissRequest = { navigator.navigateBack() },
    ) {
        // Menu content — user controls all visual treatment
        Column {
            Text("Navigation Menu")
            Button(onClick = { navigator.navigate(HomeDestination.Feed) }) {
                Text("Go to Feed")
            }
        }
    }
}`;

/**
 * Modal container (tabs pushed on stack)
 */
export const modalAnnotationContainer = `@Modal
@Tabs(name = "overlayTabs")
sealed class OverlayTabs : NavDestination {
    companion object : NavDestination

    @TabItem(OverlayTabs::class, isDefault = true)
    @Destination(route = "overlay/info")
    data object InfoTab : OverlayTabs()

    @TabItem(OverlayTabs::class)
    @Destination(route = "overlay/actions")
    data object ActionsTab : OverlayTabs()
}`;

/**
 * DSL-based modal configuration
 */
export const modalDSLConfig = `val config = navigationConfig {
    // Screen registry
    screen<HomeDestination.Feed> { dest, nav -> FeedScreen(nav) }
    screen<NavigationMenuDestination> { dest, nav -> NavigationMenuScreen(nav) }

    // Container registry
    stack("home", HomeDestination.Feed::class) { /* ... */ }

    // Modal registry — flag destinations for draw-behind rendering
    modal<NavigationMenuDestination>()
    modal<SettingsSheetDestination>()
    modalContainer("overlayTabs")

    // Transitions
    transition<NavigationMenuDestination>(NavTransition.SlideVertical)
}`;

/**
 * Modal screen composable with custom presentation
 */
export const modalScreenExample = `@Screen(NavigationMenuDestination::class)
@Composable
fun NavigationMenuScreen(navigator: Navigator = koinInject()) {
    // User controls ALL visual treatment:
    // - Scrim/backdrop
    // - Dismiss behavior (tap outside, swipe down)
    // - Animation (slide up, fade in)
    // - Shape, elevation, padding
    GlassBottomSheet(
        onDismissRequest = { navigator.navigateBack() },
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Navigation Menu", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            
            NavigationMenuItem("Home") { 
                navigator.navigate(HomeDestination.Feed) 
            }
            NavigationMenuItem("Profile") { 
                navigator.navigate(HomeDestination.Profile) 
            }
            NavigationMenuItem("Settings") { 
                navigator.navigate(HomeDestination.Settings) 
            }
        }
    }
}`;

/**
 * Nested modals example
 */
export const modalNestedExample = `// First modal — navigation menu
@Modal
@Transition(type = TransitionType.SlideVertical)
@Destination(route = "navigation_menu")
data object NavigationMenu : HomeDestination()

// Second modal — can be pushed on top of first
@Modal
@Transition(type = TransitionType.Fade)
@Destination(route = "confirmation_dialog")
data object ConfirmationDialog : HomeDestination()

// Navigating:
// navigator.navigate(NavigationMenu)    → Home (bg) + Menu (fg)
// navigator.navigate(ConfirmationDialog) → Home (bg) + Menu (mid) + Dialog (fg)
// navigator.navigateBack()              → Home (bg) + Menu (fg)
// navigator.navigateBack()              → Home (full screen)`;

/**
 * Cross-module modal example
 */
export const modalCrossModuleExample = `// In feature1 module:
@Modal
@Destination(route = "feature1/overlay")
data object Feature1Overlay : Feature1Destination()

// In feature2 module:
@Modal
@Destination(route = "feature2/sheet")
data object Feature2Sheet : Feature2Destination()

// Generated configs are combined:
val appConfig = mainConfig + feature1Config + feature2Config
// CompositeModalRegistry merges all modal registrations`;

// ============================================================================
// TYPE EXPORTS
// ============================================================================

export type CodeExampleKey = 
  | 'stackDestinationBasic'
  | 'stackDestinationWithSettings'
  | 'stackDestinationComprehensive'
  | 'screenBindingBasic'
  | 'screenBindingWithImports'
  | 'navigationHostBasic'
  | 'navigationHostWithImports'
  | 'tabsAnnotationBasic'
  | 'tabsAnnotationWithNestedStack'
  | 'tabsContainerWrapper'
  | 'crossModuleTabsExample'
  | 'paneAnnotationBasic'
  | 'paneContainerWrapper'
  | 'generatedConfigUsage'
  | 'versionCatalogConfig'
  | 'gradlePluginInstallation'
  | 'manualKspConfiguration'
  | 'navigationConfigInterface'
  | 'tabsAnnotationDSL'
  | 'panesAnnotationDSL'
  | 'navigatorInterfaceCode'
  | 'treeNavigatorCode'
  | 'treeMutatorCode'
  | 'treeStructureExample'
  | 'treeTraversalCode'
  | 'navigatorBackCode'
  | 'treeMutatorOperationsCode'
  | 'tabOperationsCode'
  | 'paneOperationsCode'
  | 'backWithTabsCode'
  | 'backResultCode'
  | 'checkBackCode'
  | 'modalAnnotationBasic'
  | 'modalAnnotationContainer'
  | 'modalDSLConfig'
  | 'modalScreenExample'
  | 'modalNestedExample'
  | 'modalCrossModuleExample';
