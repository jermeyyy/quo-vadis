@file:OptIn(ExperimentalCompilerApi::class)

package com.jermey.quo.vadis.compiler

import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey

/** Reads the plugin's command line options, which the Quo Vadis Gradle plugin sets. */
class QuoVadisCommandLineProcessor : CommandLineProcessor {

    override val pluginId: String = PLUGIN_ID

    override val pluginOptions: Collection<AbstractCliOption> = listOf(
        CliOption(
            optionName = OPTION_MODULE_PREFIX,
            valueDescription = "<prefix>",
            description = "Prefix of the generated object names, e.g. ComposeApp for ComposeAppNavigationConfig",
            required = false
        )
    )

    override fun processOption(option: AbstractCliOption, value: String, configuration: CompilerConfiguration) {
        when (option.optionName) {
            OPTION_MODULE_PREFIX -> configuration.put(MODULE_PREFIX, value)
            else -> throw CliOptionProcessingException("Unknown Quo Vadis option: ${option.optionName}")
        }
    }

    companion object {
        /** Id of the plugin in compiler arguments such as `-Xcompiler-plugin-order`. */
        const val PLUGIN_ID: String = "io.github.jermeyyy.quo-vadis"

        /** Name of the option that sets the prefix of the generated object names. */
        const val OPTION_MODULE_PREFIX: String = "modulePrefix"

        internal val MODULE_PREFIX = CompilerConfigurationKey<String>("Quo Vadis module prefix")
    }
}
