@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class)

package com.jermey.quo.vadis.core.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jermey.quo.vadis.core.compose.scope.TabsContainerScope
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.TabNode
import com.jermey.quo.vadis.core.registry.ContainerRegistry
import com.jermey.quo.vadis.core.registry.ModalRegistry
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlin.reflect.KClass

private data object BaseScreen : NavDestination
private data object FirstModal : NavDestination
private data object SecondModal : NavDestination

private const val SAVED_VALUE = 42
private const val MODAL_STACK = "modalStack"

/** Uncovered as soon as the top screen moves. */
private const val LEFT_EDGE = 1
private const val TAB_BAR_WIDTH = 20
private const val CENTER = SCENE_SIZE / 2

private val colors = mapOf(BaseScreen to Color.Red, FirstModal to Color.Green, SecondModal to Color.Blue)

private val modals = object : ModalRegistry {
    override fun isModalDestination(destinationClass: KClass<*>) =
        destinationClass == FirstModal::class || destinationClass == SecondModal::class

    override fun isModalContainer(containerKey: String) = containerKey == MODAL_STACK
}

/** Draws a tab bar at the right edge. */
private val tabBar = object : ContainerRegistry by ContainerRegistry.Empty {
    @Composable
    override fun TabsContainer(tabNodeKey: String, scope: TabsContainerScope, content: @Composable () -> Unit) {
        Row {
            Box(Modifier.weight(1f)) { content() }
            Box(Modifier.width(TAB_BAR_WIDTH.dp).fillMaxHeight().background(Color.Yellow))
        }
    }
}

private fun stack(key: String, parent: String?, vararg children: NavNode) =
    StackNode(NodeKey(key), parent?.let(::NodeKey), children.toList())

/** A back gesture on a modal. The screens below it are composed already, so the gesture must not compose them again. */
class ModalPredictiveBackTest : FunSpec({

    fun host(initialState: NavNode, check: HostScene.() -> Unit) =
        HostScene(initialState, modals, colors = colors).use(check)

    fun base(parent: String = "root") = screen(BaseScreen, "base", parent)
    fun stackedModals(key: String = "root", parent: String? = null) =
        stack(key, parent, base(key), screen(FirstModal, "first", key), screen(SecondModal, "second", key))

    test("a swipe on a modal moves the modal and keeps the screen below in place") {
        host(stack("root", null, base(), screen(FirstModal, "first", "root"))) {
            swipe()
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, FirstModal)
            colorAt(LEFT_EDGE) shouldBe Color.Red
            colorAt(CENTER) shouldBe Color.Green

            complete { colorAt(LEFT_EDGE) shouldBe Color.Red }
            composed shouldContainExactly listOf(BaseScreen)
            colorAt(CENTER) shouldBe Color.Red
            entered[BaseScreen] shouldBe 1
        }
    }

    test("a swipe on stacked modals moves only the top modal") {
        host(stackedModals()) {
            swipe()
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, FirstModal, SecondModal)
            colorAt(LEFT_EDGE) shouldBe Color.Green
            colorAt(CENTER) shouldBe Color.Blue
        }
    }

    test("completing swipes on stacked modals removes them one by one and keeps saved state") {
        host(stackedModals()) {
            saved.getValue(BaseScreen).intValue = SAVED_VALUE
            saved.getValue(FirstModal).intValue = SAVED_VALUE

            swipe()
            complete { colorAt(LEFT_EDGE) shouldBe Color.Green }
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, FirstModal)
            colorAt(CENTER) shouldBe Color.Green
            saved.getValue(FirstModal).intValue shouldBe SAVED_VALUE

            swipe()
            complete { colorAt(LEFT_EDGE) shouldBe Color.Red }
            composed shouldContainExactly listOf(BaseScreen)
            saved.getValue(BaseScreen).intValue shouldBe SAVED_VALUE
            entered.values.toSet() shouldBe setOf(1)
        }
    }

    test("cancelling a swipe on stacked modals returns the top modal and keeps saved state") {
        host(stackedModals()) {
            saved.getValue(SecondModal).intValue = SAVED_VALUE
            swipe()
            cancel()
            navigator.currentDestination.value shouldBe SecondModal
            colorAt(LEFT_EDGE) shouldBe Color.Blue
            saved.getValue(SecondModal).intValue shouldBe SAVED_VALUE
            entered.values.toSet() shouldBe setOf(1)
        }
    }

    test("a swipe right after opening the second modal works") {
        host(stack("root", null, base(), screen(FirstModal, "first", "root"))) {
            navigator.navigate(SecondModal)
            frames(1)
            swipe()
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, FirstModal, SecondModal)
            complete()
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, FirstModal)
        }
    }

    fun inTab(content: StackNode) =
        stack("root", null, TabNode(NodeKey("tabs"), NodeKey("root"), listOf(content), activeStackIndex = 0))

    test("a swipe on stacked modals inside a tab moves only the top modal") {
        host(inTab(stackedModals("tab", "tabs"))) {
            swipe()
            colorAt(LEFT_EDGE) shouldBe Color.Green
            complete()
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, FirstModal)
        }
    }

    fun modalStack(parent: String) = stack(MODAL_STACK, parent, screen(SecondModal, "second", MODAL_STACK))

    test("a swipe that removes a modal stack keeps the stack below in place") {
        host(stack("root", null, stack("baseStack", "root", base("baseStack")), modalStack("root"))) {
            swipe()
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, SecondModal)
            colorAt(LEFT_EDGE) shouldBe Color.Red
            colorAt(CENTER) shouldBe Color.Blue
            complete()
            composed shouldContainExactly listOf(BaseScreen)
        }
    }

    test("a swipe that removes a modal stack inside a tab keeps the screen below in place") {
        host(inTab(stack("tab", "tabs", base("tab"), modalStack("tab")))) {
            swipe()
            composed shouldContainExactlyInAnyOrder listOf(BaseScreen, SecondModal)
            colorAt(LEFT_EDGE) shouldBe Color.Red
            colorAt(CENTER) shouldBe Color.Blue
            complete()
            composed shouldContainExactly listOf(BaseScreen)
        }
    }

    test("a swipe that removes a container inside a tab keeps the tab bar in place") {
        val container = stack("container", "tab", screen(SecondModal, "second", "container"))
        HostScene(inTab(stack("tab", "tabs", base("tab"), container)), ModalRegistry.Empty, tabBar, colors).use {
            it.swipe()
            it.colorAt(SCENE_SIZE - 1) shouldBe Color.Yellow
            it.colorAt(LEFT_EDGE) shouldBe Color.Red
            it.colorAt(CENTER) shouldBe Color.Blue
            it.complete()
            it.colorAt(CENTER) shouldBe Color.Red
        }
    }
})
