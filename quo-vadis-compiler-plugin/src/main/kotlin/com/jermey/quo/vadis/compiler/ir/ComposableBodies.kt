@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.model.BoundFunction
import com.jermey.quo.vadis.compiler.model.ParameterRole
import com.jermey.quo.vadis.compiler.model.roleOf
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
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.starProjectedType

/**
 * Writes the dispatch to `@Screen`, `@TabsContainer` and `@PaneContainer` functions.
 *
 * It emits plain calls to `@Composable` functions. The Compose compiler plugin runs later and transforms them.
 */
internal class ComposableBodies(private val config: IrClass) {

    /** `return when { destination is A -> true; ...; else -> false }` */
    fun IrBlockBodyBuilder.writeHasScreen(screens: List<BoundFunction>, destination: IrValueParameter) {
        val branches = screens.map { irBranch(isScreenOf(destination, it), irTrue()) }
        +irReturn(irWhen(context.irBuiltIns.booleanType, branches + irElseBranch(irFalse())))
    }

    /** `when { destination is A -> AScreen(destination, navigator); ... }` */
    fun IrBlockBodyBuilder.writeScreenContent(screens: List<BoundFunction>, parameters: FunctionParameters) {
        val destination = parameters["destination"]
        writeWhen(screens.map { isScreenOf(destination, it) to call(it, parameters) })
    }

    /** `when { key == "app.MainTabs" -> MainTabsWrapper(scope, content); ... }` */
    fun IrBlockBodyBuilder.writeWrapper(wrappers: List<BoundFunction>, parameters: FunctionParameters) {
        writeWhen(wrappers.map { wrapper ->
            irEquals(irGet(parameters["key"]), irString(wrapper.target.wrapperKey)) to call(wrapper, parameters)
        })
    }

    private fun IrBuilderWithScope.isScreenOf(destination: IrValueParameter, screen: BoundFunction) =
        irIs(irGet(destination), screen.target.symbol.starProjectedType)

    private fun IrBlockBodyBuilder.writeWhen(branches: List<Pair<IrExpression, IrExpression>>) {
        if (branches.isEmpty()) return
        +irWhen(context.irBuiltIns.unitType, branches.map { (condition, call) -> irBranch(condition, call) })
    }

    /** Parameters without a [ParameterRole] keep their default value. */
    private fun IrBuilderWithScope.call(target: BoundFunction, parameters: FunctionParameters): IrExpression =
        irCall(target.function.symbol).apply {
            target.function.parameters.forEachIndexed { index, parameter ->
                target.roleOf(parameter)?.let { role ->
                    val value = irGet(parameters[role.generatedName])
                    arguments[index] = when (role) {
                        ParameterRole.DESTINATION ->
                            irImplicitCast(value, target.target.symbol.starProjectedType)
                        ParameterRole.NAVIGATOR ->
                            callMember(config, "requireNavigator", parameters.receiver, value)
                        else -> value
                    }
                }
            }
        }
}
