@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.validation

import com.jermey.quo.vadis.compiler.QuoVadisAnnotations
import com.jermey.quo.vadis.compiler.model.NavigationModel
import com.jermey.quo.vadis.compiler.model.TabItemModel
import com.jermey.quo.vadis.compiler.model.TabsModel
import com.jermey.quo.vadis.compiler.model.readArguments
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isObject

/** Checks `@Tabs` and `@TabItem` classes. */
internal class TabChecks(private val model: NavigationModel, private val problems: ProblemReporter) {

    private val nestedTabs: Map<IrClass, List<IrClass>> =
        model.tabs.associate { tabs -> tabs.container to tabs.items.map { it.item } }

    fun run() {
        model.tabItems.forEach(::checkItem)
        model.tabs.forEach { tabs ->
            checkDefaultTab(tabs)
            if (tabs.isInThisModule) checkContainer(tabs)
        }
        checkNesting()
    }

    private fun checkItem(tab: TabItemModel) {
        val name = tab.item.name
        val kinds = ITEM_KINDS.filter { tab.item.hasAnnotation(it) }.map { "@${it.shortName()}" }
        if (kinds.size != 1) {
            val found = if (kinds.isEmpty()) "none of them" else kinds.joinToString(" and ")
            problems.error(
                tab.item,
                "@TabItem '$name' needs exactly one of @Destination, @Stack and @Tabs, but has $found",
                "Keep the one that describes the content of the tab"
            )
        } else if (tab.isDestination && !tab.item.isObject) {
            problems.error(tab.item, "Tab '$name' must be an object", "Change it to 'data object $name'")
        }
        if (!tab.parent.hasAnnotation(QuoVadisAnnotations.TABS)) {
            problems.error(
                tab.item,
                "Parent '${tab.parent.name}' of @TabItem '$name' has no @Tabs annotation",
                "Add @Tabs to '${tab.parent.name}' or use another parent"
            )
        }
    }

    private fun checkDefaultTab(tabs: TabsModel) {
        val name = tabs.container.name
        val defaults = tabs.items.filter { it.isDefault }
        if (defaults.size > 1) {
            problems.error(
                defaults.last().item,
                "@Tabs '$name' has several default tabs: ${defaults.joinToString { it.item.name.asString() }}",
                "Keep isDefault = true on one @TabItem"
            )
        } else if (defaults.isEmpty() && tabs.items.isNotEmpty() && tabs.isInThisModule) {
            problems.warning(
                tabs.container,
                "@Tabs '$name' has no default tab, so the first one is used",
                "Add isDefault = true to one @TabItem"
            )
        }
    }

    private fun checkContainer(tabs: TabsModel) {
        val container = tabs.container
        if (tabs.items.isEmpty()) {
            problems.warning(
                container,
                "@Tabs '${container.name}' has no tabs in this module",
                "Add a @TabItem(parent = ${container.name}::class), or ignore this if other modules add them"
            )
        }
        if (container.isObject) return
        val arguments = container.readArguments()
        // Destinations are checked by DestinationChecks.
        if (!container.hasAnnotation(QuoVadisAnnotations.DESTINATION)) problems.checkArguments(container, arguments)
        val missing = arguments.filterNot { it.isAnnotated }
        if (missing.isNotEmpty()) {
            problems.error(
                container,
                "Constructor parameters of @Tabs '${container.name}' without @Argument: " +
                    missing.joinToString { it.parameterName },
                "Add @Argument to them"
            )
        }
    }

    private fun checkNesting() {
        val cycle = nestedTabs.keys.firstNotNullOfOrNull { findCycle(listOf(it)) }
        if (cycle != null) {
            val local = cycle.firstOrNull { it.fileOrNull != null } ?: return
            problems.error(
                local,
                "Tabs contain each other: ${cycle.joinToString(" -> ") { it.name.asString() }}",
                "Remove one of the @TabItem annotations"
            )
            return
        }
        model.tabs.filter { it.isInThisModule && depth(it.container) > MAX_DEPTH }.forEach { tabs ->
            problems.warning(
                tabs.container,
                "Tabs are nested more than $MAX_DEPTH levels deep in '${tabs.container.name}'",
                "Use fewer levels, which are easier to navigate"
            )
        }
    }

    private fun findCycle(path: List<IrClass>): List<IrClass>? =
        nestedTabs[path.last()].orEmpty().firstNotNullOfOrNull { child ->
            if (child in path) path.dropWhile { it != child } + child else findCycle(path + child)
        }

    private fun depth(container: IrClass): Int =
        nestedTabs[container]?.let { children -> 1 + (children.maxOfOrNull(::depth) ?: 0) } ?: 0

    private val TabsModel.isInThisModule: Boolean get() = container.fileOrNull != null

    private companion object {
        const val MAX_DEPTH = 3
        val ITEM_KINDS = listOf(QuoVadisAnnotations.DESTINATION, QuoVadisAnnotations.STACK, QuoVadisAnnotations.TABS)
    }
}
