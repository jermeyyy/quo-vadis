@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.GeneratedMembers
import com.jermey.quo.vadis.compiler.GeneratedNames
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irFalse
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.name.Name

/** Fills in the bodies of the objects declared by the FIR part of the plugin. */
internal class QuoVadisIrGenerationExtension(private val names: GeneratedNames) : IrGenerationExtension {

    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        val classes = moduleFragment.files.flatMap { it.declarations }.filterIsInstance<IrClass>()
        val config = classes.singleOrNull { it.classId == names.navigationConfig } ?: return
        val handler = classes.singleOrNull { it.classId == names.deepLinkHandler } ?: return

        with(BodyWriter(pluginContext)) {
            config.body(GeneratedMembers.CONFIGURE) {}
            config.body(GeneratedMembers.DEEP_LINK_HANDLER) { +irReturn(irGetObject(handler.symbol)) }
            config.body(GeneratedMembers.HAS_SCREEN) { +irReturn(irFalse()) }
            config.body(GeneratedMembers.SCREEN_CONTENT) {}
            config.body(GeneratedMembers.TABS_WRAPPER) {}
            config.body(GeneratedMembers.PANE_WRAPPER) {}
            handler.body(GeneratedMembers.CONFIGURE) {}
            handler.body(GeneratedMembers.CREATE_DESTINATION) { +irReturn(irNull()) }
            handler.body(GeneratedMembers.CREATE_PATH) { +irReturn(irNull()) }
        }
    }
}

private class BodyWriter(private val context: IrPluginContext) {
    fun IrClass.body(name: Name, block: IrBlockBodyBuilder.() -> Unit) {
        val function = functions.single { it.name == name && !it.isFakeOverride }
        function.body = DeclarationIrBuilder(context, function.symbol).irBlockBody(body = block)
    }
}
