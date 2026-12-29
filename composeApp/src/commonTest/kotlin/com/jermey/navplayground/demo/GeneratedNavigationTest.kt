package com.jermey.navplayground.demo

import com.jermey.feature2.api.AuthFlowDestination
import com.jermey.navplayground.navigation.ContainerDemoDestination
import com.jermey.navplayground.navigation.DemoTabs
import com.jermey.navplayground.navigation.ExploreTab
import com.jermey.navplayground.navigation.HomeTab
import com.jermey.navplayground.navigation.MainTabs
import com.jermey.navplayground.navigation.MessagesPane
import com.jermey.navplayground.navigation.NavigationMenuDestination
import com.jermey.navplayground.navigation.ProfileTab
import com.jermey.navplayground.navigation.StateDrivenDemoDestination
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.internal.tree.TreeNavigator
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.TabNode
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import kotlinx.coroutines.Dispatchers
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Checks the navigation generated for all demo modules. CI runs it with both backends of the Gradle plugin, so it
 * fails if one of them generates something else.
 */
class GeneratedNavigationTest {

    private val config = NavigationModule().navigationConfig()

    private fun build(container: KClass<out NavDestination>): NavNode = assertNotNull(config.buildNavNode(container))

    private fun startOf(node: NavNode): NavDestination? = when (node) {
        is ScreenNode -> node.destination
        is StackNode -> node.children.lastOrNull()?.let(::startOf)
        is TabNode -> startOf(node.activeStack)
        is PaneNode -> node.paneContent(PaneRole.Primary)?.let(::startOf)
    }

    @Test
    fun mainTabsContainTheTabsOfAllModules() {
        val tabs = assertIs<TabNode>(build(MainTabs::class))

        assertEquals("mainTabs", tabs.key.value)
        assertEquals(HomeTab, startOf(tabs))
        assertEquals(ExploreTab.Feed, startOf(tabs.stacks[1]))
        assertTrue(config.containerRegistry.hasTabsContainer(assertNotNull(tabs.wrapperKey)))
    }

    @Test
    fun stacksStartAtTheirStartDestination() {
        assertEquals(AuthFlowDestination.Login, startOf(build(AuthFlowDestination::class)))
        assertEquals("auth", config.scopeRegistry.getScopeKey(AuthFlowDestination.Register)?.value)
    }

    @Test
    fun panesHaveAllRoles() {
        val panes = assertIs<PaneNode>(build(MessagesPane::class))

        assertEquals(setOf(PaneRole.Primary, PaneRole.Supporting), panes.paneConfigurations.keys)
        assertEquals(MessagesPane.ConversationList, startOf(panes))
        assertTrue(config.containerRegistry.hasPaneContainer(assertNotNull(panes.wrapperKey)))
    }

    @Test
    fun containersWithArgumentsAreFoundByInstance() {
        val container = config.containerRegistry.getContainerInfo(ContainerDemoDestination(itemId = 7))

        assertEquals(ContainerDemoDestination::class, container?.containerClass)
    }

    @Test
    fun wrappersCanReferToACompanionObject() {
        listOf(DemoTabs::class, StateDrivenDemoDestination::class).forEach { container ->
            val tabs = assertIs<TabNode>(build(container))
            assertTrue(config.containerRegistry.hasTabsContainer(assertNotNull(tabs.wrapperKey)))
        }
    }

    @Test
    fun screensOfAllModulesAreRegistered() {
        listOf(
            HomeTab,
            ExploreTab.Detail(itemId = "1"),
            AuthFlowDestination.Login,
            StateDrivenDemoDestination.DemoTab.Home,
            NavigationMenuDestination
        ).forEach { assertTrue(config.screenRegistry.hasContent(it), "$it has no screen") }
        assertFalse(config.screenRegistry.hasContent(MainTabs))
    }

    @Test
    fun modalsAndTransitionsAreRegistered() {
        assertTrue(config.modalRegistry.isModalDestination(NavigationMenuDestination::class))
        assertFalse(config.modalRegistry.isModalDestination(AuthFlowDestination.Login::class))
        assertNotNull(config.transitionRegistry.getTransition(ExploreTab.Detail::class))
        assertNull(config.transitionRegistry.getTransition(AuthFlowDestination.Login::class))
    }

    @Test
    fun deepLinksOfAllModulesResolve() {
        val links = config.deepLinkRegistry

        assertEquals(AuthFlowDestination.Login, links.resolve("app://auth/login"))
        assertEquals(HomeTab, links.resolve("app://main/home"))
        assertEquals("app://explore/detail/42", links.createUri(ExploreTab.Detail(itemId = "42")))
        assertTrue("messages/conversation/{conversationId}" in links.getRegisteredPatterns())
    }

    @Test
    fun setRootDestinationReplacesTheTreeAndBuildsContainers() {
        val navigator = TreeNavigator(config, build(MainTabs::class), Dispatchers.Unconfined)
        fun rootContent(): NavNode = assertIs<StackNode>(navigator.state.value).children.single()

        navigator.setRootDestination(AuthFlowDestination.Login)
        assertEquals(AuthFlowDestination.Login, assertIs<ScreenNode>(rootContent()).destination)

        navigator.setRootDestination(ProfileTab)
        val tabs = assertIs<TabNode>(rootContent())
        assertEquals(ProfileTab, startOf(tabs))
        assertTrue(config.containerRegistry.hasTabsContainer(assertNotNull(tabs.wrapperKey)))

        navigator.setRootDestination(MessagesPane.ConversationList)
        assertEquals(MessagesPane.ConversationList, startOf(assertIs<PaneNode>(rootContent())))
    }
}
