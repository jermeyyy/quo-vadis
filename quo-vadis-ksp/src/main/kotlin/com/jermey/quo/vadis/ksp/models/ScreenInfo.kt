package com.jermey.quo.vadis.ksp.models

import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration

/**
 * Extracted metadata from a @Screen annotation.
 *
 * @property functionDeclaration The KSP function declaration for this screen
 * @property functionName Simple function name (e.g., "DetailScreen")
 * @property destinationClass Class declaration for the destination this screen renders
 * @property packageName Package containing this function
 * @property arguments What to pass to the function. Its other parameters have a default value
 */
data class ScreenInfo(
    val functionDeclaration: KSFunctionDeclaration,
    val functionName: String,
    val destinationClass: KSClassDeclaration,
    val packageName: String,
    val arguments: List<FunctionArgument> = emptyList()
)
