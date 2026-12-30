package rejected.tabsWithOptionalButNoDefault

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") data class T(@Argument(optional = true) val a: String) : NavDestination
