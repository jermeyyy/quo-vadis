package app.stacks

import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Stack(name = "home", startDestination = Home.Feed::class)
sealed class Home : NavDestination {
    @Destination data class Article(@Argument val id: String) : Home()
    @Destination data object Feed : Home()
}

@Stack(name = "first", startDestination = Unit::class)
sealed class FirstIsStart : NavDestination {
    @Destination data object Two : FirstIsStart()
    @Destination data object One : FirstIsStart()
}

@Stack(name = "arguments", startDestination = ArgumentsAtStart.Article::class)
sealed interface ArgumentsAtStart : NavDestination {
    @Destination data object Feed : ArgumentsAtStart
    @Destination data class Article(@Argument val id: String) : ArgumentsAtStart
}

@Stack(name = "plain", startDestination = PlainObject.Start::class)
sealed class PlainObject : NavDestination {
    @Destination object Start : PlainObject()
}

@Stack(name = "", startDestination = Unnamed.Start::class)
sealed class Unnamed : NavDestination {
    @Destination data object Start : Unnamed()
}

@Stack(name = "spread", startDestination = Unit::class)
sealed interface Spread : NavDestination

@Destination data object SpreadB : Spread
@Destination data object SpreadA : Spread

/** A screen with the same function name and class name as one in another package. */
@Screen(Home.Feed::class)
@Composable
fun HomeScreen() {
    app.Log.calls += "stacks.Home"
}
