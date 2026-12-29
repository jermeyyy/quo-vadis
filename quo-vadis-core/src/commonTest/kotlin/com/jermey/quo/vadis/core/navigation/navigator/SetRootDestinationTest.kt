@file:OptIn(com.jermey.quo.vadis.core.InternalQuoVadisApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.jermey.quo.vadis.core.navigation.navigator

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import com.jermey.quo.vadis.core.compose.internal.render.detectBackNavigation
import com.jermey.quo.vadis.core.dsl.navigationConfig
import com.jermey.quo.vadis.core.navigation.FakeNavigator
import com.jermey.quo.vadis.core.navigation.NavigationCall
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.internal.tree.TreeNavigator
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.TabNode
import com.jermey.quo.vadis.core.navigation.node.allScreens
import com.jermey.quo.vadis.core.navigation.result.ReturnsResult
import com.jermey.quo.vadis.core.navigation.result.navigateForResult
import com.jermey.quo.vadis.core.navigation.transition.NavigationTransition
import com.jermey.quo.vadis.core.navigation.transition.TransitionState
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

private data object Login : NavDestination
private data object Picker : NavDestination, ReturnsResult<String>

private sealed interface RootTabs : NavDestination {
    data object Home : RootTabs
    data object Detail : RootTabs
    data object Profile : RootTabs
}

private data object ListDetail : NavDestination
private data object ListPane : NavDestination
private data object DetailPane : NavDestination

private object CustomTransition : NavigationTransition {
    override val enter: EnterTransition = EnterTransition.None
    override val exit: ExitTransition = ExitTransition.None
    override val popEnter: EnterTransition = EnterTransition.None
    override val popExit: ExitTransition = ExitTransition.None
}

private data object Animated : NavDestination {
    override val transition: NavigationTransition = CustomTransition
}

private sealed interface OtherTabs : NavDestination {
    data object Container : OtherTabs
    data object First : OtherTabs
    data object Default : OtherTabs
}

private val config = navigationConfig {
    tabs<OtherTabs.Container>("otherTabs") {
        initialTab = 1
        tab(OtherTabs.First, title = "First")
        tab(OtherTabs.Default, title = "Default")
    }
    tabs<RootTabs.Home>("tabs") {
        tab(RootTabs.Home, title = "Home", icon = null) {
            screen<RootTabs.Detail>()
        }
        tab(RootTabs.Profile, title = "Profile")
    }
    panes<ListDetail>("panes") {
        primary { root(ListPane) }
        secondary { root(DetailPane) }
    }
}

private fun navigatorInTabs() = TreeNavigator(
    config = config,
    initialState = config.buildNavNode(RootTabs.Home::class),
    coroutineContext = Dispatchers.Unconfined
)

private fun TreeNavigator.root() = state.value as StackNode

class SetRootDestinationTest : FunSpec({

    test("from inside a tab, the new destination is the only node left") {
        val navigator = navigatorInTabs()
        navigator.navigate(RootTabs.Detail)
        navigator.root().children.single().shouldBeInstanceOf<TabNode>()

        navigator.setRootDestination(Login)

        val root = navigator.root()
        root.parentKey.shouldBeNull()
        val screen = root.children.single().shouldBeInstanceOf<ScreenNode>()
        screen.destination shouldBe Login
        screen.parentKey shouldBe root.key
        navigator.currentDestination.value shouldBe Login
        navigator.previousDestination.value.shouldBeNull()
        navigator.canNavigateBack.value.shouldBeFalse()
        navigator.navigateBack().shouldBeFalse()
    }

    test("navigateAndClearAll keeps the surrounding tabs") {
        val navigator = navigatorInTabs()
        navigator.navigate(RootTabs.Detail)

        navigator.navigateAndClearAll(Login)

        navigator.root().children.single().shouldBeInstanceOf<TabNode>()
        navigator.currentDestination.value shouldBe Login
    }

    test("a tab destination creates its container on the matching tab") {
        val navigator = TreeNavigator(config = config, coroutineContext = Dispatchers.Unconfined)
        navigator.navigate(Login)

        navigator.setRootDestination(RootTabs.Profile)

        val root = navigator.root()
        val tabs = root.children.single().shouldBeInstanceOf<TabNode>()
        tabs.parentKey shouldBe root.key
        tabs.stacks.size shouldBe 2
        navigator.currentDestination.value shouldBe RootTabs.Profile
    }

    test("the container itself opens on its default tab, a tab destination on its own tab") {
        val navigator = navigatorInTabs()

        navigator.setRootDestination(OtherTabs.Container)
        navigator.currentDestination.value shouldBe OtherTabs.Default

        navigator.setRootDestination(OtherTabs.First)
        navigator.currentDestination.value shouldBe OtherTabs.First

        navigator.navigate(RootTabs.Home)
        navigator.navigate(OtherTabs.Container)
        navigator.currentDestination.value shouldBe OtherTabs.Default
    }

    test("a tab destination of the current container creates a fresh container") {
        val navigator = navigatorInTabs()
        navigator.navigate(RootTabs.Detail)
        val oldTabs = navigator.root().children.single()

        navigator.setRootDestination(RootTabs.Home)

        val tabs = navigator.root().children.single().shouldBeInstanceOf<TabNode>()
        tabs.key shouldNotBe oldTabs.key
        tabs.allScreens().any { it.destination == RootTabs.Detail }.shouldBeFalse()
    }

    test("a pane destination creates its container") {
        val navigator = navigatorInTabs()

        navigator.setRootDestination(ListDetail)

        navigator.root().children.single().shouldBeInstanceOf<PaneNode>()
        navigator.currentDestination.value shouldBe ListPane
    }

    test("removed screens and containers are destroyed") {
        val navigator = navigatorInTabs()
        navigator.navigate(RootTabs.Detail)
        val destroyed = mutableListOf<String>()
        val tabs = navigator.root().children.single() as TabNode
        tabs.addOnDestroyCallback { destroyed += "tabs" }
        val screens = tabs.allScreens()
        screens.forEach { screen -> screen.addOnDestroyCallback { destroyed += screen.destination.toString() } }

        navigator.setRootDestination(Login)

        destroyed.size shouldBe screens.size + 1
        destroyed shouldContain "tabs"
        destroyed shouldContain "Detail"
    }

    test("pending results of removed screens are cancelled") {
        runTest(UnconfinedTestDispatcher()) {
            val navigator = navigatorInTabs()
            val result = async { navigator.navigateForResult(Picker) }

            navigator.setRootDestination(Login)

            result.await().shouldBeNull()
        }
    }

    test("the passed transition is used, else the destination's own") {
        val navigator = navigatorInTabs()

        navigator.setRootDestination(Login, CustomTransition)
        navigator.transitionState.value.shouldBeInstanceOf<TransitionState.InProgress>()
            .transition shouldBe CustomTransition

        navigator.setRootDestination(Login)
        navigator.transitionState.value shouldBe TransitionState.Idle

        navigator.setRootDestination(Animated)
        navigator.transitionState.value.shouldBeInstanceOf<TransitionState.InProgress>()
            .transition shouldBe CustomTransition
    }

    test("replacing a deeper root stack animates forward, a pop animates back") {
        val navigator = TreeNavigator(coroutineContext = Dispatchers.Unconfined)
        navigator.navigate(Login)
        navigator.navigate(RootTabs.Detail)
        val deep = navigator.root()

        navigator.navigateBack()
        detectBackNavigation(current = navigator.root(), previous = deep).shouldBeTrue()

        navigator.navigate(RootTabs.Detail)
        val deepAgain = navigator.root()
        navigator.setRootDestination(Login)
        detectBackNavigation(current = navigator.root(), previous = deepAgain).shouldBeFalse()
    }

    test("the default implementation works for other Navigator implementations") {
        val navigator = FakeNavigator(config)

        navigator.setRootDestination(RootTabs.Profile)

        navigator.navigationCalls shouldContain NavigationCall.SetRootDestination(RootTabs.Profile, null)
        navigator.currentDestination.value shouldBe RootTabs.Profile
    }
})
