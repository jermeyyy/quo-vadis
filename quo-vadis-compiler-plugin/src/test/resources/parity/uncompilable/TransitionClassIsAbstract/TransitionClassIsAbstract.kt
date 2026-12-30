package uncompilable.transitionClassIsAbstract

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

abstract class Abstract { val transition: NavTransition = NavTransition.Fade }
@Transition(type = TransitionType.Custom, customTransition = Abstract::class)
@Destination data object A : NavDestination
