package com.jermey.quo.vadis.core.navigation.pane

import kotlinx.serialization.Serializable

/**
 * Back navigation behavior within a PaneNode.
 */
@Serializable
enum class PaneBackBehavior {
    /** Back forces a change in which pane(s) are visible */
    PopUntilScaffoldValueChange,

    /** Back forces a change in which pane is "active" (focused). In the primary pane, back leaves the panes */
    PopUntilCurrentDestinationChange,

    /** Back forces a change in content of any pane */
    PopUntilContentChange,

    /** Simple pop from active pane's stack. Popping the last screen of another pane shows the primary pane */
    PopLatest
}
