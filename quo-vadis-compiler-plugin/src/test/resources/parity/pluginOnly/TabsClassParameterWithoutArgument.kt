package pluginOnly.tabsClassParameterWithoutArgument

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t") class T(val a: String) : NavDestination
