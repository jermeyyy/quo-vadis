package uncompilable.unsupportedArgumentType

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

class Custom
@Destination(route = "unsupported/{c}") data class A(@Argument val c: Custom) : NavDestination
