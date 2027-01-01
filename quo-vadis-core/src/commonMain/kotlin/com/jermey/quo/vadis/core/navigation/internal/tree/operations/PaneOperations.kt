package com.jermey.quo.vadis.core.navigation.internal.tree.operations

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.navigation.NavKeyGenerator
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.internal.tree.operations.PaneBackOperations.clearPaneStack
import com.jermey.quo.vadis.core.navigation.internal.tree.operations.PaneBackOperations.popAtPaneRoot
import com.jermey.quo.vadis.core.navigation.internal.tree.operations.PopOperations.pop
import com.jermey.quo.vadis.core.navigation.internal.tree.operations.TreeNodeOperations.replaceNode
import com.jermey.quo.vadis.core.navigation.internal.tree.result.PopResult
import com.jermey.quo.vadis.core.navigation.internal.tree.result.getOrElse
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.NodeKey
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.activePathToLeaf
import com.jermey.quo.vadis.core.navigation.node.activeStack
import com.jermey.quo.vadis.core.navigation.node.findByKey
import com.jermey.quo.vadis.core.navigation.pane.PaneBackBehavior
import com.jermey.quo.vadis.core.navigation.pane.PaneConfiguration
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import kotlin.random.Random

/**
 * Pane navigation operations for PaneNode.
 *
 * Handles all pane-related navigation:
 * - Navigate to specific pane with destination
 * - Switch active pane
 * - Pop from pane with various behaviors
 * - Adaptive pop based on layout configuration
 * - Configure/remove pane configurations
 */
@InternalQuoVadisApi
object PaneOperations {

    /**
     * Navigates to a destination within the specified pane role.
     *
     * If the pane contains a StackNode (directly or as content), pushes the
     * destination onto that stack. Optionally switches [PaneNode.activePaneRole]
     * to the target pane.
     *
     * @param root The root NavNode of the navigation tree
     * @param nodeKey Key of the PaneNode to mutate
     * @param role Target pane role
     * @param destination Destination to navigate to
     * @param switchFocus Whether to also set activePaneRole to this role
     * @param generateKey Function to generate unique keys for new nodes
     * @return New tree with navigation applied
     * @throws IllegalArgumentException if nodeKey not found or role not configured
     */
    fun navigateToPane(
        root: NavNode,
        nodeKey: NodeKey,
        role: PaneRole,
        destination: NavDestination,
        switchFocus: Boolean = true,
        generateKey: NavKeyGenerator = { NodeKey(Random.nextLong().toULong().toString(36)) }
    ): NavNode {
        val paneNode = root.findByKey(nodeKey) as? PaneNode
            ?: throw IllegalArgumentException("PaneNode with key '$nodeKey' not found")

        val paneConfig = paneNode.paneConfigurations[role]
            ?: throw IllegalArgumentException("Pane role $role not configured in PaneNode '$nodeKey'")

        // Find or create a stack in this pane's content
        val targetStack = when (val paneContent = paneConfig.content) {
            is StackNode -> paneContent
            else -> paneContent.activeStack()
                ?: throw IllegalStateException("No stack found in pane $role content")
        }

        // Create new screen
        val newScreen = ScreenNode(
            key = generateKey(),
            parentKey = targetStack.key,
            destination = destination
        )

        // Update the stack
        val newStack = targetStack.copy(children = targetStack.children + newScreen)

        // Replace the stack in the tree
        var result = replaceNode(root, targetStack.key, newStack).getOrElse(root)

        // Optionally switch focus
        if (switchFocus && paneNode.activePaneRole != role) {
            result = switchActivePane(result, nodeKey, role)
        }

        return result
    }

    /**
     * Switches the active pane role without navigating.
     *
     * This affects which pane receives subsequent navigation operations
     * and may influence visibility on compact screens.
     *
     * @param root The root NavNode of the navigation tree
     * @param nodeKey Key of the PaneNode to mutate
     * @param role New active pane role (must exist in paneConfigurations)
     * @return New tree with active pane switched
     * @throws IllegalArgumentException if nodeKey not found or role not configured
     */
    fun switchActivePane(
        root: NavNode,
        nodeKey: NodeKey,
        role: PaneRole
    ): NavNode {
        val paneNode = root.findByKey(nodeKey) as? PaneNode
            ?: throw IllegalArgumentException("PaneNode with key '$nodeKey' not found")

        require(paneNode.paneConfigurations.containsKey(role)) {
            "Pane role $role not configured in PaneNode '$nodeKey'"
        }

        if (paneNode.activePaneRole == role) return root

        val newPaneNode = paneNode.copy(activePaneRole = role)
        return replaceNode(root, nodeKey, newPaneNode).getOrElse(root)
    }

    /**
     * Pops the top entry from the specified pane's stack.
     *
     * @param root The root NavNode of the navigation tree
     * @param nodeKey Key of the PaneNode to mutate
     * @param role Pane role to pop from
     * @return Updated NavNode, or null if the pane's stack is empty
     */
    fun popPane(
        root: NavNode,
        nodeKey: NodeKey,
        role: PaneRole
    ): NavNode? {
        val paneNode = root.findByKey(nodeKey) as? PaneNode
            ?: throw IllegalArgumentException("PaneNode with key '$nodeKey' not found")

        val paneConfig = paneNode.paneConfigurations[role]
            ?: throw IllegalArgumentException("Pane role $role not configured in PaneNode '$nodeKey'")

        // Find the stack in this pane
        val targetStack = when (val paneContent = paneConfig.content) {
            is StackNode -> paneContent
            else -> paneContent.activeStack() ?: return null
        }

        // Cannot pop from empty stack
        if (targetStack.isEmpty || targetStack.children.size <= 1) return null

        val newChildren = targetStack.children.dropLast(1)
        val newStack = targetStack.copy(children = newChildren)
        return replaceNode(root, targetStack.key, newStack).getOrElse(root)
    }

    /**
     * Pop with respect to PaneBackBehavior.
     *
     * This operation considers the [PaneBackBehavior] setting of the active
     * PaneNode (if any) and returns a [PopResult] indicating what action
     * was taken or should be taken.
     *
     * @param root The root NavNode of the navigation tree
     * @return PopResult indicating the outcome
     */
    fun popWithPaneBehavior(root: NavNode): PopResult {
        // Find if we're in a PaneNode context
        val activePath = root.activePathToLeaf()
        val paneNode = activePath.filterIsInstance<PaneNode>().lastOrNull()

        // If no PaneNode, just do a regular pop
        return if (paneNode == null) {
            pop(root)?.let { PopResult.Popped(it) } ?: PopResult.CannotPop
        } else {
            popWithPaneBehavior(root, paneNode)
        }
    }

    /**
     * Pop with respect to the [PaneBackBehavior] of [paneNode].
     *
     * With panes inside other panes, this applies the behavior of the outer panes once back is exhausted in the inner
     * ones.
     *
     * @param root The root NavNode of the navigation tree
     * @param paneNode A PaneNode on the active path of [root]
     * @return PopResult indicating the outcome
     */
    internal fun popWithPaneBehavior(root: NavNode, paneNode: PaneNode): PopResult {
        val activeStack = root.activeStack()
        return when {
            activeStack == null -> PopResult.CannotPop
            // If stack has content to pop, pop it
            activeStack.children.size > 1 -> pop(root)?.let { PopResult.Popped(it) } ?: PopResult.CannotPop
            // Stack would become empty or is at root - apply PaneBackBehavior
            else -> popAtPaneRoot(root, paneNode)
        }
    }

    /**
     * Pop from a pane with awareness of window size.
     *
     * In compact mode (single pane visible), back behaves like a simple stack,
     * ignoring the configured [PaneBackBehavior]. This ensures predictable
     * back navigation when only one pane is shown.
     *
     * In expanded mode (multiple panes visible), the configured [PaneBackBehavior]
     * applies, allowing for sophisticated multi-pane back behaviors.
     *
     * @param root The root NavNode
     * @param isCompact Whether currently in compact/single-pane mode
     * @return PopResult indicating the outcome
     */
    fun popPaneAdaptive(root: NavNode, isCompact: Boolean): PopResult {
        // Find the active pane node if any
        val activePath = root.activePathToLeaf()
        val paneNode = activePath.filterIsInstance<PaneNode>().firstOrNull()

        if (paneNode == null) {
            // No pane node - use standard pop
            val result = pop(root)
            return if (result != null) PopResult.Popped(result) else PopResult.CannotPop
        }

        if (isCompact) {
            // In compact mode, treat as simple stack
            // Just pop from the active stack, ignoring pane configuration
            return popFromActivePane(root, paneNode)
        }

        // In expanded mode, use configured behavior
        return popWithPaneBehavior(root)
    }

    /**
     * Simple pop from the active pane's stack.
     *
     * This is used in compact mode where we want simple stack-like
     * back navigation regardless of pane configuration.
     *
     * @param root The root NavNode
     * @param paneNode The PaneNode to pop from
     * @return PopResult indicating the outcome
     */
    private fun popFromActivePane(root: NavNode, paneNode: PaneNode): PopResult {
        val activePaneRole = paneNode.activePaneRole
        val activeStack = paneNode.activePaneContent?.activeStack()

        if (activeStack == null) {
            return PopResult.PaneEmpty(activePaneRole)
        }

        if (activeStack.children.size <= 1) {
            // Stack would become empty or is at root state
            return if (activePaneRole != PaneRole.Primary) {
                // Non-PRIMARY pane at root: clear this pane's stack and switch to PRIMARY
                // This ensures back navigation properly clears the secondary pane
                var newState = clearPaneStack(root, paneNode.key, activePaneRole)
                newState = switchActivePane(newState, paneNode.key, PaneRole.Primary)
                PopResult.Popped(newState)
            } else {
                PopResult.PaneEmpty(activePaneRole)
            }
        }

        // Pop from the active stack
        val newChildren = activeStack.children.dropLast(1)
        val newStack = activeStack.copy(children = newChildren)
        val newState = replaceNode(root, activeStack.key, newStack).getOrElse(root)
        return PopResult.Popped(newState)
    }

    /**
     * Sets or updates the configuration for a pane role.
     *
     * @param root The root NavNode of the navigation tree
     * @param nodeKey Key of the PaneNode to mutate
     * @param role Pane role to configure
     * @param config New pane configuration
     * @return New tree with configuration updated
     * @throws IllegalArgumentException if nodeKey not found
     */
    fun setPaneConfiguration(
        root: NavNode,
        nodeKey: NodeKey,
        role: PaneRole,
        config: PaneConfiguration
    ): NavNode {
        val paneNode = root.findByKey(nodeKey) as? PaneNode
            ?: throw IllegalArgumentException("PaneNode with key '$nodeKey' not found")

        val newConfigurations = paneNode.paneConfigurations + (role to config)
        val newPaneNode = paneNode.copy(paneConfigurations = newConfigurations)
        return replaceNode(root, nodeKey, newPaneNode).getOrElse(root)
    }

    /**
     * Removes a pane configuration.
     *
     * @param root The root NavNode of the navigation tree
     * @param nodeKey Key of the PaneNode to mutate
     * @param role Pane role to remove (cannot be Primary)
     * @return New tree with configuration removed
     * @throws IllegalArgumentException if trying to remove Primary pane or nodeKey not found
     */
    fun removePaneConfiguration(
        root: NavNode,
        nodeKey: NodeKey,
        role: PaneRole
    ): NavNode {
        require(role != PaneRole.Primary) {
            "Cannot remove Primary pane - it is required"
        }

        val paneNode = root.findByKey(nodeKey) as? PaneNode
            ?: throw IllegalArgumentException("PaneNode with key '$nodeKey' not found")

        val newConfigurations = paneNode.paneConfigurations - role

        // If active role is being removed, switch to Primary
        val newActiveRole = if (paneNode.activePaneRole == role) {
            PaneRole.Primary
        } else {
            paneNode.activePaneRole
        }

        val newPaneNode = paneNode.copy(
            paneConfigurations = newConfigurations,
            activePaneRole = newActiveRole
        )
        return replaceNode(root, nodeKey, newPaneNode).getOrElse(root)
    }
}
