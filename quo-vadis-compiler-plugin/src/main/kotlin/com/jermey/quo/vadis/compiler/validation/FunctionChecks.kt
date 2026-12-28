package com.jermey.quo.vadis.compiler.validation

import com.jermey.quo.vadis.compiler.QuoVadisAnnotations
import com.jermey.quo.vadis.compiler.model.BoundFunction
import com.jermey.quo.vadis.compiler.model.NavigationModel
import com.jermey.quo.vadis.compiler.model.roleOf
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.name.FqName

/** Checks `@Screen`, `@TabsContainer` and `@PaneContainer` functions. */
internal class FunctionChecks(
    private val model: NavigationModel,
    private val isApiModule: Boolean,
    private val problems: ProblemReporter
) {
    fun run() {
        val functions = model.functions
        functions.screens.forEach { checkTarget(it, "@Screen", QuoVadisAnnotations.DESTINATION) }
        functions.tabsWrappers.forEach { checkTarget(it, "@TabsContainer", QuoVadisAnnotations.TABS) }
        functions.paneWrappers.forEach { checkTarget(it, "@PaneContainer", QuoVadisAnnotations.PANE) }
        listOf(functions.screens, functions.tabsWrappers, functions.paneWrappers).forEach { bound ->
            checkDuplicates(bound)
            bound.forEach(::checkCallable)
        }
        if (!isApiModule) checkMissingScreens(functions.screens.map { it.target }.toSet())
    }

    private fun checkTarget(bound: BoundFunction, annotation: String, expected: FqName) {
        if (!bound.target.hasAnnotation(expected)) {
            problems.error(
                bound.function,
                "$annotation on '${bound.function.name}' refers to '${bound.target.name}', " +
                    "which has no @${expected.shortName()}",
                "Add @${expected.shortName()} to '${bound.target.name}' or refer to another class"
            )
        }
    }

    private fun checkDuplicates(functions: List<BoundFunction>) {
        functions.groupBy { it.target }.filterValues { it.size > 1 }.forEach { (target, duplicates) ->
            problems.error(
                duplicates.last().function,
                "Several functions are bound to '${target.name}': " +
                    duplicates.joinToString { it.function.name.asString() },
                "Keep one of them"
            )
        }
    }

    private fun checkCallable(bound: BoundFunction) {
        val function = bound.function
        if (function.parent !is IrFile || DescriptorVisibilities.isPrivate(function.visibility)) {
            problems.error(
                function,
                "Generated code can't call '${function.name}'",
                "Make it a top-level function that is internal or public"
            )
        }
        function.parameters.filter { it.defaultValue == null && bound.roleOf(it) == null }.forEach { parameter ->
            problems.error(
                function,
                "Generated code has no value for parameter '${parameter.name}' of '${function.name}'",
                "Give it a default value or one of these types: ${bound.kind.acceptedTypes}"
            )
        }
    }

    private fun checkMissingScreens(bound: Set<IrClass>) {
        model.destinations
            .filter { it.isConcrete && !it.declaration.isContainer && it.declaration !in bound }
            .forEach { destination ->
                val name = destination.declaration.name
                problems.error(
                    destination.declaration,
                    "Destination '$name' has no screen",
                    "Add a composable function with @Screen($name::class), or set apiModule = true if other " +
                        "modules provide the screens"
                )
            }
    }
}
