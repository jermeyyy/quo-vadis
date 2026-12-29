@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.GeneratedMembers
import com.jermey.quo.vadis.compiler.GeneratedNames
import com.jermey.quo.vadis.compiler.QuoVadisClassIds
import com.jermey.quo.vadis.compiler.fir.DependencyConfigs
import com.jermey.quo.vadis.compiler.model.NavigationModel
import com.jermey.quo.vadis.compiler.model.NavigationModelReader
import com.jermey.quo.vadis.compiler.validation.NavigationValidator
import com.jermey.quo.vadis.compiler.validation.ProblemReporter
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.isSubclassOf

/** Fills in the bodies of the objects declared by the FIR part of the plugin. */
internal class QuoVadisIrGenerationExtension(
    private val names: GeneratedNames,
    private val isApiModule: Boolean,
    private val isValidationEnabled: Boolean,
    private val incrementalInputs: IncrementalInputs,
    private val dependencyConfigs: DependencyConfigs
) : IrGenerationExtension {

    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        val classes = moduleFragment.files.flatMap { it.declarations }.filterIsInstance<IrClass>()
        val config = classes.singleOrNull { it.classId == names.navigationConfig } ?: return
        val handler = classes.singleOrNull { it.classId == names.deepLinkHandler } ?: return

        val reader = NavigationModelReader(moduleFragment)
        val model = reader.read()
        incrementalInputs.recordSources(reader.annotatedFiles())
        incrementalInputs.recordTransitions(model.transitions)
        if (!isValidationEnabled || isValid(model, pluginContext)) {
            val builder = GeneratedCodeBuilder(pluginContext)
            builder.writeNavigationConfig(config, handler, model)
            builder.writeDeepLinkHandler(handler, model)
        }
    }

    private fun isValid(model: NavigationModel, pluginContext: IrPluginContext): Boolean =
        NavigationValidator(model, isApiModule, ProblemReporter(pluginContext.diagnosticReporter)).validate()

    private fun GeneratedCodeBuilder.writeNavigationConfig(config: IrClass, handler: IrClass, model: NavigationModel) {
        val functions = model.functions
        body(config, GeneratedMembers.CONFIGURE) { parameters ->
            with(ConfigureBody(this@writeNavigationConfig, model)) { write(parameters["spec"]) }
        }
        val dependencies = findDependencies()
        val dependenciesClass = libraryClass(QuoVadisClassIds.GENERATED_DEPENDENCIES)
        body(config, GeneratedMembers.ADD_DEPENDENCIES) { parameters ->
            dependencies.forEach {
                +callMember(dependenciesClass, "add", parameters["dependencies"], objectInstance(it))
            }
        }
        body(config, GeneratedMembers.DEEP_LINK_HANDLER) { +irReturn(objectInstance(handler)) }
        with(ComposableBodies(config)) {
            body(config, GeneratedMembers.HAS_SCREEN) { writeHasScreen(functions.screens, it["destination"]) }
            body(config, GeneratedMembers.SCREEN_CONTENT) { writeScreenContent(functions.screens, it) }
            body(config, GeneratedMembers.TABS_WRAPPER) { writeWrapper(functions.tabsWrappers, it) }
            body(config, GeneratedMembers.PANE_WRAPPER) { writeWrapper(functions.paneWrappers, it) }
        }
    }

    /** Returns the generated configs of other modules, from either backend. */
    private fun GeneratedCodeBuilder.findDependencies(): List<IrClass> {
        val configClass = libraryClass(QuoVadisClassIds.NAVIGATION_CONFIG)
        return dependencyConfigs.findCandidates()
            .filter { it != names.navigationConfig }
            .mapNotNull { context.finderForBuiltins().findClass(it)?.owner }
            .filter { it.isObject && it.isSubclassOf(configClass) }
    }

    private fun GeneratedCodeBuilder.writeDeepLinkHandler(handler: IrClass, model: NavigationModel) {
        with(DeepLinkBodies(this, handler, model.routes)) {
            body(handler, GeneratedMembers.CONFIGURE) { writeConfigure(it["routes"]) }
            body(handler, GeneratedMembers.CREATE_DESTINATION) { writeCreateDestination(it) }
            body(handler, GeneratedMembers.CREATE_PATH) { writeCreatePath(it) }
        }
    }
}
