@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.ir

import com.jermey.quo.vadis.compiler.QuoVadisClassIds
import com.jermey.quo.vadis.compiler.model.NavigationModel
import com.jermey.quo.vadis.compiler.model.PanesModel
import com.jermey.quo.vadis.compiler.model.StackModel
import com.jermey.quo.vadis.compiler.model.TabsModel
import com.jermey.quo.vadis.compiler.model.TransitionModel
import com.jermey.quo.vadis.compiler.model.isInstantiable
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.builders.IrBlockBodyBuilder
import org.jetbrains.kotlin.ir.builders.irBoolean
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.properties

/** Writes `GeneratedNavigationConfig.configure`, which describes the module to a `GeneratedConfigSpec`. */
internal class ConfigureBody(builder: GeneratedCodeBuilder, private val model: NavigationModel) {

    private val specClass = builder.libraryClass(QuoVadisClassIds.GENERATED_CONFIG_SPEC)
    private val paneRole = builder.libraryClass(QuoVadisClassIds.PANE_ROLE)
    private val paneBackBehavior = builder.libraryClass(QuoVadisClassIds.PANE_BACK_BEHAVIOR)
    private val navTransition = builder.libraryClass(QuoVadisClassIds.NAV_TRANSITION)

    fun IrBlockBodyBuilder.write(spec: IrValueParameter) {
        model.tabs.forEach { writeTabs(spec, it) }
        model.stacks.forEach { writeStack(spec, it) }
        model.panes.forEach { writePanes(spec, it) }
        model.transitions.forEach { transition ->
            instance(transition)?.let { add(spec, "transition", classLiteral(transition.destination), it) }
        }
        model.modals.forEach { modal ->
            if (modal.containerScopeKey != null) {
                add(spec, "modalContainer", irString(modal.containerScopeKey))
            } else {
                add(spec, "modal", classLiteral(modal.declaration))
            }
        }
        model.functions.tabsWrappers.forEach { add(spec, "tabsWrapper", irString(it.target.wrapperKey)) }
        model.functions.paneWrappers.forEach { add(spec, "paneWrapper", irString(it.target.wrapperKey)) }
        rootContainers().forEach { add(spec, "root", classLiteral(it)) }
    }

    private fun IrBlockBodyBuilder.writeStack(spec: IrValueParameter, stack: StackModel) {
        add(spec, "stack", classLiteral(stack.container), irString(stack.scopeKey))
        stack.destinations.map { it.declaration }.forEach { destination ->
            add(
                spec,
                "stackScreen",
                classLiteral(stack.container),
                classLiteral(destination),
                instanceOrNull(destination)
            )
            addScopeMember(spec, stack.scopeKey, destination)
        }
    }

    private fun IrBlockBodyBuilder.writeTabs(spec: IrValueParameter, tabs: TabsModel) {
        add(spec, "tabs", classLiteral(tabs.container), irString(tabs.scopeKey))
        tabs.items.forEach { tab ->
            val container = classLiteral(tabs.container)
            val item = classLiteral(tab.item)
            if (tab.isDestination && tab.item.isObject) {
                add(spec, "screenTab", container, item, objectInstance(tab.item), irBoolean(tab.isDefault))
            } else {
                add(spec, "containerTab", container, item, irBoolean(tab.isDefault))
            }
            addScopeMember(spec, tabs.scopeKey, tab.item)
            tab.stack?.destinations?.forEach { addScopeMember(spec, tabs.scopeKey, it.declaration) }
        }
    }

    private fun IrBlockBodyBuilder.writePanes(spec: IrValueParameter, panes: PanesModel) {
        val backBehavior = enumEntry(paneBackBehavior, panes.backBehavior)
        add(spec, "panes", classLiteral(panes.container), irString(panes.scopeKey), backBehavior)
        panes.items.groupBy { it.role }.forEach { (role, items) ->
            // The object is the root, so classes with the same role must not replace it
            val root = items.map { it.destination.declaration }.lastOrNull { it.isObject }
            val rootInstance = root?.let { objectInstance(it) } ?: irNull()
            add(spec, "pane", classLiteral(panes.container), enumEntry(paneRole, role), rootInstance)
        }
        panes.items.forEach { item ->
            add(
                spec,
                "paneRole",
                irString(panes.scopeKey),
                classLiteral(item.destination.declaration),
                enumEntry(paneRole, item.role)
            )
        }
        panes.destinations.forEach { addScopeMember(spec, panes.scopeKey, it.declaration) }
    }

    private fun IrBlockBodyBuilder.addScopeMember(spec: IrValueParameter, scopeKey: String, member: IrClass) =
        add(spec, "scopeMember", irString(scopeKey), classLiteral(member))

    private fun IrBlockBodyBuilder.add(
        spec: IrValueParameter,
        function: String,
        vararg arguments: IrExpression
    ) {
        +callMember(specClass, function, spec, *arguments)
    }

    /** `NavTransition.Fade`, or the `transition` property of a custom transition class. */
    private fun IrBlockBodyBuilder.instance(transition: TransitionModel): IrExpression? {
        val owner = if (transition.preset != null) navTransition.companionObject() else transition.custom
        val getter = if (transition.preset != null) owner?.getterOf(transition.preset) else owner?.transitionGetter
        if (owner == null || getter == null) return null
        return irCall(getter.symbol).apply {
            arguments[0] = if (owner.isObject) {
                objectInstance(owner)
            } else {
                irCallConstructor(checkNotNull(owner.constructorWithoutArguments).symbol, emptyList())
            }
        }
    }

    /** All containers can be roots, except stacks that are the content of a tab. */
    private fun rootContainers(): List<IrClass> {
        val nestedStacks = model.tabs.flatMap { it.items }.mapNotNull { it.stack?.container }.toSet()
        return model.tabs.map { it.container } +
            model.stacks.map { it.container }.filter { it !in nestedStacks } +
            model.panes.map { it.container }
    }
}

/** The property of a custom transition class that holds the transition. */
internal const val TRANSITION_PROPERTY = "transition"

/** The getter of a custom transition class's `transition` property, or null if generated code can't use the class. */
internal val IrClass.transitionGetter: IrSimpleFunction?
    get() = getterOf(TRANSITION_PROPERTY)?.takeIf { getter ->
        !getter.returnType.isMarkedNullable() &&
            getter.returnType.classOrNull?.owner?.classId == QuoVadisClassIds.NAV_TRANSITION &&
            (isObject || constructorWithoutArguments != null)
    }

private fun IrClass.getterOf(property: String): IrSimpleFunction? =
    properties.singleOrNull { it.name.asString() == property }?.getter

private val IrClass.constructorWithoutArguments: IrConstructor?
    get() = constructors.takeIf { isInstantiable }.orEmpty().firstOrNull { constructor ->
        !DescriptorVisibilities.isPrivate(constructor.visibility) &&
            constructor.parameters.all { it.defaultValue != null }
    }

/** The key under which the runtime looks up the wrapper of a container: its qualified name. */
internal val IrClass.wrapperKey: String get() = checkNotNull(fqNameWhenAvailable).asString()
