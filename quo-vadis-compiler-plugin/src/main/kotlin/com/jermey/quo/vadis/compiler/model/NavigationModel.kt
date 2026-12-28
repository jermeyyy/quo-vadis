package com.jermey.quo.vadis.compiler.model

import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrValueParameter

/** Everything a module declares with Quo Vadis annotations, in source order. */
internal class NavigationModel(
    val stacks: List<StackModel>,
    val tabs: List<TabsModel>,
    val tabItems: List<TabItemModel>,
    val panes: List<PanesModel>,
    val destinations: List<DestinationModel>,
    val transitions: List<TransitionModel>,
    val modals: List<ModalModel>,
    val functions: FunctionsModel
) {
    /** Destinations that deep links can open. */
    val routes: List<DestinationModel> = destinations.filter { it.route != null && it.isConcrete }
}

/** The composable functions that generated code calls. */
internal class FunctionsModel(
    val screens: List<BoundFunction>,
    val tabsWrappers: List<BoundFunction>,
    val paneWrappers: List<BoundFunction>
)

/** A `@Stack` class. [destinations] has the [start] destination first. */
internal class StackModel(
    val container: IrClass,
    val scopeKey: String,
    val start: IrClass?,
    val destinations: List<DestinationModel>
)

/** A `@Tabs` class with the `@TabItem`s declared in this module, default tab first. */
internal class TabsModel(val container: IrClass, val scopeKey: String, val items: List<TabItemModel>)

/** A `@TabItem` class. [parent] may come from another module, and [stack] is set if the tab is a `@Stack`. */
internal class TabItemModel(
    val item: IrClass,
    val parent: IrClass,
    val isDefault: Boolean,
    val isDestination: Boolean,
    val stack: StackModel?
)

/** A `@Pane` class. [roots] are its `@PaneItem`s. */
internal class PanesModel(
    val container: IrClass,
    val scopeKey: String,
    val backBehavior: String,
    val roots: List<PaneRootModel>,
    val destinations: List<DestinationModel>
)

/** A `@PaneItem` class. [role] is the entry name in the core library's `PaneRole`. */
internal class PaneRootModel(val destination: DestinationModel, val role: String)

/** A `@Destination` class. */
internal class DestinationModel(
    val declaration: IrClass,
    val route: String?,
    val arguments: List<ArgumentModel>
) {
    /** Names in the route's `{placeholders}`, in order of appearance. */
    val placeholders: List<String> =
        PLACEHOLDER.findAll(route.orEmpty()).map { it.groupValues[1] }.toList()

    /** How many of the [placeholders] are in the path. The others are in the query. */
    val pathPlaceholderCount: Int = PLACEHOLDER.findAll(route.orEmpty().substringBefore('?')).count()

    /** The path with anonymous placeholders. Routes with the same value match the same links. */
    val matchedPath: String = route.orEmpty().substringBefore('?').replace(PLACEHOLDER, "{}")

    val isConcrete: Boolean get() = declaration.isInstantiable

    /** The arguments that deep links can set: those in the route, and those with `@Argument`. */
    val linkArguments: List<ArgumentModel>
        get() = placeholders.mapNotNull(::argumentFor).toSet().let { inRoute ->
            arguments.filter { it.isAnnotated || it in inRoute }
        }

    /** Returns the argument that fills [placeholder]. */
    fun argumentFor(placeholder: String): ArgumentModel? = arguments.find { it.key == placeholder }

    private companion object {
        val PLACEHOLDER = Regex("\\{([^}]+)\\}")
    }
}

/** A constructor parameter of a destination or container. [key] is its name in routes. */
internal class ArgumentModel(
    val parameter: IrValueParameter,
    val key: String,
    val isAnnotated: Boolean,
    val isOptional: Boolean
) {
    val parameterName: String get() = parameter.name.asString()
    val hasDefault: Boolean get() = parameter.defaultValue != null
}

/** A `@Transition`. [preset] is the name of a preset, or null if [custom] provides the transition. */
internal class TransitionModel(val destination: IrClass, val preset: String?, val custom: IrClass?)

/** A `@Modal` class. [containerScopeKey] is set if it is a container rather than a destination. */
internal class ModalModel(val declaration: IrClass, val containerScopeKey: String?)
