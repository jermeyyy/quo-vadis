package com.jermey.quo.vadis.ksp.models

/**
 * An argument of a generated call to a `@Screen`, `@TabsContainer` or `@PaneContainer` function.
 *
 * @property parameterName Name of the function's parameter, which can be any name because parameters are found by type
 * @property value What generated code passes
 * @property isNullable True if the parameter accepts null
 */
data class FunctionArgument(
    val parameterName: String,
    val value: ArgumentValue,
    val isNullable: Boolean = false
)

/** A value that generated code can pass to a composable function. */
enum class ArgumentValue {
    DESTINATION,
    NAVIGATOR,
    SHARED_TRANSITION_SCOPE,
    ANIMATED_VISIBILITY_SCOPE,
    CONTAINER_SCOPE,
    CONTAINER_CONTENT
}
