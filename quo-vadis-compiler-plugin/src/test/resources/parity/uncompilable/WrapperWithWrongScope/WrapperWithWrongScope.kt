package uncompilable.wrapperWithWrongScope

import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.scope.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") object T : NavDestination
@TabsContainer(T::class) @Composable fun One(scope: PaneContainerScope, content: @Composable () -> Unit) = Unit
