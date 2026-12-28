@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.model

import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.getAnnotation
import org.jetbrains.kotlin.name.FqName

/** Reads the arguments of an annotation. Arguments left at their default are null. */
@JvmInline
internal value class AnnotationArguments(private val annotation: IrAnnotation) {

    fun string(name: String): String? = (argument(name) as? IrConst)?.value as? String

    fun boolean(name: String): Boolean? = (argument(name) as? IrConst)?.value as? Boolean

    fun enumEntry(name: String): String? =
        (argument(name) as? IrGetEnumValue)?.symbol?.owner?.name?.asString()

    fun irClass(name: String): IrClass? =
        (argument(name) as? IrClassReference)?.classType?.classOrNull?.owner

    private fun argument(name: String): IrExpression? {
        val index = annotation.symbol.owner.parameters.indexOfFirst { it.name.asString() == name }
        return annotation.arguments.getOrNull(index)
    }
}

internal fun IrAnnotationContainer.argumentsOf(annotation: FqName): AnnotationArguments? =
    getAnnotation(annotation)?.let(::AnnotationArguments)

/** Whether instances can exist that have exactly this class. */
internal val IrClass.isInstantiable: Boolean
    get() = kind == ClassKind.OBJECT ||
        kind == ClassKind.CLASS && modality != Modality.SEALED && modality != Modality.ABSTRACT
