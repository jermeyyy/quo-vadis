@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.compose

import androidx.compose.ui.graphics.Color
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.pane.PaneBackBehavior
import com.jermey.quo.vadis.core.navigation.pane.PaneConfiguration
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private data object PaneBase : NavDestination
private data object PaneList : NavDestination
private data object PaneDetail : NavDestination

/** Uncovered as soon as the top screen moves. */
private const val LEFT_EDGE = 1
private const val CENTER = SCENE_SIZE / 2

private val colors = mapOf(PaneBase to Color.Red, PaneList to Color.Green, PaneDetail to Color.Blue)

/** Back gestures at the root of a pane, when one pane is visible. */
class PaneBackGestureTest : FunSpec({

    fun pane(key: String, destination: NavDestination) = PaneConfiguration(
        StackNode(NodeKey(key), NodeKey("panes"), listOf(screen(destination, "$key-screen", key)))
    )

    PaneBackBehavior.entries.forEach { behavior ->
        test("with $behavior, a swipe shows the primary pane, and the next one leaves the panes") {
            val panes = PaneNode(
                key = NodeKey("panes"),
                parentKey = NodeKey("root"),
                paneConfigurations = mapOf(
                    PaneRole.Primary to pane("primary", PaneList),
                    PaneRole.Supporting to pane("supporting", PaneDetail)
                ),
                activePaneRole = PaneRole.Supporting,
                backBehavior = behavior
            )
            val root = StackNode(NodeKey("root"), null, listOf(screen(PaneBase, "base", "root"), panes))

            HostScene(root, colors = colors).use {
                it.swipe()
                it.colorAt(LEFT_EDGE) shouldBe Color.Green
                it.colorAt(CENTER) shouldBe Color.Blue
                it.complete()
                it.composed shouldContainExactly listOf(PaneList)

                it.swipe()
                it.colorAt(LEFT_EDGE) shouldBe Color.Red
                it.colorAt(CENTER) shouldBe Color.Green
                it.complete()
                it.composed shouldContainExactly listOf(PaneBase)
            }
        }
    }
})
