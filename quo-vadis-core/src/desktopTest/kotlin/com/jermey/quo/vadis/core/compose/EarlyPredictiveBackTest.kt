@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.compose

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.internal.tree.TreeNavigator
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.registry.ScreenRegistry
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers

private data object ListScreen : NavDestination
private data object DetailScreen : NavDestination
private data object ExtraScreen : NavDestination

private const val FRAME_NANOS = 16_000_000L
private const val SETTLE_FRAMES = 60
private const val SWIPE_FRAMES = 5
private const val SCENE_SIZE = 200
private const val SAVED_VALUE = 42

/** Well inside the default opening animation, which takes 300 ms (19 frames). */
private const val EARLY = 6

/** The last frame of the opening animation. */
private const val ANIMATION_END = 19

private fun screen(destination: NavDestination, key: String, parent: String) =
    ScreenNode(NodeKey(key), NodeKey(parent), destination)

/** Renders [NavigationHost] frame by frame, and sends it back gestures the way a platform does. */
private class HostScene(initialState: NavNode) : AutoCloseable {
    val navigator = TreeNavigator(initialState = initialState, coroutineContext = Dispatchers.Unconfined)

    /** Destinations that are composed now. A destination that is composed twice is listed twice. */
    val composed = mutableListOf<NavDestination>()

    /** The latest `rememberSaveable` state of each destination. */
    val saved = mutableMapOf<NavDestination, MutableIntState>()

    /** How often the content of each destination entered the composition. */
    val entered = mutableMapOf<NavDestination, Int>()

    private val input = DirectNavigationEventInput()
    private val owner = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(input) }
    }
    private val registry = object : ScreenRegistry {
        @Composable
        override fun Content(
            destination: NavDestination,
            sharedTransitionScope: SharedTransitionScope?,
            animatedVisibilityScope: AnimatedVisibilityScope?,
        ) {
            saved[destination] = rememberSaveable { mutableIntStateOf(0) }
            DisposableEffect(Unit) {
                composed += destination
                entered[destination] = (entered[destination] ?: 0) + 1
                onDispose { composed -= destination }
            }
            Box(Modifier.fillMaxSize())
        }

        override fun hasContent(destination: NavDestination) = true
    }
    private var time = 0L
    private val scene = ImageComposeScene(SCENE_SIZE, SCENE_SIZE) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
            NavigationHost(navigator = navigator, screenRegistry = registry)
        }
    }

    init {
        settle()
    }

    fun frames(count: Int) = repeat(count) {
        scene.render(time)
        time += FRAME_NANOS
    }

    fun settle() = frames(SETTLE_FRAMES)

    /** Moves the finger, but doesn't lift it. */
    fun swipe() {
        input.backStarted(NavigationEvent(progress = 0f))
        frames(1)
        repeat(SWIPE_FRAMES) {
            input.backProgressed(NavigationEvent(progress = (it + 1f) / SWIPE_FRAMES))
            frames(1)
        }
    }

    fun complete() {
        input.backCompleted()
        settle()
    }

    fun cancel() {
        input.backCancelled()
        settle()
    }

    override fun close() = scene.close()
}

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
