@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.model.BoundFunction
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irBranch
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irElseBranch
import org.jetbrains.kotlin.ir.builders.irEquals
import org.jetbrains.kotlin.ir.builders.irFalse
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irImplicitCast
import org.jetbrains.kotlin.ir.builders.irIs
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irTrue
import org.jetbrains.kotlin.ir.builders.irWhen
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.util.isFunction

/**
 * Writes the dispatch to `@Screen`, `@TabsContainer` and `@PaneContainer` functions.
 *
 * It emits plain calls to `@Composable` functions. The Compose compiler plugin runs later and transforms them.
 */
internal object ComposableBodies {

    /** `return when { destination is A -> true; ...; else -> false }` */
    fun IrBlockBodyBuilder.writeHasScreen(screens: List<BoundFunction>, destination: IrValueParameter) {
        val branches = screens.map { irBranch(isScreenOf(destination, it), irTrue()) }
        +irReturn(irWhen(context.irBuiltIns.booleanType, branches + irElseBranch(irFalse())))
    }

    /** `when { destination is A -> AScreen(destination, navigator); ... }` */
    fun IrBlockBodyBuilder.writeScreenContent(screens: List<BoundFunction>, parameters: FunctionParameters) {
        val destination = parameters["destination"]
        val scopes = listOf("navigator", "sharedTransitionScope", "animatedVisibilityScope").map(parameters::get)
        writeWhen(screens.map { screen ->
            val call = call(screen) { type ->
                if (type.classOrNull == screen.target.symbol) {
                    irImplicitCast(irGet(destination), screen.target.symbol.starProjectedType)
                } else {
                    scopes.find { it.type.classOrNull == type.classOrNull }?.let { irGet(it) }
                }
            }
            isScreenOf(destination, screen) to call
        })
    }

    /** `when { key == "app.MainTabs" -> MainTabsWrapper(scope, content); ... }` */
    fun IrBlockBodyBuilder.writeWrapper(wrappers: List<BoundFunction>, parameters: FunctionParameters) {
        val scope = parameters["scope"]
        writeWhen(wrappers.map { wrapper ->
            val call = call(wrapper) { type ->
                when {
                    type.classOrNull == scope.type.classOrNull -> irGet(scope)
                    type.isContentLambda() -> irGet(parameters["content"])
                    else -> null
                }
            }
            irEquals(irGet(parameters["key"]), irString(wrapper.target.wrapperKey)) to call
        })
    }

    /** The compiler represents `@Composable () -> Unit` as a function class of its own until Compose lowers it. */
    private fun IrType.isContentLambda() =
        isFunction() || classFqName?.asString() == "androidx.compose.runtime.internal.ComposableFunction0"

    private fun IrBuilderWithScope.isScreenOf(destination: IrValueParameter, screen: BoundFunction) =
        irIs(irGet(destination), screen.target.symbol.starProjectedType)

    private fun IrBlockBodyBuilder.writeWhen(branches: List<Pair<IrExpression, IrExpression>>) {
        if (branches.isEmpty()) return
        +irWhen(context.irBuiltIns.unitType, branches.map { (condition, call) -> irBranch(condition, call) })
    }

    /** Parameters are matched by type. The ones without a match keep their default value. */
    private fun IrBuilderWithScope.call(target: BoundFunction, argumentOf: (IrType) -> IrExpression?): IrExpression =
        irCall(target.function.symbol).apply {
            target.function.parameters.forEachIndexed { index, parameter ->
                argumentOf(parameter.type)?.let { arguments[index] = it }
            }
        }
}
