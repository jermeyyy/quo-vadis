package com.jermey.quo.vadis.compiler.fir

import com.jermey.quo.vadis.compiler.GeneratedNames
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.name.ClassId

/**
 * Finds the classes that look like generated navigation configs, in this module and in the ones it can see.
 *
 * The backend part of the plugin can only look up classes by name, so it needs the names from the frontend.
 */
internal class DependencyConfigs {

    /** Sessions of the source sets of this compilation. Platform source sets can have more dependencies. */
    val sessions = mutableListOf<FirSession>()

    fun findCandidates(): List<ClassId> {
        val names = sessions.mapNotNull { session ->
            session.symbolProvider.symbolNamesProvider.getTopLevelClassifierNamesInPackage(GeneratedNames.PACKAGE)
        }
        // Null means that the compiler can't list the package. An incomplete config would only fail in the app.
        check(names.isNotEmpty()) { "Quo Vadis can't list the navigation configs of this module's dependencies" }
        return names.flatten().distinct()
            .filter { it.asString().endsWith(GeneratedNames.CONFIG_SUFFIX) }
            .sorted()
            .map { ClassId(GeneratedNames.PACKAGE, it) }
    }
}
