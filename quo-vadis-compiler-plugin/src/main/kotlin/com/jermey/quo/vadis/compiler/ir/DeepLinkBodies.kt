@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.QuoVadisClassIds
import com.jermey.quo.vadis.compiler.model.ArgumentModel
import com.jermey.quo.vadis.compiler.model.DestinationModel
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.IrElement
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
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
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
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid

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
                route.argumentFor(placeholder)?.let {
                    readProperty(route.declaration, it, irImplicitCast(irGet(destination), type))
                } ?: irNull()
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
        instance: IrExpression
    ): IrExpression? {
        val getter = owner.properties.find { it.name == argument.parameter.name }?.getter
        return getter?.let {
            irCall(it.symbol).apply { arguments[0] = instance }
        }
    }

    /**
     * Creates the destination of [route]. Values for parameters with a default are applied with `copy`, because the
     * default is only used if the constructor call leaves the parameter out:
     * `val base = Search(params.required(text)); base.copy(page = page ?: base.page)`
     *
     * Parameters that `copy` can't handle, such as `page` in `title: String = "Page $page"`, get one constructor call
     * with the value and one without. Each of them doubles the code, so [MAX_BRANCHING_ARGUMENTS] limits their number.
     */
    private fun IrBuilderWithScope.create(route: DestinationModel, params: IrValueParameter): IrExpression {
        if (route.declaration.isObject) return objectInstance(route.declaration)
        val constructed = route.branchingArguments
        val copied = route.linkArguments.filter { it.hasDefault && it !in constructed }
        return createWith(route, params, copied, constructed, emptyMap())
    }

    private fun IrBuilderWithScope.createWith(
        route: DestinationModel,
        params: IrValueParameter,
        copied: List<ArgumentModel>,
        undecided: List<ArgumentModel>,
        values: Map<ArgumentModel, IrVariable>
    ): IrExpression {
        val type = route.declaration.symbol.defaultType
        val next = undecided.firstOrNull()
        val rest = undecided.drop(1)
        return irBlock(resultType = type) {
            if (next != null) {
                val value = irTemporary(parse(next, params) ?: irNull())
                val withoutValue = createWith(route, params, copied, rest, values)
                val withValue = createWith(route, params, copied, rest, values + (next to value))
                +irIfNull(type, irGet(value), withoutValue, withValue)
            } else if (copied.isEmpty()) {
                +construct(route, params, values)
            } else {
                +copyWithValues(route, irTemporary(construct(route, params, values)), copied, params)
            }
        }
    }

    /** Calls the constructor with the required arguments and [values]. */
    private fun IrBuilderWithScope.construct(
        route: DestinationModel,
        params: IrValueParameter,
        values: Map<ArgumentModel, IrVariable>
    ): IrExpression {
        val constructor = checkNotNull(route.declaration.primaryConstructor)
        return irCallConstructor(constructor.symbol, emptyList()).apply {
            route.arguments.forEachIndexed { index, argument ->
                val type = argument.parameter.type
                val variable = values[argument]
                if (variable != null) {
                    arguments[index] = irImplicitCast(irGet(variable), type)
                } else if (!argument.hasDefault) {
                    val value = if (argument in route.linkArguments) parse(argument, params) else null
                    arguments[index] = when {
                        value == null -> irNull()
                        type.isMarkedNullable() -> value
                        else -> required(params, value, type)
                    }
                }
            }
        }
    }

    private fun IrBuilderWithScope.copyWithValues(
        route: DestinationModel,
        base: IrVariable,
        arguments: List<ArgumentModel>,
        params: IrValueParameter
    ): IrExpression {
        val owner = route.declaration
        val copy = owner.functions.single {
            it.name.asString() == "copy" && it.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER
        }
        return irCall(copy.symbol).apply {
            this.arguments[0] = irGet(base)
            arguments.forEach { argument ->
                val current = readProperty(owner, argument, irGet(base))
                val value = parse(argument, params)
                if (current != null && value != null) {
                    this.arguments[route.arguments.indexOf(argument) + 1] = irValueOrElse(argument, value, current)
                }
            }
        }
    }

    /** `value ?: current` */
    private fun IrBuilderWithScope.irValueOrElse(
        argument: ArgumentModel,
        value: IrExpression,
        current: IrExpression
    ): IrExpression {
        val type = argument.parameter.type
        return irBlock(resultType = type) {
            val parsed = irTemporary(value)
            +irIfNull(type, irGet(parsed), current, irImplicitCast(irGet(parsed), type))
        }
    }

    private fun IrBuilderWithScope.required(params: IrValueParameter, value: IrExpression, type: IrType) =
        callMember(paramsClass, "required", params, value).apply {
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

/** The most [branchingArguments] a destination can have. */
internal const val MAX_BRANCHING_ARGUMENTS = 4

/** The arguments with a default that must be passed to the constructor, because `copy` can't set them. */
internal val DestinationModel.branchingArguments: List<ArgumentModel>
    get() = linkArguments.filter { it.hasDefault && !canCopy(it) }

/** Whether [argument] can be set after construction: other defaults don't use it, and its property can be read. */
private fun DestinationModel.canCopy(argument: ArgumentModel): Boolean {
    val getter = declaration.properties.find { it.name == argument.parameter.name }?.getter
    return getter != null &&
        !DescriptorVisibilities.isPrivate(getter.visibility) &&
        arguments.none { it.parameter.defaultValue?.uses(argument.parameter) == true }
}

private fun IrElement.uses(parameter: IrValueParameter): Boolean {
    var isUsed = false
    acceptVoid(object : IrVisitorVoid() {
        override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)

        override fun visitGetValue(expression: IrGetValue) {
            if (expression.symbol == parameter.symbol) isUsed = true
        }
    })
    return isUsed
}
