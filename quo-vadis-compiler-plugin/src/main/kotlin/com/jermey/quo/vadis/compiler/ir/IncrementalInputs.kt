package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.model.TransitionModel
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.fileMappingTracker
import org.jetbrains.kotlin.config.lookupTracker
import org.jetbrains.kotlin.incremental.components.Position
import org.jetbrains.kotlin.incremental.components.ScopeKind
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import java.io.File

/**
 * Tells incremental Kotlin/JVM compilation what the generated objects depend on. The compiler only knows the
 * dependencies of source files, and the generated objects have none.
 *
 * It does nothing in compilations that aren't incremental, which have no trackers.
 */
internal class IncrementalInputs(private val configuration: CompilerConfiguration) {

    /**
     * Adds [files] to each incremental build that compiles anything. They must be all files with Quo Vadis
     * annotations, because the generated objects are written from scratch each time.
     */
    fun recordSources(files: Set<IrFile>) {
        // The compiler sets the trackers after it has registered the plugins, so they can't be read earlier.
        val tracker = configuration.fileMappingTracker ?: return
        files.forEach { tracker.recordSourceReferencedByCompilerPlugin(File(it.path)) }
    }

    /**
     * Recompiles the destination of a custom transition if the `transition` property changes. The transition's class
     * can be in another module, and the destination's file only mentions the class.
     */
    fun recordTransitions(transitions: List<TransitionModel>) {
        val tracker = configuration.lookupTracker ?: return
        transitions.forEach { transition ->
            val scope = transition.custom?.fqNameWhenAvailable ?: return@forEach
            tracker.record(
                transition.destination.file.path,
                Position.NO_POSITION,
                scope.asString(),
                ScopeKind.CLASSIFIER,
                TRANSITION_PROPERTY
            )
        }
    }
}
