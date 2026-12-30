package rejected.screenForPlainClass

import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

object A : NavDestination
@Screen(A::class) @Composable fun One() = Unit
