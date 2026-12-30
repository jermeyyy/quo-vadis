package app.modals

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Modal @Destination data object Confirm : NavDestination

@Modal
@Stack(name = "wizard", startDestination = Wizard.Start::class)
sealed class Wizard : NavDestination {
    @Destination data object Start : Wizard()
}

@Modal @Tabs(name = "modalTabs") object ModalTabs : NavDestination
@TabItem(parent = ModalTabs::class, isDefault = true) @Destination data object Tab : NavDestination

@Modal
@Pane(name = "modalPanes")
sealed class ModalPanes : NavDestination {
    @PaneItem(role = PaneRole.PRIMARY) @Destination data object Root : ModalPanes()
}

class FromClass { val transition: NavTransition get() = NavTransition.SlideVertical }
object FromObject { val transition: NavTransition = NavTransition.Fade }
class FromDefaults(val transition: NavTransition = NavTransition.Fade)

@Transition @Destination data object Default : NavDestination
@Transition(type = TransitionType.SlideHorizontal) @Destination data object SlideHorizontal : NavDestination
@Transition(type = TransitionType.SlideVertical) @Destination data object SlideVertical : NavDestination
@Transition(type = TransitionType.Fade) @Destination data object Fade : NavDestination
@Transition(type = TransitionType.None) @Destination data object None : NavDestination
@Transition(type = TransitionType.Custom, customTransition = FromClass::class)
@Destination data object CustomClass : NavDestination
@Transition(type = TransitionType.Custom, customTransition = FromObject::class)
@Destination data object CustomObject : NavDestination
@Transition(type = TransitionType.Custom, customTransition = FromDefaults::class)
@Destination data object CustomDefaults : NavDestination
