package com.jermey.quo.vadis.ksp.extractors

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.getAllSuperTypes
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.Origin
import com.jermey.quo.vadis.ksp.QuoVadisClassNames
import com.squareup.kotlinpoet.ClassName

/** Finds the navigation configs that either backend generated for the modules that this module depends on. */
internal class DependencyConfigExtractor(private val generatedPackage: String) {

    /** Returns the configs, sorted by name. */
    @OptIn(KspExperimental::class)
    fun extractAll(resolver: Resolver): List<ClassName> =
        resolver.getDeclarationsFromPackage(generatedPackage)
            .filterIsInstance<KSClassDeclaration>()
            .filter { it.origin == Origin.KOTLIN_LIB && it.isNavigationConfig() }
            .map { ClassName(generatedPackage, it.simpleName.asString()) }
            .sortedBy { it.simpleName }
            .toList()

    private fun KSClassDeclaration.isNavigationConfig(): Boolean =
        classKind == ClassKind.OBJECT &&
            simpleName.asString().endsWith(CONFIG_SUFFIX) &&
            getAllSuperTypes().any { type ->
                type.declaration.qualifiedName?.asString() == QuoVadisClassNames.NAVIGATION_CONFIG.canonicalName
            }

    private companion object {
        const val CONFIG_SUFFIX = "NavigationConfig"
    }
}
