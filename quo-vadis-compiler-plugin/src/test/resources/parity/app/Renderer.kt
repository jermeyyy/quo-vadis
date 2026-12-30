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
