@file:OptIn(ExperimentalCompilerApi::class)

package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.compiler.fir.GeneratedObjectsFirExtension
import com.jermey.quo.vadis.compiler.ir.IncrementalInputs
import com.jermey.quo.vadis.compiler.ir.QuoVadisIrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter

/**
 * Entry point of the Quo Vadis compiler plugin.
 *
 * The generated code calls `@Composable` functions, so this plugin must run before the Compose compiler plugin.
 */
class QuoVadisCompilerPluginRegistrar : CompilerPluginRegistrar() {

    override val pluginId: String = QuoVadisCommandLineProcessor.PLUGIN_ID

    override val supportsK2: Boolean = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        val names = GeneratedNames(configuration.get(QuoVadisCommandLineProcessor.MODULE_PREFIX).orEmpty())
        FirExtensionRegistrarAdapter.registerExtension(QuoVadisFirExtensionRegistrar(names))
        IrGenerationExtension.registerExtension(
            QuoVadisIrGenerationExtension(
                names = names,
                isApiModule = configuration.get(QuoVadisCommandLineProcessor.API_MODULE) ?: false,
                isValidationEnabled = configuration.get(QuoVadisCommandLineProcessor.VALIDATION) ?: true,
                incrementalInputs = IncrementalInputs(configuration)
            )
        )
    }
}

private class QuoVadisFirExtensionRegistrar(private val names: GeneratedNames) : FirExtensionRegistrar() {
    override fun ExtensionRegistrarContext.configurePlugin() {
        +GeneratedObjectsFirExtension.factory(names)
    }
}
