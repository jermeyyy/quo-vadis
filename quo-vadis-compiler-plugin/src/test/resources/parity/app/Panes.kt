package app.panes

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination

@Pane(name = "mail", backBehavior = PaneBackBehavior.PopUntilContentChange)
sealed class Mail : NavDestination {
    @PaneItem(role = PaneRole.PRIMARY) @Destination data object Inbox : Mail()
    @PaneItem(role = PaneRole.SECONDARY) @Destination data class Email(val id: String) : Mail()
    @PaneItem(role = PaneRole.SECONDARY) @Destination data object Empty : Mail()
    @PaneItem(role = PaneRole.SECONDARY) @Destination data class Contact(val id: String) : Mail()
    @Destination data object Other : Mail()
}

@Pane(name = "classes")
sealed class Classes : NavDestination {
    @PaneItem(role = PaneRole.PRIMARY) @Destination object Root : Classes()
    @PaneItem(role = PaneRole.EXTRA) @Destination data class Details(val id: String) : Classes()
    @PaneItem(role = PaneRole.EXTRA) @Destination data class Comments(val id: String) : Classes()
}
