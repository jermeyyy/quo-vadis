package com.jermey.quo.vadis.ksp.extractors

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSValueParameter
import com.jermey.quo.vadis.ksp.models.ArgumentValue
import com.jermey.quo.vadis.ksp.models.FunctionArgument
import com.jermey.quo.vadis.ksp.models.ScreenInfo

/**
 * Extracts @Screen annotations into ScreenInfo models.
 *
 * A screen binding connects a @Composable function to a destination class.
 * This extractor handles:
 * - Function name and package extraction
 * - Destination class reference resolution
 * - Detection of the parameters that generated code provides, by their type
 *
 * @property logger KSP logger for error/warning output
 */
class ScreenExtractor(
    private val logger: KSPLogger
) {

    companion object {
        private const val NAVIGATOR = "com.jermey.quo.vadis.core.navigation.navigator.Navigator"
        private const val SHARED_TRANSITION_SCOPE = "SharedTransitionScope"
        private const val ANIMATED_VISIBILITY_SCOPE = "AnimatedVisibilityScope"
    }

    /**
     * Extract ScreenInfo from a function declaration.
     *
     * @param functionDeclaration The @Composable function annotated with @Screen
     * @return ScreenInfo or null if extraction fails
     */
    fun extract(functionDeclaration: KSFunctionDeclaration): ScreenInfo? {
        val annotation = functionDeclaration.annotations.find {
            it.shortName.asString() == "Screen"
        } ?: return null

        // First argument of @Screen is the destination class (KClass<*>)
        val destinationType = annotation.arguments.firstOrNull()?.value as? KSType
        val destinationClass = destinationType?.declaration as? KSClassDeclaration
        if (destinationClass == null) {
            logger.warn("Could not resolve destination class for @Screen on ${functionDeclaration.simpleName.asString()}")
            return null
        }

        // Ensure the destination class has a qualified name (required for code generation)
        if (destinationClass.qualifiedName == null) {
            logger.warn(
                "Destination class for @Screen on ${functionDeclaration.simpleName.asString()} " +
                    "has no qualified name - skipping. This can happen if the class is local or not yet compiled."
            )
            return null
        }

        return ScreenInfo(
            functionDeclaration = functionDeclaration,
            functionName = functionDeclaration.simpleName.asString(),
            destinationClass = destinationClass,
            packageName = functionDeclaration.packageName.asString(),
            arguments = functionDeclaration.parameters.mapNotNull { extractArgument(it, destinationClass) }
        )
    }

    /**
     * Finds what to pass for [parameter] by its type. A navigator with a default value, such as `koinInject()`, keeps
     * the default.
     */
    private fun extractArgument(parameter: KSValueParameter, destinationClass: KSClassDeclaration): FunctionArgument? {
        val type = parameter.type.resolve()
        val value = when {
            type.declaration.qualifiedName?.asString() == destinationClass.qualifiedName?.asString() ->
                ArgumentValue.DESTINATION
            type.declaration.qualifiedName?.asString() == NAVIGATOR ->
                ArgumentValue.NAVIGATOR.takeUnless { parameter.hasDefault }
            type.declaration.simpleName.asString() == SHARED_TRANSITION_SCOPE -> ArgumentValue.SHARED_TRANSITION_SCOPE
            type.declaration.simpleName.asString() == ANIMATED_VISIBILITY_SCOPE ->
                ArgumentValue.ANIMATED_VISIBILITY_SCOPE
            else -> null
        }
        val name = parameter.name?.asString()
        return if (value == null || name == null) null else FunctionArgument(name, value, type.isMarkedNullable)
    }

    /**
     * Extract all @Screen-annotated functions from the resolver.
     *
     * @param resolver KSP resolver to query for symbols
     * @return List of ScreenInfo for all @Screen-annotated functions
     */
    fun extractAll(resolver: Resolver): List<ScreenInfo> {
        return resolver.getSymbolsWithAnnotation("com.jermey.quo.vadis.annotations.Screen")
            .filterIsInstance<KSFunctionDeclaration>()
            .mapNotNull { extract(it) }
            .toList()
    }
}
