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
private data object Attachment : NavDestination

private const val MAX_BACK_STEPS = 10

/** Back navigation on a phone (one visible pane). */
class TreeNavigatorPaneBackTest : FunSpec({

    fun stack(key: String, parent: String, vararg destinations: NavDestination) = StackNode(
        key = NodeKey(key),
        parentKey = NodeKey(parent),
        children = destinations.map { ScreenNode(NodeKey("$key/$it"), NodeKey(key), it) }
    )

    /** Panes with `Inbox` and `Message`, on top of `Home` unless they are [onlyContent]. */
    fun navigator(
        activeRole: PaneRole,
        behavior: PaneBackBehavior = PaneBackBehavior.PopUntilScaffoldValueChange,
        primary: List<NavDestination> = listOf(Inbox),
        onlyContent: Boolean = false
    ): TreeNavigator {
        val home = ScreenNode(NodeKey("home"), NodeKey("root"), Home)
        val mail = PaneNode(
            key = NodeKey("mail"),
            parentKey = NodeKey("root"),
            paneConfigurations = mapOf(
                PaneRole.Primary to PaneConfiguration(stack("mail/primary", "mail", *primary.toTypedArray())),
                PaneRole.Supporting to PaneConfiguration(stack("mail/supporting", "mail", Message)),
                PaneRole.Extra to PaneConfiguration(stack("mail/extra", "mail", Attachment))
            ),
            activePaneRole = activeRole,
            backBehavior = behavior
        )
        return TreeNavigator(
            initialState = StackNode(NodeKey("root"), null, if (onlyContent) listOf(mail) else listOf(home, mail)),
            coroutineContext = Dispatchers.Unconfined
        )
    }

    /** The screens that back shows one after another, until it can't go back. Fails if it never ends. */
    fun TreeNavigator.screensOnBack(): List<NavDestination?> = buildList {
        while (navigateBack()) {
            add(state.value.activeLeaf()?.destination)
            check(size <= MAX_BACK_STEPS) { "Back never leaves the panes: $this" }
        }
    }

    test("back in the primary pane leaves the panes") {
        val navigator = navigator(PaneRole.Primary)

        navigator.navigateBack() shouldBe true

        navigator.state.value.activeLeaf()?.destination shouldBe Home
    }

    fun nestedPanes(innerBehavior: PaneBackBehavior, outerBehavior: PaneBackBehavior): TreeNavigator {
        val inner = PaneNode(
            key = NodeKey("inner"),
            parentKey = NodeKey("outer/supporting"),
            paneConfigurations = mapOf(
                PaneRole.Primary to PaneConfiguration(stack("inner/primary", "inner", Message))
            ),
            activePaneRole = PaneRole.Primary,
            backBehavior = innerBehavior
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
            backBehavior = outerBehavior
        )
        val home = ScreenNode(NodeKey("home"), NodeKey("root"), Home)
        return TreeNavigator(
            initialState = StackNode(NodeKey("root"), null, listOf(home, outer)),
            coroutineContext = Dispatchers.Unconfined
        )
    }

    PaneBackBehavior.entries.forEach { inner ->
        PaneBackBehavior.entries.forEach { outer ->
            test("back out of $inner panes inside another pane of $outer panes shows the outer primary pane") {
                nestedPanes(inner, outer).screensOnBack() shouldBe listOf(Inbox, Home)
            }
        }
    }

    test("back in another pane shows the primary pane, and then leaves the panes") {
        val navigator = navigator(PaneRole.Supporting)

        navigator.navigateBack() shouldBe true
        navigator.state.value.activeLeaf()?.destination shouldBe Inbox

        navigator.navigateBack() shouldBe true
        navigator.state.value.activeLeaf()?.destination shouldBe Home
    }

    PaneBackBehavior.entries.forEach { behavior ->
        test("with $behavior, back in the primary pane leaves the panes and keeps no empty pane") {
            navigator(PaneRole.Primary, behavior).screensOnBack() shouldBe listOf(Home)
        }

        listOf(PaneRole.Supporting, PaneRole.Extra).forEach { role ->
            test("with $behavior, back in the $role pane shows the primary pane, and then leaves the panes") {
                navigator(role, behavior).screensOnBack() shouldBe listOf(Inbox, Home)
            }
        }

        test("with $behavior, back stops in the primary pane if the panes are the only content") {
            val navigator = navigator(PaneRole.Supporting, behavior, onlyContent = true)
            navigator.canNavigateBack.value shouldBe true

            navigator.screensOnBack() shouldBe listOf(Inbox)

            navigator.state.value.activeLeaf()?.destination shouldBe Inbox
            navigator.canNavigateBack.value shouldBe false
        }
    }

    listOf(PaneBackBehavior.PopLatest, PaneBackBehavior.PopUntilCurrentDestinationChange).forEach { behavior ->
        test("with $behavior, back skips a primary pane without screens") {
            navigator(PaneRole.Supporting, behavior, primary = emptyList()).screensOnBack() shouldBe listOf(Home)
        }
    }
})
