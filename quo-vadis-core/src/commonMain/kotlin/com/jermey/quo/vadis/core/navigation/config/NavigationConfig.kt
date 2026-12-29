package com.jermey.quo.vadis.core.navigation.config

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.registry.ContainerRegistry
import com.jermey.quo.vadis.core.registry.PaneRoleRegistry
import com.jermey.quo.vadis.core.registry.ScopeRegistry
import com.jermey.quo.vadis.core.registry.ScreenRegistry
import com.jermey.quo.vadis.core.registry.TransitionRegistry
import com.jermey.quo.vadis.core.registry.ModalRegistry
import com.jermey.quo.vadis.core.navigation.config.NavigationConfig.Companion.Empty
import com.jermey.quo.vadis.core.registry.DeepLinkRegistry
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.internal.config.CompositeNavigationConfig
import com.jermey.quo.vadis.core.navigation.internal.config.EmptyNavigationConfig
import kotlin.reflect.KClass

/**
 * Unified configuration for all navigation registries.
 *
 * NavigationConfig consolidates all navigation-related registries into a single
 * composable interface. This enables:
 * - Single-point configuration for NavigationHost
 * - Multi-module composition via the [plus] operator
 * - Type-safe initial state building via [buildNavNode]
 *
 * ## Purpose
 *
 * NavigationConfig serves as the central configuration point for the navigation system,
 * aggregating all registry interfaces needed for rendering, transitions, scoping,
 * wrappers, containers, and deep links.
 *
 * ## Multi-Module Support
 *
 * NavigationConfig supports composition via the [plus] operator, allowing multiple
 * feature modules to contribute their navigation configurations:
 *
 * ```kotlin
 * // In app module
 * val appConfig = featureAConfig + featureBConfig + featureCConfig
 * val navigator = rememberQuoVadisNavigator(MainTabs::class, appConfig)
 *
 * NavigationHost(navigator)  // Config is read from navigator
 * ```
 *
 * When combining configs, the second (right-hand) config takes priority for
 * duplicate registrations.
 *
 * ## KSP Integration
 *
 * The KSP processor generates implementations of this interface that aggregate
 * all registries from annotated destinations, wrappers, and transitions.
 *
 * @see ScreenRegistry for screen content rendering
 * @see ScopeRegistry for navigation scope membership
 * @see TransitionRegistry for destination-specific transitions
 * @see ContainerRegistry for container node builders and wrapper composables
 * @see DeepLinkRegistry for deep link handling
 */
interface NavigationConfig {

    /**
     * Registry for mapping destinations to composable screen content.
     *
     * Used by the navigation renderer to display the appropriate content
     * for each destination in the navigation tree.
     */
    val screenRegistry: ScreenRegistry

    /**
     * Registry for navigation scope membership.
     *
     * Used to determine whether a destination belongs to a container's
     * scope (TabNode/PaneNode) for scope-aware navigation.
     */
    val scopeRegistry: ScopeRegistry

    /**
     * Registry for destination-specific transition animations.
     *
     * Provides custom transitions defined via annotations on destination classes.
     */
    val transitionRegistry: TransitionRegistry

    /**
     * Registry for determining modal presentation of destinations and containers.
     *
     * Used by the navigation system to decide whether a destination should be
     * presented modally (e.g., bottom sheet, dialog, or full-screen overlay)
     * rather than with standard push navigation.
     */
    val modalRegistry: ModalRegistry
        get() = ModalRegistry.Empty

    /**
     * Registry for container node builders and wrapper composables.
     *
     * Maps destinations to their container structures (TabNode, PaneNode)
     * for automatic container creation during navigation, and provides
     * custom wrapper composables for tab bars, bottom navigation, and
     * multi-pane layouts.
     */
    val containerRegistry: ContainerRegistry

    /**
     * Registry for deep link URI parsing and destination creation.
     *
     * Enables URI-based navigation and destination creation. When no deep links
     * are registered, returns [DeepLinkRegistry.Empty] which provides no-op behavior.
     *
     * @see DeepLinkRegistry.Empty
     */
    val deepLinkRegistry: DeepLinkRegistry

    /**
     * Registry for mapping destinations to pane roles.
     *
     * Used by the navigation system to determine which pane a destination
     * belongs to when navigating inside a [PaneNode] context. Enables
     * transparent pane navigation where `navigate(destination)` automatically
     * routes to the correct pane's stack.
     *
     * @see PaneRoleRegistry
     */
    val paneRoleRegistry: PaneRoleRegistry
        get() = PaneRoleRegistry.Empty

    /**
     * Builds the initial NavNode for the given destination class.
     *
     * This method creates the appropriate navigation node structure for a destination,
     * including any required container nodes (TabNode, PaneNode) based on the
     * destination's container annotations.
     *
     * ## Usage
     *
     * ```kotlin
     * // Build a simple screen node
     * val node = config.buildNavNode(HomeScreen::class)
     *
     * // Build with explicit key
     * val node = config.buildNavNode(
     *     destinationClass = DetailScreen::class,
     *     key = "detail-123",
     *     parentKey = "root"
     * )
     * ```
     *
     * @param destinationClass The [KClass] of the destination to build a node for
     * @param key Optional explicit key for the node (auto-generated if null)
     * @param parentKey Optional key of the parent node
     * @return The constructed [NavNode], or null if the destination class is not registered
     */
    fun buildNavNode(
        destinationClass: KClass<out NavDestination>,
        key: String? = null,
        parentKey: String? = null
    ): NavNode?

    /**
     * Configs of the modules that this config's module depends on directly.
     *
     * Generated configs list them for [withDependencies]. It is empty for hand-written configs.
     */
    @InternalQuoVadisApi
    val dependencies: List<NavigationConfig> get() = emptyList()

    /**
     * Sets a fallback node resolver for cross-config destination resolution.
     *
     * Used internally by [CompositeNavigationConfig] to enable container references
     * that span multiple combined configs.
     *
     * @param resolver Function to resolve destinations not found in this config,
     *   or null to clear the resolver
     */
    @InternalQuoVadisApi
    fun setNodeResolver(resolver: ((KClass<out NavDestination>, String?, String?) -> NavNode?)?) {
        // Default no-op for implementations that don't need cross-config resolution
    }

    /**
     * Combines this config with another, returning a composite config.
     *
     * The composite config merges all registries from both configs, with the
     * [other] (right-hand) config taking priority for any duplicate registrations.
     *
     * ## Usage
     *
     * ```kotlin
     * val combinedConfig = baseConfig + featureConfig
     *
     * // Chaining multiple configs
     * val appConfig = config1 + config2 + config3
     * ```
     *
     * ## Priority Rules
     *
     * When both configs provide values for the same lookup:
     * - [other]'s registry is checked first
     * - [this]'s registry is checked as fallback
     *
     * @param other The config to combine with this one
     * @return A new [NavigationConfig] combining both configs
     */
    operator fun plus(other: NavigationConfig): NavigationConfig

    /**
     * Companion object providing default implementations.
     */
    companion object {
        /**
         * Empty configuration with no registrations.
         *
         * All registries return their respective [Empty] implementations.
         * Useful as a starting point or for testing.
         *
         * ## Identity Element
         *
         * [Empty] acts as an identity element for the [plus] operator:
         * - `Empty + config` returns `config`
         * - `config + Empty` returns `config`
         */
        val Empty: NavigationConfig = EmptyNavigationConfig
    }
}

/**
 * Combines this generated config with the generated configs of all modules it depends on, directly or through other
 * modules.
 *
 * ## Usage
 *
 * ```kotlin
 * val config = ComposeAppNavigationConfig.withDependencies()
 *
 * // Hand-written configs can still be added
 * val extended = ComposeAppNavigationConfig.withDependencies() + dynamicConfig
 * ```
 *
 * ## Order
 *
 * The configs are combined as with [NavigationConfig.plus], so later ones take priority. Every module comes after the
 * modules it depends on, and this config is last. Modules that don't depend on each other are ordered by the name of
 * their config. Tabs that several modules add to one container appear in the same order. Use
 * [plus][NavigationConfig.plus] instead if you need another order.
 *
 * ## Limits
 *
 * With KSP, only dependencies of the `commonMain` source set are included. Modules behind one that doesn't use the
 * Quo Vadis Gradle plugin may be missing. Add such modules with [plus][NavigationConfig.plus].
 *
 * @return The combined config, or this config if it has no dependencies
 */
@OptIn(InternalQuoVadisApi::class)
fun NavigationConfig.withDependencies(): NavigationConfig {
    val own = parts()
    val visited = own.toMutableSet()
    val collected = mutableListOf<NavigationConfig>()

    fun visit(config: NavigationConfig) {
        if (!visited.add(config)) return
        config.dependencies.forEach(::visit)
        collected += config
    }

    own.forEach { it.dependencies.forEach(::visit) }
    return (collected + this).reduce(NavigationConfig::plus)
}

/** The configs that were combined into this one, or just this one. */
private fun NavigationConfig.parts(): List<NavigationConfig> =
    if (this is CompositeNavigationConfig) primary.parts() + secondary.parts() else listOf(this)
