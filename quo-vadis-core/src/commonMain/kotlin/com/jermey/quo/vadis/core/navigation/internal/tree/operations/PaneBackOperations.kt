package com.jermey.quo.vadis.core.navigation.internal.tree.operations

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.navigation.internal.tree.operations.PaneOperations.popPane
import com.jermey.quo.vadis.core.navigation.internal.tree.operations.PaneOperations.switchActivePane
import com.jermey.quo.vadis.core.navigation.internal.tree.operations.TreeNodeOperations.replaceNode
import com.jermey.quo.vadis.core.navigation.internal.tree.result.PopResult
import com.jermey.quo.vadis.core.navigation.internal.tree.result.getOrElse
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.activeLeaf
import com.jermey.quo.vadis.core.navigation.node.activeStack
import com.jermey.quo.vadis.core.navigation.node.findByKey
import com.jermey.quo.vadis.core.navigation.pane.PaneBackBehavior
import com.jermey.quo.vadis.core.navigation.pane.PaneRole

/**
 * Back navigation at the root of a pane, for each [PaneBackBehavior].
 */
@InternalQuoVadisApi
internal object PaneBackOperations {

    /**
     * Apply the [PaneBackBehavior] of [paneNode] when its active pane has no screen left to pop.
     */
    fun popAtPaneRoot(root: NavNode, paneNode: PaneNode): PopResult {
        val activeRole = paneNode.activePaneRole
        return when (paneNode.backBehavior) {
            PaneBackBehavior.PopLatest ->
                // Popping the last screen removes the pane's content, so show the pane before it
                previousPane(paneNode)?.let { previousRole ->
                    val cleared = clearPaneStack(root, paneNode.key, activeRole)
                    PopResult.Popped(switchActivePane(cleared, paneNode.key, previousRole))
                } ?: PopResult.PaneEmpty(activeRole)

            PaneBackBehavior.PopUntilScaffoldValueChange ->
                // Try to switch to Primary pane if we're in a different pane
                if (activeRole != PaneRole.Primary) {
                    PopResult.Popped(switchActivePane(root, paneNode.key, PaneRole.Primary))
                } else {
                    // Already on Primary, renderer needs to handle scaffold change
                    PopResult.RequiresScaffoldChange
                }

            PaneBackBehavior.PopUntilCurrentDestinationChange ->
                previousPane(paneNode)?.let { previousRole ->
                    PopResult.Popped(switchActivePane(root, paneNode.key, previousRole))
                } ?: PopResult.PaneEmpty(activeRole)

            PaneBackBehavior.PopUntilContentChange -> popUntilContentChange(root, paneNode)
        }
    }

    /**
     * Pop from any pane that has content, preferring the active one.
     *
     * A pane other than Primary that is left at its root is cleared, and Primary becomes active.
     */
    private fun popUntilContentChange(root: NavNode, paneNode: PaneNode): PopResult {
        val activeRole = paneNode.activePaneRole
        val panesWithContent = paneNode.configuredRoles.filter { role ->
            (paneNode.paneContent(role)?.activeStack()?.children?.size ?: 0) > 1
        }
        val poppedRole = activeRole.takeIf { it in panesWithContent } ?: panesWithContent.firstOrNull()
        val newRoot = poppedRole?.let { popPane(root, paneNode.key, it) } ?: root

        val changedRole = poppedRole ?: activeRole
        val changedStack = (newRoot.findByKey(paneNode.key) as? PaneNode)?.paneContent(changedRole)?.activeStack()
        return when {
            changedRole == PaneRole.Primary ->
                if (poppedRole == null) PopResult.PaneEmpty(activeRole) else PopResult.Popped(newRoot)

            (changedStack?.children?.size ?: 0) > 1 -> PopResult.Popped(newRoot)

            else -> {
                val cleared = clearPaneStack(newRoot, paneNode.key, changedRole)
                PopResult.Popped(switchActivePane(cleared, paneNode.key, PaneRole.Primary))
            }
        }
    }

    /**
     * The pane that back shows after the active one: the first pane with screens, in the order of [PaneRole].
     *
     * Only panes before the active one count. Otherwise back could switch between two panes forever.
     */
    private fun previousPane(paneNode: PaneNode): PaneRole? =
        PaneRole.entries.firstOrNull { role ->
            role < paneNode.activePaneRole && paneNode.paneContent(role)?.activeLeaf() != null
        }

    /**
     * Clears a pane's stack, removing all children.
     *
     * @param root The root NavNode
     * @param paneNodeKey Key of the PaneNode
     * @param role The pane role to clear
     * @return New tree with the pane's stack cleared
     */
    fun clearPaneStack(root: NavNode, paneNodeKey: NodeKey, role: PaneRole): NavNode {
        val stack = (root.findByKey(paneNodeKey) as? PaneNode)?.paneContent(role) as? StackNode
        return stack?.let { replaceNode(root, it.key, it.copy(children = emptyList())).getOrElse(root) } ?: root
    }
}
