package com.jermey.quo.vadis.core.codegen

import androidx.compose.ui.unit.dp
import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.dsl.ContainerBuilder
import com.jermey.quo.vadis.core.dsl.NavigationConfigBuilder
import com.jermey.quo.vadis.core.dsl.PaneEntry
import com.jermey.quo.vadis.core.dsl.StackScreenEntry
import com.jermey.quo.vadis.core.dsl.TabEntry
import com.jermey.quo.vadis.core.dsl.internal.BuiltPaneContent
import com.jermey.quo.vadis.core.dsl.internal.BuiltPanesConfig
import com.jermey.quo.vadis.core.dsl.internal.BuiltTabsConfig
import com.jermey.quo.vadis.core.navigation.config.NavigationConfig
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.ScopeKey
import com.jermey.quo.vadis.core.navigation.pane.PaneBackBehavior
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import com.jermey.quo.vadis.core.registry.PaneRoleRegistry
import kotlin.reflect.KClass

/**
 * Receives a module's navigation data from generated code, as a flat list of calls.
 *
 * Every function takes plain values, without lambdas or reified types, to keep the code that the compiler plugin
 * emits simple. Container items name their container, which must be declared first.
 */
@InternalQuoVadisApi
@Suppress("TooManyFunctions") // One function per kind of generated entry
class GeneratedConfigSpec internal constructor() {

    private class Stack(val scopeKey: ScopeKey) {
        val screens = mutableListOf<StackScreenEntry>()
    }

    private class Tabs(val scopeKey: ScopeKey) {
        val items = mutableListOf<TabEntry>()
    }

    private class Panes(val scopeKey: ScopeKey, val backBehavior: PaneBackBehavior) {
        val rootsByRole = linkedMapOf<PaneRole, NavDestination?>()
    }

    private val builder = NavigationConfigBuilder()
    private val stacks = linkedMapOf<KClass<out NavDestination>, Stack>()
    private val tabs = linkedMapOf<KClass<out NavDestination>, Tabs>()
    private val panes = linkedMapOf<KClass<out NavDestination>, Panes>()
    private val paneRoles = mutableMapOf<ScopeKey, MutableMap<KClass<out NavDestination>, PaneRole>>()

    private val declaredRoots = linkedSetOf<KClass<out NavDestination>>()

    /** Tab containers whose tabs are all in other modules. The configs of those modules build them. */
    private val containersWithoutTabs get() = tabs.filterValues { it.items.isEmpty() }.keys

    internal val roots: Set<KClass<out NavDestination>> get() = declaredRoots - containersWithoutTabs
    internal val tabsWrapperKeys = mutableSetOf<String>()
    internal val paneWrapperKeys = mutableSetOf<String>()

    internal val paneRoleRegistry: PaneRoleRegistry by lazy {
        if (paneRoles.isEmpty()) PaneRoleRegistry.Empty else MapPaneRoleRegistry(paneRoles)
    }

    /** Declares a stack container. */
    fun stack(container: KClass<out NavDestination>, scopeKey: String) {
        stacks[container] = Stack(ScopeKey(scopeKey))
    }

    /** Adds a screen to a stack, start destination first. [instance] is set if the destination is an object. */
    fun stackScreen(
        container: KClass<out NavDestination>,
        destination: KClass<out NavDestination>,
        instance: NavDestination?
    ) {
        val screens = stacks.getValue(container).screens
        // Only the root screen is created up front, so only the root needs its instance.
        val root = instance.takeIf { screens.isEmpty() }
        screens += StackScreenEntry(root, destination, destination.simpleName ?: "screen-${screens.size}")
    }

    /** Declares a tab container. */
    fun tabs(container: KClass<out NavDestination>, scopeKey: String) {
        tabs[container] = Tabs(ScopeKey(scopeKey))
    }

    /** Adds a tab that shows a single screen. */
    fun screenTab(
        container: KClass<out NavDestination>,
        destination: KClass<out NavDestination>,
        instance: NavDestination,
        isDefault: Boolean
    ) {
        tabs.getValue(container).items += TabEntry.FlatScreen(instance, destination, null, null, isDefault)
    }

    /** Adds a tab that holds another container. */
    fun containerTab(
        container: KClass<out NavDestination>,
        nested: KClass<out NavDestination>,
        isDefault: Boolean
    ) {
        tabs.getValue(container).items += TabEntry.ContainerReference(nested, null, null, isDefault)
    }

    /** Declares a pane container. */
    fun panes(container: KClass<out NavDestination>, scopeKey: String, backBehavior: PaneBackBehavior) {
        panes[container] = Panes(ScopeKey(scopeKey), backBehavior)
    }

    /** Adds a pane. [root] is null if the pane's destination needs arguments and can't be created up front. */
    fun pane(container: KClass<out NavDestination>, role: PaneRole, root: NavDestination?) {
        panes.getValue(container).rootsByRole[role] = root
    }

    /** Adds [destination] to the scope named [scopeKey]. */
    fun scopeMember(scopeKey: String, destination: KClass<out NavDestination>) {
        builder.scopes.getOrPut(ScopeKey(scopeKey)) { mutableSetOf() } += destination
    }

    /** Routes [destination] to the pane with [role] when it is navigated to inside [scopeKey]. */
    fun paneRole(scopeKey: String, destination: KClass<out NavDestination>, role: PaneRole) {
        paneRoles.getOrPut(ScopeKey(scopeKey)) { mutableMapOf() }[destination] = role
    }

    /** Sets the transition of [destination]. */
    fun transition(destination: KClass<out NavDestination>, transition: NavTransition) {
        builder.transitions[destination] = transition
    }

    /** Marks [destination] as modal. */
    fun modal(destination: KClass<out NavDestination>) {
        builder.modalDestinations += destination
    }

    /** Marks the container whose scope is [scopeKey] as modal. */
    fun modalContainer(scopeKey: String) {
        builder.modalContainer(scopeKey)
    }

    /** Registers the qualified name of a tab container that has a custom wrapper. */
    fun tabsWrapper(key: String) {
        tabsWrapperKeys += key
    }

    /** Registers the qualified name of a pane container that has a custom wrapper. */
    fun paneWrapper(key: String) {
        paneWrapperKeys += key
    }

    /** Marks [container] as usable for the root of a navigator. */
    fun root(container: KClass<out NavDestination>) {
        declaredRoots += container
    }

    internal fun buildConfig(): NavigationConfig {
        stacks.forEach { (container, stack) ->
            builder.containers[container] = ContainerBuilder.Stack(container, stack.scopeKey, stack.screens.toList())
        }
        (tabs - containersWithoutTabs).forEach { (container, tabs) ->
            val initialTab = tabs.items.indexOfFirst { it.isDefault }.coerceAtLeast(0)
            val config = BuiltTabsConfig(tabs.items.toList(), initialTab)
            builder.containers[container] = ContainerBuilder.Tabs(container, tabs.scopeKey, config)
        }
        panes.forEach { (container, panes) ->
            builder.containers[container] = ContainerBuilder.Panes(container, panes.scopeKey, panes.toConfig())
        }
        return builder.build()
    }

    private fun Panes.toConfig() = BuiltPanesConfig(
        panes = rootsByRole.mapValues { (role, root) ->
            PaneEntry(role, weight = 1f, minWidth = 0.dp, content = BuiltPaneContent(root, isAlwaysVisible = false))
        },
        initialPane = PaneRole.Primary,
        backBehavior = backBehavior
    )
}

private class MapPaneRoleRegistry(
    private val roles: Map<ScopeKey, Map<KClass<out NavDestination>, PaneRole>>
) : PaneRoleRegistry {

    override fun getPaneRole(scopeKey: ScopeKey, destination: NavDestination): PaneRole? =
        getPaneRole(scopeKey, destination::class)

    override fun getPaneRole(scopeKey: ScopeKey, destinationClass: KClass<out NavDestination>): PaneRole? =
        roles[scopeKey]?.get(destinationClass)
}
