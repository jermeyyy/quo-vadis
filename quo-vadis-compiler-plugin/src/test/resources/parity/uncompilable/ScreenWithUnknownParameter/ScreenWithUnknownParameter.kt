package uncompilable.screenWithUnknownParameter

import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Destination data object A : NavDestination
@Screen(A::class) @Composable fun One(title: String) = Unit
