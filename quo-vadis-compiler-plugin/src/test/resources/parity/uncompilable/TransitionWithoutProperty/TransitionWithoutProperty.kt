package uncompilable.transitionWithoutProperty

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

class NoProperty
@Transition(type = TransitionType.Custom, customTransition = NoProperty::class)
@Destination data object A : NavDestination
