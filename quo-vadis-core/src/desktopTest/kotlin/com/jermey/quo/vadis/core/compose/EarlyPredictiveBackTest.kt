@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.compose

import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.StackNode
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe

private data object ListScreen : NavDestination
private data object DetailScreen : NavDestination
private data object ExtraScreen : NavDestination

private const val SAVED_VALUE = 42

/** Well inside the default opening animation, which takes 300 ms (19 frames). */
private const val EARLY = 6

/** The last frame of the opening animation. */
private const val ANIMATION_END = 19

/**
 * A back gesture that starts while the opening animation still runs. The previous screen is then both the exiting
 * content of the animation and the preview of the gesture, but it can be composed only once.
 */
class EarlyPredictiveBackTest : FunSpec({

    // Frames between opening the screen and the gesture
    val delays = listOf(1, EARLY, 2 * EARLY, ANIMATION_END - 1, ANIMATION_END, ANIMATION_END + 1, SETTLE_FRAMES)

    fun listStack() = StackNode(NodeKey("root"), null, listOf(screen(ListScreen, "list", "root")))

    fun openDetailAndSwipe(delay: Int, initialState: NavNode = listStack(), check: HostScene.() -> Unit) =
        HostScene(initialState).use { host ->
            host.saved.getValue(ListScreen).intValue = SAVED_VALUE
            host.navigator.navigate(DetailScreen)
            host.frames(delay)
            host.swipe()
            host.check()
        }

    delays.forEach { delay ->
        test("swipe $delay frames after opening previews the previous screen once") {
            openDetailAndSwipe(delay) {
                composed shouldContainExactlyInAnyOrder listOf(ListScreen, DetailScreen)
                saved.getValue(ListScreen).intValue shouldBe SAVED_VALUE
            }
        }

        test("completing a swipe $delay frames after opening goes back and keeps saved state") {
            openDetailAndSwipe(delay) {
                complete()
                navigator.currentDestination.value shouldBe ListScreen
                composed shouldContainExactly listOf(ListScreen)
                saved.getValue(ListScreen).intValue shouldBe SAVED_VALUE
            }
        }

        test("cancelling a swipe $delay frames after opening stays and keeps saved state") {
            openDetailAndSwipe(delay) {
                saved.getValue(DetailScreen).intValue = SAVED_VALUE
                cancel()
                navigator.currentDestination.value shouldBe DetailScreen
                composed shouldContainExactly listOf(DetailScreen)
                saved.getValue(DetailScreen).intValue shouldBe SAVED_VALUE

                swipe()
                complete()
                composed shouldContainExactly listOf(ListScreen)
                saved.getValue(ListScreen).intValue shouldBe SAVED_VALUE
            }
        }
    }

    test("an early swipe moves the previous screen into the preview without recreating it") {
        openDetailAndSwipe(delay = EARLY) {
            entered[ListScreen] shouldBe 1
            complete()
            entered[ListScreen] shouldBe 1
        }
    }

    test("an early swipe that removes a whole container previews the screen inside the exiting stack once") {
        // The preview shows the "list" screen itself, but the exiting content is the stack around it
        val exiting = StackNode(NodeKey("first"), NodeKey("root"), listOf(screen(ListScreen, "list", "first")))
        val entering = StackNode(NodeKey("second"), NodeKey("root"), listOf(screen(DetailScreen, "detail", "second")))
        HostScene(StackNode(NodeKey("root"), null, listOf(exiting))).use { host ->
            host.saved.getValue(ListScreen).intValue = SAVED_VALUE
            @Suppress("DEPRECATION")
            host.navigator.updateState(StackNode(NodeKey("root"), null, listOf(exiting, entering)))
            host.frames(EARLY)
            host.swipe()
            host.composed shouldContainExactlyInAnyOrder listOf(ListScreen, DetailScreen)

            host.complete()
            host.composed shouldContainExactly listOf(ListScreen)
            host.saved.getValue(ListScreen).intValue shouldBe SAVED_VALUE
        }
    }

    test("an early swipe after opening two screens quickly previews the middle screen once") {
        HostScene(listStack()).use { host ->
            host.navigator.navigate(DetailScreen)
            host.frames(EARLY)
            host.saved.getValue(DetailScreen).intValue = SAVED_VALUE
            host.navigator.navigate(ExtraScreen)
            host.frames(EARLY)
            host.swipe()
            host.composed.groupingBy { it }.eachCount().values.max() shouldBe 1

            host.complete()
            host.composed shouldContainExactly listOf(DetailScreen)
            host.saved.getValue(DetailScreen).intValue shouldBe SAVED_VALUE
        }
    }
})
