package uncompilable.transitionWithNullableProperty

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

object Nullable { val transition: NavTransition? = null }
@Transition(type = TransitionType.Custom, customTransition = Nullable::class)
@Destination data object A : NavDestination
