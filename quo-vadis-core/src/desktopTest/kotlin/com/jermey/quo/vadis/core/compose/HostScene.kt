@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.compose

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.jermey.quo.vadis.core.registry.ContainerRegistry
import com.jermey.quo.vadis.core.registry.ModalRegistry
import com.jermey.quo.vadis.core.registry.ScreenRegistry
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image

private const val FRAME_NANOS = 16_000_000L
private const val SWIPE_FRAMES = 5
internal const val SETTLE_FRAMES = 60
internal const val SCENE_SIZE = 200

internal fun screen(destination: NavDestination, key: String, parent: String) =
    ScreenNode(NodeKey(key), NodeKey(parent), destination)

/** Renders [NavigationHost] frame by frame, and sends it back gestures the way a platform does. */
internal class HostScene(
    initialState: NavNode,
    modalRegistry: ModalRegistry = ModalRegistry.Empty,
    containerRegistry: ContainerRegistry = ContainerRegistry.Empty,
    private val colors: Map<NavDestination, Color> = emptyMap(),
) : AutoCloseable {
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
            Box(Modifier.fillMaxSize().background(colors[destination] ?: Color.Transparent))
        }

        override fun hasContent(destination: NavDestination) = true
    }
    private var time = 0L
    private var lastFrame: Image? = null
    private val scene = ImageComposeScene(SCENE_SIZE, SCENE_SIZE) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
            NavigationHost(
                navigator = navigator,
                screenRegistry = registry,
                containerRegistry = containerRegistry,
                modalRegistry = modalRegistry,
            )
        }
    }

    init {
        settle()
    }

    fun frames(count: Int) = repeat(count) {
        lastFrame = scene.render(time)
        time += FRAME_NANOS
    }

    /** The color at [x] in the last rendered frame, in the middle of the height. */
    fun colorAt(x: Int): Color = Color(Bitmap.makeFromImage(checkNotNull(lastFrame)).getColor(x, SCENE_SIZE / 2))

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

    fun complete(eachFrame: HostScene.() -> Unit = {}) {
        input.backCompleted()
        repeat(SETTLE_FRAMES) {
            frames(1)
            eachFrame()
        }
    }

    fun cancel() {
        input.backCancelled()
        settle()
    }

    override fun close() = scene.close()
}
