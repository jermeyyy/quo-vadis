package com.jermey.quo.vadis.compiler

import com.tschuchort.compiletesting.JvmCompilationResult
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.lang.reflect.InvocationTargetException

/** Renders the module's screens and wrappers in a real composition, and records what they were called with. */
private const val RENDERER = """
package app

import androidx.compose.animation.*
import androidx.compose.runtime.*
import com.jermey.quo.vadis.core.compose.scope.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.navigator.Navigator
import com.jermey.quo.vadis.generated.TestNavigationConfig
import java.lang.reflect.Proxy

object Log { val calls = mutableListOf<String>() }

private object NoOpApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit
    override fun insertBottomUp(index: Int, instance: Unit) = Unit
    override fun remove(index: Int, count: Int) = Unit
    override fun move(from: Int, to: Int, count: Int) = Unit
    override fun onClear() = Unit
}

private inline fun <reified T> fake(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
        if (method.name == "toString") T::class.simpleName else null
    } as T

object Renderer {
    private fun render(withNavigator: Boolean = true, content: @Composable () -> Unit): String {
        Log.calls.clear()
        val recomposer = Recomposer(kotlin.coroutines.EmptyCoroutineContext)
        val composition = Composition(NoOpApplier, recomposer)
        composition.setContent {
            val navigator = if (withNavigator) fake<Navigator>() else null
            CompositionLocalProvider(LocalNavigator provides navigator, content = content)
        }
        composition.dispose()
        return Log.calls.joinToString()
    }

    fun screen(destination: NavDestination): String = render {
        TestNavigationConfig.screenRegistry.Content(destination, null, null)
    }

    fun screenWithoutNavigator(destination: NavDestination): String = render(withNavigator = false) {
        TestNavigationConfig.screenRegistry.Content(destination, null, null)
    }

    fun tabs(key: String): String = render {
        TestNavigationConfig.containerRegistry.TabsContainer(key, fake<TabsContainerScope>()) {
            Log.calls += "content"
        }
    }

    fun panes(key: String): String = render {
        TestNavigationConfig.containerRegistry.PaneContainer(key, fake<PaneContainerScope>()) {
            Log.calls += "content"
        }
    }
}
"""

private const val APP = """
package app

import androidx.compose.animation.*
import androidx.compose.runtime.*
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.scope.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.navigator.Navigator

@Destination data object Home : NavDestination
@Destination data class Detail(@Argument val id: String) : NavDestination
@Destination data object Plain : NavDestination
sealed class Box {
    @Destination companion object : NavDestination
}
@Destination data object Unbound : NavDestination

@Screen(Home::class)
@Composable
fun HomeScreen(navigator: Navigator) {
    val remembered = remember { "remembered" }
    Log.calls += "Home " + navigator + " " + remembered
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Screen(Detail::class)
@Composable
internal fun DetailScreen(
    nav: Navigator,
    animated: AnimatedVisibilityScope?,
    detail: Detail,
    shared: SharedTransitionScope?,
    title: String = "default " + detail.id
) {
    Log.calls += "Detail " + detail.id + " " + animated + " " + shared + " " + title
}

@Screen(Plain::class)
@Composable
fun PlainScreen(onSelect: (Int) -> Unit = {}, footer: @Composable () -> Unit = {}) {
    onSelect(1)
    footer()
    Log.calls += "Plain"
}

@Screen(Box.Companion::class)
@Composable
fun BoxScreen() {
    Log.calls += "Box"
}

@Tabs(name = "main") object MainTabs : NavDestination
@Pane(name = "mail") sealed class Mail : NavDestination {
    companion object

    @PaneItem(role = PaneRole.PRIMARY) @Destination data object Inbox : Mail()
}

@TabsContainer(MainTabs::class)
@Composable
fun MainTabsWrapper(
    onSelect: (Int) -> Unit = {},
    onClose: () -> Unit = { Log.calls += "default onClose" },
    scope: TabsContainerScope,
    content: @Composable () -> Unit
) {
    onSelect(1)
    onClose()
    Log.calls += "wrapper " + scope
    content()
}

@PaneContainer(Mail.Companion::class)
@Composable
fun MailWrapper(content: @Composable () -> Unit, scope: PaneContainerScope) {
    Log.calls += "wrapper " + scope
    content()
}
"""

private fun JvmCompilationResult.render(function: String, argument: Any): String {
    val renderer = objectInstance("app.Renderer")
    return renderer.javaClass.methods.single { it.name == function }.invoke(renderer, argument) as String
}

class ComposablesTest : FunSpec({

    val app by lazy { compileSuccessfully(RENDERER, APP) }

    test("screens receive the navigator") {
        app.render("screen", app.objectInstance("app.Home")) shouldBe "Home Navigator remembered"
    }

    test("screen parameters are matched by type, and others keep their default") {
        val detail = app.classLoader.loadClass("app.Detail").getConstructor(String::class.java).newInstance("42")
        app.render("screen", detail) shouldBe "Detail 42 null null default 42"
    }

    test("screens can have no parameters") {
        app.render("screen", app.objectInstance("app.Plain")) shouldBe "Plain"
    }

    test("only screens that ask for a navigator need one") {
        app.render("screenWithoutNavigator", app.objectInstance("app.Plain")) shouldBe "Plain"
        shouldThrow<InvocationTargetException> {
            app.render("screenWithoutNavigator", app.objectInstance("app.Home"))
        }.cause?.message shouldContain "inside a NavigationHost"
    }

    test("a companion object can be a destination") {
        val box = app.classLoader.loadClass("app.Box").getField("Companion").get(null)
        app.render("screen", box) shouldBe "Box"
    }

    test("only destinations with a screen have content") {
        val screens = app.navigationConfig.screenRegistry
        fun hasContent(name: String) = screens.hasContent(
            app.objectInstance("app.$name") as com.jermey.quo.vadis.core.navigation.destination.NavDestination
        )
        hasContent("Home") shouldBe true
        hasContent("Unbound") shouldBe false
    }

    test("container wrappers receive their scope and content") {
        app.render("tabs", "app.MainTabs") shouldBe "default onClose, wrapper TabsContainerScope, content"
        app.render("panes", "app.Mail") shouldBe "wrapper PaneContainerScope, content"
    }

    test("containers without a wrapper only show their content") {
        app.render("tabs", "app.Other") shouldBe "content"
    }
})
