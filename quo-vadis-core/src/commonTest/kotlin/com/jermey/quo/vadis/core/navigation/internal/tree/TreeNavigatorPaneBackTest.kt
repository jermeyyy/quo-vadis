@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.navigation.internal.tree

import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.activeLeaf
import com.jermey.quo.vadis.core.navigation.pane.PaneBackBehavior
import com.jermey.quo.vadis.core.navigation.pane.PaneConfiguration
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers

private data object Home : NavDestination
private data object Inbox : NavDestination
private data object Message : NavDestination

/** Back navigation on a phone (one visible pane) for panes with [PaneBackBehavior.PopUntilScaffoldValueChange]. */
class TreeNavigatorPaneBackTest : FunSpec({

    fun stack(key: String, parent: String, vararg destinations: NavDestination) = StackNode(
        key = NodeKey(key),
        parentKey = NodeKey(parent),
        children = destinations.map { ScreenNode(NodeKey("$key/$it"), NodeKey(key), it) }
    )

    /** `Home`, and on top of it panes with `Inbox` and `Message`. */
    fun navigator(activeRole: PaneRole) = TreeNavigator(
        initialState = StackNode(
            key = NodeKey("root"),
            parentKey = null,
            children = listOf(
                ScreenNode(NodeKey("home"), NodeKey("root"), Home),
                PaneNode(
                    key = NodeKey("mail"),
                    parentKey = NodeKey("root"),
                    paneConfigurations = mapOf(
                        PaneRole.Primary to PaneConfiguration(stack("mail/primary", "mail", Inbox)),
                        PaneRole.Supporting to PaneConfiguration(stack("mail/supporting", "mail", Message))
                    ),
                    activePaneRole = activeRole,
                    backBehavior = PaneBackBehavior.PopUntilScaffoldValueChange
                )
            )
        ),
        coroutineContext = Dispatchers.Unconfined
    )

    test("back in the primary pane leaves the panes") {
        val navigator = navigator(PaneRole.Primary)

        navigator.navigateBack() shouldBe true

        navigator.state.value.activeLeaf()?.destination shouldBe Home
    }

    test("back out of panes inside another pane shows the primary pane of the outer panes") {
        val inner = PaneNode(
            key = NodeKey("inner"),
            parentKey = NodeKey("outer/supporting"),
            paneConfigurations = mapOf(
                PaneRole.Primary to PaneConfiguration(stack("inner/primary", "inner", Message))
            ),
            activePaneRole = PaneRole.Primary,
            backBehavior = PaneBackBehavior.PopUntilScaffoldValueChange
        )
        val outer = PaneNode(
            key = NodeKey("outer"),
            parentKey = NodeKey("root"),
            paneConfigurations = mapOf(
                PaneRole.Primary to PaneConfiguration(stack("outer/primary", "outer", Inbox)),
                PaneRole.Supporting to PaneConfiguration(
                    StackNode(NodeKey("outer/supporting"), NodeKey("outer"), listOf(inner))
                )
            ),
            activePaneRole = PaneRole.Supporting,
            backBehavior = PaneBackBehavior.PopUntilScaffoldValueChange
        )
        val home = ScreenNode(NodeKey("home"), NodeKey("root"), Home)
        val navigator = TreeNavigator(
            initialState = StackNode(NodeKey("root"), null, listOf(home, outer)),
            coroutineContext = Dispatchers.Unconfined
        )

        navigator.navigateBack() shouldBe true
        navigator.state.value.activeLeaf()?.destination shouldBe Inbox

        navigator.navigateBack() shouldBe true
        navigator.state.value.activeLeaf()?.destination shouldBe Home
    }

    test("back in another pane shows the primary pane, and then leaves the panes") {
        val navigator = navigator(PaneRole.Supporting)

        navigator.navigateBack() shouldBe true
        navigator.state.value.activeLeaf()?.destination shouldBe Inbox

        navigator.navigateBack() shouldBe true
        navigator.state.value.activeLeaf()?.destination shouldBe Home
    }
})
