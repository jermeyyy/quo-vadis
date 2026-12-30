package rejected.tabsWithDuplicateKeys

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Tabs(name = "t")
data class T(@Argument(key = "k") val a: String, @Argument(key = "k") val b: String) : NavDestination
