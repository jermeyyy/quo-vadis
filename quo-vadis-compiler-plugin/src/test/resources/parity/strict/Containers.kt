package strict.containers

import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") @Destination(route = "t") object T : NavDestination
@TabItem(parent = T::class, isDefault = true) @Destination data object A : NavDestination

@Destination(route = "abstract") abstract class Abstract : NavDestination
@Destination(route = "sealed") sealed class Sealed : NavDestination

@Screen(A::class) @Composable fun AScreen() = Unit
