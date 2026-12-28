@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.QuoVadisClassIds
import com.jermey.quo.vadis.compiler.model.ArgumentModel
import com.jermey.quo.vadis.compiler.model.DestinationModel
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irEquals
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irIfNull
import org.jetbrains.kotlin.ir.builders.irIfThen
import org.jetbrains.kotlin.ir.builders.irImplicitCast
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irIs
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irTemporary
import org.jetbrains.kotlin.ir.builders.irVararg
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.makeNotNull
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isEnumClass
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties

/** Writes the bodies of the generated deep link handler. */
internal class DeepLinkBodies(
    builder: GeneratedCodeBuilder,
    private val handler: IrClass,
    private val routes: List<DestinationModel>
) {
    private val routesClass = builder.libraryClass(QuoVadisClassIds.GENERATED_ROUTES)
    private val paramsClass = builder.libraryClass(QuoVadisClassIds.GENERATED_ROUTE_PARAMS)

    /** `routes.add("home"); ...` */
    fun IrBlockBodyBuilder.writeConfigure(target: IrValueParameter) {
        routes.forEach { +callMember(routesClass, "add", target, irString(it.route.orEmpty())) }
    }

    /** `if (routeIndex == 0) return Home; ...; return null` */
    fun IrBlockBodyBuilder.writeCreateDestination(parameters: FunctionParameters) {
        routes.forEachIndexed { index, route ->
            +irIfThen(
                context.irBuiltIns.unitType,
                irEquals(irGet(parameters["routeIndex"]), irInt(index)),
                irReturn(create(route, parameters["params"]))
            )
        }
        +irReturn(irNull())
    }

    /** `if (destination is Detail) return fillRoute("detail/{id}", destination.id); ...; return null` */
    fun IrBlockBodyBuilder.writeCreatePath(parameters: FunctionParameters) {
        val destination = parameters["destination"]
        routes.forEach { route ->
            val type = route.declaration.symbol.defaultType
            val values = route.placeholders.map { placeholder ->
                route.argumentFor(placeholder)?.let { readProperty(route.declaration, it, destination) } ?: irNull()
            }
            val path = callMember(
                handler,
                "fillRoute",
                parameters.receiver,
                irString(route.route.orEmpty()),
                irVararg(context.irBuiltIns.anyNType, values)
            )
            +irIfThen(context.irBuiltIns.unitType, irIs(irGet(destination), type), irReturn(path))
        }
        +irReturn(irNull())
    }

    private fun IrBuilderWithScope.readProperty(
        owner: IrClass,
        argument: ArgumentModel,
        instance: IrValueParameter
    ): IrExpression? {
        val getter = owner.properties.find { it.name == argument.parameter.name }?.getter
        return getter?.let {
            irCall(it.symbol).apply { arguments[0] = irImplicitCast(irGet(instance), owner.symbol.defaultType) }
        }
    }

    private fun IrBuilderWithScope.create(route: DestinationModel, params: IrValueParameter): IrExpression =
        if (route.declaration.isObject) {
            objectInstance(route.declaration)
        } else {
            irBlock(resultType = route.declaration.symbol.defaultType) {
                val values = route.linkArguments.mapNotNull { argument ->
                    parse(argument, params)?.let { argument to irTemporary(it) }
                }
                +construct(route, params, values, emptyMap())
            }
        }

    /**
     * Calls the constructor of [route]. A missing value falls back to the parameter's default, which can only be
     * done by leaving the argument out, so each parameter with a default doubles the calls.
     */
    private fun IrBuilderWithScope.construct(
        route: DestinationModel,
        params: IrValueParameter,
        remaining: List<Pair<ArgumentModel, IrVariable>>,
        arguments: Map<ArgumentModel, () -> IrExpression>
    ): IrExpression {
        val (argument, value) = remaining.firstOrNull() ?: return callConstructor(route, arguments)
        val rest = remaining.drop(1)
        val type = argument.parameter.type
        fun with(expression: () -> IrExpression) = construct(route, params, rest, arguments + (argument to expression))
        return when {
            argument.parameter.defaultValue != null -> irIfNull(
                route.declaration.symbol.defaultType,
                irGet(value),
                construct(route, params, rest, arguments),
                with { irImplicitCast(irGet(value), type) }
            )
            type.isMarkedNullable() -> with { irGet(value) }
            else -> with { required(params, value, type) }
        }
    }

    private fun IrBuilderWithScope.callConstructor(
        route: DestinationModel,
        arguments: Map<ArgumentModel, () -> IrExpression>
    ): IrExpression {
        val constructor = checkNotNull(route.declaration.primaryConstructor)
        return irCallConstructor(constructor.symbol, emptyList()).apply {
            route.arguments.forEachIndexed { index, argument ->
                val value = arguments[argument]
                if (value != null) {
                    this.arguments[index] = value()
                } else if (argument.parameter.defaultValue == null) {
                    this.arguments[index] = irNull()
                }
            }
        }
    }

    private fun IrBuilderWithScope.required(params: IrValueParameter, value: IrVariable, type: IrType) =
        callMember(paramsClass, "required", params, irGet(value)).apply {
            typeArguments[0] = type
            this.type = type
        }

    /** Reads the value of [argument], or returns null if its type isn't supported in deep links. */
    private fun IrBuilderWithScope.parse(argument: ArgumentModel, params: IrValueParameter): IrExpression? {
        val type = argument.parameter.type.makeNotNull()
        val getter = GETTERS[type.classFqName?.asString()]
        val enumClass = type.classOrNull?.owner?.takeIf { it.isEnumClass }
        return when {
            getter != null -> callMember(paramsClass, getter, params, irString(argument.key))
            enumClass != null -> {
                val values = enumClass.functions.single { it.name.asString() == "values" && it.parameters.isEmpty() }
                callMember(paramsClass, "enum", params, irString(argument.key), irCall(values.symbol)).apply {
                    typeArguments[0] = type
                    this.type = type.makeNullable()
                }
            }
            else -> null
        }
    }
}

/** Functions of `GeneratedRouteParams` by the type they return. */
private val GETTERS = mapOf(
    "kotlin.String" to "string",
    "kotlin.Int" to "int",
    "kotlin.Long" to "long",
    "kotlin.Float" to "float",
    "kotlin.Double" to "double",
    "kotlin.Boolean" to "boolean"
)

/** Whether a value of this type can be read from the text of a URI. */
internal val IrType.isSupportedInDeepLinks: Boolean
    get() = classFqName?.asString() in GETTERS || classOrNull?.owner?.isEnumClass == true
