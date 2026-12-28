@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.model

import com.jermey.quo.vadis.compiler.QuoVadisClassIds
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.name.ClassId

/** A function that an annotation binds to [target]. */
internal class BoundFunction(val function: IrSimpleFunction, val target: IrClass, val kind: FunctionKind)

/** What a [BoundFunction] shows. */
internal enum class FunctionKind(val roles: Set<ParameterRole>) {
    SCREEN(
        setOf(
            ParameterRole.DESTINATION,
            ParameterRole.NAVIGATOR,
            ParameterRole.SHARED_TRANSITION_SCOPE,
            ParameterRole.ANIMATED_VISIBILITY_SCOPE
        )
    ),
    TABS_WRAPPER(setOf(ParameterRole.TABS_SCOPE, ParameterRole.CONTENT)),
    PANE_WRAPPER(setOf(ParameterRole.PANE_SCOPE, ParameterRole.CONTENT));

    val acceptedTypes: String get() = roles.joinToString { it.typeDescription }
}

/**
 * A value that generated code can pass to a [BoundFunction]. [generatedName] is the parameter of the generated
 * function that holds it.
 */
internal enum class ParameterRole(
    val generatedName: String,
    val typeDescription: String,
    val classId: ClassId? = null,
    val isNullable: Boolean = false
) {
    DESTINATION("destination", "the destination"),
    NAVIGATOR("navigator", "Navigator", QuoVadisClassIds.NAVIGATOR),
    SHARED_TRANSITION_SCOPE(
        "sharedTransitionScope",
        "SharedTransitionScope?",
        QuoVadisClassIds.SHARED_TRANSITION_SCOPE,
        isNullable = true
    ),
    ANIMATED_VISIBILITY_SCOPE(
        "animatedVisibilityScope",
        "AnimatedVisibilityScope?",
        QuoVadisClassIds.ANIMATED_VISIBILITY_SCOPE,
        isNullable = true
    ),
    TABS_SCOPE("scope", "TabsContainerScope", QuoVadisClassIds.TABS_CONTAINER_SCOPE),
    PANE_SCOPE("scope", "PaneContainerScope", QuoVadisClassIds.PANE_CONTAINER_SCOPE),
    CONTENT("content", "@Composable () -> Unit")
}

/** Returns what to pass for [parameter], decided by its type, or null if generated code has no such value. */
internal fun BoundFunction.roleOf(parameter: IrValueParameter): ParameterRole? = kind.roles.find { role ->
    val type = parameter.type
    val matches = when (role) {
        ParameterRole.DESTINATION -> type.classOrNull == target.symbol
        ParameterRole.CONTENT -> type.isContentLambda()
        else -> type.classOrNull?.owner?.classId == role.classId
    }
    matches && (!role.isNullable || type.isMarkedNullable())
}

/** The compiler represents `@Composable () -> Unit` as a function class of its own until Compose lowers it. */
private fun IrType.isContentLambda(): Boolean =
    classFqName?.asString() == "androidx.compose.runtime.internal.ComposableFunction0" &&
        (this as IrSimpleType).arguments.single().typeOrNull?.isUnit() == true
