package com.jermey.quo.vadis.compiler.validation

import com.jermey.quo.vadis.compiler.model.ArgumentModel
import org.jetbrains.kotlin.ir.declarations.IrClass

/** Checks the `@Argument` parameters of a destination or container, with or without a route. */
internal fun ProblemReporter.checkArguments(owner: IrClass, arguments: List<ArgumentModel>) {
    val annotated = arguments.filter { it.isAnnotated }
    annotated.groupBy { it.key }.filterValues { it.size > 1 }.keys.forEach { key ->
        error(
            owner,
            "Several arguments of '${owner.name}' use the key '$key'",
            "Use a different key for each @Argument"
        )
    }
    annotated.filter { it.isOptional && !it.hasDefault }.forEach { argument ->
        error(
            owner,
            "Optional argument '${argument.parameterName}' of '${owner.name}' has no default value",
            "Add a default value"
        )
    }
}
