package com.jermey.quo.vadis.compiler.fir

import com.jermey.quo.vadis.compiler.GeneratedNames
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.name.ClassId
import java.util.Collections
import java.util.WeakHashMap

/**
 * Finds the classes that look like generated navigation configs, in this module and in the ones it can see.
 *
 * The backend part of the plugin can only look up classes by name, so it needs the names from the frontend.
 */
internal class DependencyConfigs {

    // Weak and synchronized for the IDE: it uses one plugin instance for a long time, and creates new sessions from
    // several threads whenever code changes. During a compilation, the compiler itself keeps the sessions.
    private val sessions = Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap<FirSession, Boolean>()))

    /** Adds the session of a source set of this compilation. Platform source sets can have more dependencies. */
    fun addSession(session: FirSession) {
        sessions += session
    }

    fun findCandidates(): List<ClassId> {
        val names = synchronized(sessions) { sessions.toList() }.mapNotNull { session ->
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
