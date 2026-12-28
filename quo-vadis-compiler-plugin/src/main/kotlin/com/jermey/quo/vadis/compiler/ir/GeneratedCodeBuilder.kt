@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrEnumEntry
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetEnumValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetObjectValueImpl
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/** Fills in function bodies of generated objects. */
internal class GeneratedCodeBuilder(val context: IrPluginContext) {

    fun body(owner: IrClass, name: Name, block: IrBlockBodyBuilder.(FunctionParameters) -> Unit) {
        val function = owner.functions.single { it.name == name && !it.isFakeOverride }
        function.body = DeclarationIrBuilder(context, function.symbol).irBlockBody {
            block(FunctionParameters(function))
        }
    }

    /** Returns a class of the core library, which is always on the classpath of a module that uses this plugin. */
    fun libraryClass(classId: ClassId): IrClass =
        checkNotNull(context.finderForBuiltins().findClass(classId)) {
            "${classId.asFqNameString()} not found. Is quo-vadis-core a dependency, with the plugin's version?"
        }.owner
}

/** Gives access to the parameters of a generated function by name. */
internal class FunctionParameters(function: IrSimpleFunction) {
    private val byName = function.parameters.associateBy { it.name.asString() }
    val receiver: IrValueParameter = checkNotNull(function.dispatchReceiverParameter)

    operator fun get(name: String): IrValueParameter = byName.getValue(name)
}

/** Calls the member function [name] of [owner]. */
internal fun IrBuilderWithScope.callMember(
    owner: IrClass,
    name: String,
    receiver: IrValueParameter,
    vararg arguments: IrExpression
): IrCall = irCall(owner.functions.single { it.name.asString() == name }.symbol).apply {
    this.arguments[0] = irGet(receiver)
    arguments.forEachIndexed { index, argument -> this.arguments[index + 1] = argument }
}

/** `X::class` */
internal fun IrBuilderWithScope.classLiteral(irClass: IrClass): IrExpression {
    val type = irClass.symbol.starProjectedType
    return IrClassReferenceImpl(
        startOffset,
        endOffset,
        context.irBuiltIns.kClassClass.typeWith(type),
        irClass.symbol,
        type
    )
}

/** Reads the instance of an `object`. */
internal fun IrBuilderWithScope.objectInstance(irClass: IrClass): IrExpression =
    IrGetObjectValueImpl(startOffset, endOffset, irClass.symbol.defaultType, irClass.symbol)

/** Reads the instance of an `object`, or null for other classes. */
internal fun IrBuilderWithScope.instanceOrNull(irClass: IrClass): IrExpression =
    if (irClass.isObject) objectInstance(irClass) else irNull()

/** Reads the entry [name] of [enumClass]. */
internal fun IrBuilderWithScope.enumEntry(enumClass: IrClass, name: String): IrExpression {
    val entry = enumClass.declarations.filterIsInstance<IrEnumEntry>().single { it.name.asString() == name }
    return IrGetEnumValueImpl(startOffset, endOffset, enumClass.symbol.defaultType, entry.symbol)
}
