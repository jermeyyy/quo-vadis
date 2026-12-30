package pluginOnly.wrapperTwice

import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.scope.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") object T : NavDestination
@TabsContainer(T::class) @Composable fun One(scope: TabsContainerScope, content: @Composable () -> Unit) = Unit
@TabsContainer(T::class) @Composable fun Two(scope: TabsContainerScope, content: @Composable () -> Unit) = Unit
