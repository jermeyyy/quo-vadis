package com.jermey.quo.vadis.compiler.validation

import com.jermey.quo.vadis.compiler.QuoVadisAnnotations
import com.jermey.quo.vadis.compiler.model.NavigationModel
import com.jermey.quo.vadis.compiler.model.PanesModel
import com.jermey.quo.vadis.compiler.model.StackModel
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isObject

/** Checks `@Stack` and `@Pane` classes, and what `@Modal` is applied to. */
internal class ContainerChecks(private val model: NavigationModel, private val problems: ProblemReporter) {

    fun run() {
        model.stacks.forEach(::checkStack)
        model.panes.forEach(::checkPanes)
        model.modals.map { it.declaration }.filter { !it.isNavigationClass }.forEach { modal ->
            problems.error(
                modal,
                "@Modal on '${modal.name}' needs a destination or container",
                "Add @Destination, @Stack, @Tabs or @Pane"
            )
        }
    }

    private fun checkStack(stack: StackModel) {
        val container = stack.container
        checkSealed(container, "@Stack")
        if (stack.destinations.isEmpty()) {
            problems.error(
                container,
                "@Stack '${container.name}' has no destinations",
                "Add at least one direct subclass with @Destination"
            )
        } else if (stack.destinations.none { it.declaration == stack.start }) {
            problems.error(
                container,
                "startDestination '${stack.start?.name}' isn't a destination of @Stack '${container.name}'",
                "Use one of ${stack.destinations.map { it.declaration.name.asString() }}"
            )
        }
    }

    private fun checkPanes(panes: PanesModel) {
        val container = panes.container
        checkSealed(container, "@Pane")
        if (panes.items.none { it.role == PRIMARY_ROLE }) {
            problems.error(
                container,
                "@Pane '${container.name}' has no primary pane",
                "Add @PaneItem(role = PaneRole.PRIMARY) to one of its destinations"
            )
        }
        val objectsByRole = panes.items.filter { it.destination.declaration.isObject }.groupBy { it.role }
        objectsByRole.values.filter { it.size > 1 }.forEach { objects ->
            problems.error(
                container,
                "@Pane '${container.name}' has several objects for one role: " +
                    objects.joinToString { it.destination.declaration.name.asString() },
                "Keep @PaneItem on one of them, because a pane can start with only one object"
            )
        }
    }

    private fun checkSealed(container: IrClass, annotation: String) {
        if (container.modality != Modality.SEALED) {
            problems.error(
                container,
                "$annotation '${container.name}' must be sealed",
                "Make it a sealed class or a sealed interface"
            )
        }
    }

    private companion object {
        const val PRIMARY_ROLE = "Primary"
    }
}

internal val IrClass.isContainer: Boolean
    get() = hasAnnotation(QuoVadisAnnotations.STACK) ||
        hasAnnotation(QuoVadisAnnotations.TABS) ||
        hasAnnotation(QuoVadisAnnotations.PANE)

private val IrClass.isNavigationClass: Boolean get() = isContainer || hasAnnotation(QuoVadisAnnotations.DESTINATION)
