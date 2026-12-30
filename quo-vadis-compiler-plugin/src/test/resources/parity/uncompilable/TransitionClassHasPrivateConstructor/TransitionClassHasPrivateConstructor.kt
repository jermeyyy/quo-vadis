package uncompilable.transitionClassHasPrivateConstructor

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

class Hidden private constructor() { val transition: NavTransition = NavTransition.Fade }
@Transition(type = TransitionType.Custom, customTransition = Hidden::class)
@Destination data object A : NavDestination
