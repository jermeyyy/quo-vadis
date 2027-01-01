@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.compose

import androidx.compose.ui.graphics.Color
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.TabNode
import com.jermey.quo.vadis.core.navigation.pane.PaneConfiguration
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe

private data object NestedBase : NavDestination
private data object NestedTop : NavDestination
private data object NestedList : NavDestination

/** Uncovered as soon as the top screen moves. */
private const val LEFT_EDGE = 1
private const val CENTER = SCENE_SIZE / 2

private val colors = mapOf(NestedBase to Color.Red, NestedTop to Color.Blue, NestedList to Color.Green)

private fun stack(key: String, parent: String?, vararg children: NavNode) =
    StackNode(NodeKey(key), parent?.let(::NodeKey), children.toList())

private fun tabs(key: String, parent: String, content: StackNode) =
    TabNode(NodeKey(key), NodeKey(parent), listOf(content), activeStackIndex = 0)

private fun pane(key: String, destination: NavDestination) =
    PaneConfiguration(stack(key, "panes", screen(destination, "$key-screen", key)))

/** Back gestures in tabs and panes that are the only content of a nested stack. */
class NestedContainerBackTest : FunSpec({

    fun base(parent: String) = screen(NestedBase, "base", parent)
    fun topTabs() = tabs("topTabs", "middle", stack("topTab", "topTabs", screen(NestedTop, "top", "topTab")))
    fun topPanes() = PaneNode(
        NodeKey("panes"), NodeKey("middle"), mapOf(PaneRole.Primary to pane("primary", NestedTop))
    )

    mapOf("tabs" to ::topTabs, "panes" to ::topPanes).forEach { (name, container) ->
        fun aboveRootScreen() = stack("root", null, base("root"), stack("middle", "root", container()))
        fun aboveTabScreen(): StackNode {
            val tab = stack("tab", "tabs", base("tab"), stack("middle", "tab", container()))
            return stack("root", null, tabs("tabs", "root", tab))
        }

        mapOf("the root" to ::aboveRootScreen, "a tab" to ::aboveTabScreen).forEach { (place, layout) ->
            test("a swipe in nested $name in $place previews the previous screen and goes back to it") {
                HostScene(layout(), colors = colors).use {
                    it.swipe()
                    it.composed shouldContainExactlyInAnyOrder listOf(NestedBase, NestedTop)
                    it.colorAt(LEFT_EDGE) shouldBe Color.Red
                    it.colorAt(CENTER) shouldBe Color.Blue

                    it.complete { colorAt(LEFT_EDGE) shouldBe Color.Red }
                    it.composed shouldContainExactly listOf(NestedBase)
                    it.colorAt(CENTER) shouldBe Color.Red
                }
            }

            test("cancelling a swipe in nested $name in $place stays there") {
                HostScene(layout(), colors = colors).use {
                    it.swipe()
                    it.cancel()
                    it.composed shouldContainExactly listOf(NestedTop)
                    it.colorAt(LEFT_EDGE) shouldBe Color.Blue
                }
            }
        }
    }

    test("a swipe in the second of two panes that fill the app previews the primary pane") {
        val panes = PaneNode(
            NodeKey("panes"),
            NodeKey("root"),
            mapOf(
                PaneRole.Primary to pane("primary", NestedList),
                PaneRole.Supporting to pane("supporting", NestedTop)
            ),
            activePaneRole = PaneRole.Supporting
        )
        HostScene(stack("root", null, panes), colors = colors).use {
            it.swipe()
            it.colorAt(LEFT_EDGE) shouldBe Color.Green
            it.colorAt(CENTER) shouldBe Color.Blue
            it.complete()
            it.composed shouldContainExactly listOf(NestedList)
        }
    }
})
