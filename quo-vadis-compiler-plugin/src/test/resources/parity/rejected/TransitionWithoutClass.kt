package rejected.transitionWithoutClass

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Transition(type = TransitionType.Custom) @Destination data object A : NavDestination
