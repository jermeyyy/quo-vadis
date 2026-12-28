@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.validation

import com.jermey.quo.vadis.compiler.ir.MAX_BRANCHING_ARGUMENTS
import com.jermey.quo.vadis.compiler.ir.branchingArguments
import com.jermey.quo.vadis.compiler.ir.isSupportedInDeepLinks
import com.jermey.quo.vadis.compiler.ir.transitionGetter
import com.jermey.quo.vadis.compiler.model.DestinationModel
import com.jermey.quo.vadis.compiler.model.NavigationModel
import com.jermey.quo.vadis.compiler.model.TransitionModel
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.render

/** Checks `@Destination` classes with their routes and arguments, and `@Transition`. */
internal class DestinationChecks(private val model: NavigationModel, private val problems: ProblemReporter) {

    fun run() {
        checkDuplicateRoutes()
        model.destinations.forEach { problems.checkArguments(it.declaration, it.arguments) }
        model.routes.forEach { destination ->
            checkPlaceholders(destination)
            if (!destination.declaration.isObject) checkRouteArguments(destination)
        }
        model.transitions.forEach(::checkTransition)
    }

    private fun checkDuplicateRoutes() {
        model.routes.groupBy { it.matchedPath }.values.filter { it.size > 1 }.forEach { duplicates ->
            duplicates.forEach { destination ->
                val others = duplicates.filter { it != destination }.joinToString { it.name }
                problems.error(
                    destination.declaration,
                    "Route '${destination.route}' of '${destination.name}' matches the same links as $others",
                    "Use a different path"
                )
            }
        }
    }

    private fun checkPlaceholders(destination: DestinationModel) {
        val pathPlaceholders = destination.placeholders.take(destination.pathPlaceholderCount)
        destination.placeholders.forEach { placeholder ->
            val argument = destination.argumentFor(placeholder)
            if (argument == null) {
                problems.warning(
                    destination.declaration,
                    "Nothing in '${destination.name}' receives the route parameter '{$placeholder}'",
                    "Add a constructor parameter with that name, or remove it from the route"
                )
            } else if (argument.isOptional && placeholder in pathPlaceholders) {
                problems.error(
                    destination.declaration,
                    "'{$placeholder}' is part of the path of '${destination.name}', so it can't be optional",
                    "Move it behind '?' or remove optional = true"
                )
            }
        }
    }

    /** Deep links must be able to provide a value for each constructor parameter without a default. */
    private fun checkRouteArguments(destination: DestinationModel) {
        if (!destination.declaration.isData && destination.linkArguments.any { it.hasDefault }) {
            problems.error(
                destination.declaration,
                "'${destination.name}' has a route and arguments with default values, but isn't a data class",
                "Make it a data class"
            )
        }
        val branching = destination.branchingArguments
        if (branching.size > MAX_BRANCHING_ARGUMENTS) {
            problems.error(
                destination.declaration,
                "'${destination.name}' has ${branching.size} link arguments with a default value that are private or " +
                    "used by other defaults, but at most $MAX_BRANCHING_ARGUMENTS are supported: " +
                    branching.joinToString { it.parameterName },
                "Make them public, or don't use them in other default values"
            )
        }
        val inRoute = destination.placeholders.mapNotNull(destination::argumentFor).toSet()
        destination.arguments.forEach { argument ->
            val isRequired = !argument.hasDefault && !argument.parameter.type.isMarkedNullable()
            if (isRequired && argument !in inRoute) {
                problems.error(
                    destination.declaration,
                    "Route '${destination.route}' has no value for '${argument.parameterName}' " +
                        "of '${destination.name}'",
                    "Add '{${argument.key}}' to the route, or give the parameter a default value"
                )
            } else if ((isRequired || argument in inRoute) && !argument.parameter.type.isSupportedInDeepLinks) {
                problems.error(
                    destination.declaration,
                    "'${argument.parameterName}' of '${destination.name}' can't be read from a deep link, " +
                        "because its type is ${argument.parameter.type.render()}",
                    "Use a String, number, Boolean or enum"
                )
            }
        }
    }

    private fun checkTransition(transition: TransitionModel) {
        if (transition.preset == null && transition.custom?.transitionGetter == null) {
            problems.error(
                transition.destination,
                "Custom @Transition on '${transition.destination.name}' has no usable customTransition class",
                "Set it to an object, or a class without constructor parameters, " +
                    "that has a 'transition' property of type NavTransition"
            )
        }
    }

    private val DestinationModel.name: String get() = declaration.name.asString()
}
