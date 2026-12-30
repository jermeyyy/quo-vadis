@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.jermey.quo.vadis.compiler.model

import com.jermey.quo.vadis.compiler.QuoVadisAnnotations
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.hasEqualFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.name.FqName

/** Reads the [NavigationModel] of a module from its annotated classes and functions. */
internal class NavigationModelReader(module: IrModuleFragment) {

    private val classes = mutableListOf<IrClass>()
    private val functions = mutableListOf<IrSimpleFunction>()

    init {
        module.acceptChildrenVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)

            override fun visitClass(declaration: IrClass) {
                classes += declaration
                super.visitClass(declaration)
            }

            override fun visitSimpleFunction(declaration: IrSimpleFunction) {
                functions += declaration
            }
        })
    }

    /** The files with Quo Vadis annotations, which are all files that the model depends on. */
    fun annotatedFiles(): Set<IrFile> = (classes + functions)
        .filter { declaration -> QuoVadisAnnotations.ON_DECLARATIONS.any(declaration::hasAnnotation) }
        .mapTo(mutableSetOf()) { it.file }

    fun read(): NavigationModel {
        val stacks = classes.mapNotNull(::readStack)
        val stacksByContainer = stacks.associateBy { it.container }
        val tabItems = classes.mapNotNull { readTabItem(it, stacksByContainer) }
        return NavigationModel(
            stacks = stacks,
            tabs = readTabs(tabItems),
            tabItems = tabItems,
            panes = classes.mapNotNull(::readPanes),
            destinations = classes.mapNotNull(::readDestination),
            transitions = classes.mapNotNull(::readTransition),
            modals = classes.mapNotNull(::readModal),
            functions = FunctionsModel(
                screens = boundFunctions(FunctionKind.SCREEN, QuoVadisAnnotations.SCREEN, "destination"),
                tabsWrappers = boundFunctions(
                    FunctionKind.TABS_WRAPPER,
                    QuoVadisAnnotations.TABS_CONTAINER,
                    "tabClass"
                ),
                paneWrappers = boundFunctions(
                    FunctionKind.PANE_WRAPPER,
                    QuoVadisAnnotations.PANE_CONTAINER,
                    "paneClass"
                )
            )
        )
    }

    private fun readStack(container: IrClass): StackModel? {
        val stack = container.argumentsOf(QuoVadisAnnotations.STACK) ?: return null
        val declared = destinationsOf(container)
        // Unit stands for the first destination.
        val start = stack.irClass("startDestination")?.takeUnless { it.hasEqualFqName(UNIT) }
            ?: declared.firstOrNull()?.declaration
        val destinations = declared.sortedByDescending { it.declaration == start }
        return StackModel(container, container.scopeKey(stack), start, destinations)
    }

    /** `@TabItem`s can name a parent from another module, so the parents are found through their items as well. */
    private fun readTabs(tabItems: List<TabItemModel>): List<TabsModel> {
        val itemsByParent = tabItems.groupBy { it.parent }
        val containers = classes.filter { it.hasAnnotation(QuoVadisAnnotations.TABS) } + itemsByParent.keys
        return containers.distinct().mapNotNull { container ->
            container.argumentsOf(QuoVadisAnnotations.TABS)?.let { tabs ->
                val items = itemsByParent[container].orEmpty().sortedByDescending { it.isDefault }
                TabsModel(container, container.scopeKey(tabs), items)
            }
        }
    }

    private fun readTabItem(item: IrClass, stacks: Map<IrClass, StackModel>): TabItemModel? {
        val arguments = item.argumentsOf(QuoVadisAnnotations.TAB_ITEM)
        return arguments?.irClass("parent")?.let { parent ->
            TabItemModel(
                item = item,
                parent = parent,
                isDefault = arguments.boolean("isDefault") ?: false,
                isDestination = item.hasAnnotation(QuoVadisAnnotations.DESTINATION),
                stack = stacks[item]
            )
        }
    }

    private fun readPanes(container: IrClass): PanesModel? {
        val pane = container.argumentsOf(QuoVadisAnnotations.PANE) ?: return null
        val destinations = destinationsOf(container)
        return PanesModel(
            container = container,
            scopeKey = container.scopeKey(pane),
            backBehavior = pane.enumEntry("backBehavior") ?: DEFAULT_BACK_BEHAVIOR,
            items = destinations.mapNotNull { destination ->
                destination.declaration.argumentsOf(QuoVadisAnnotations.PANE_ITEM)?.enumEntry("role")
                    ?.let { PaneItemModel(destination, PANE_ROLES.getValue(it)) }
            },
            destinations = destinations
        )
    }

    private fun readDestination(declaration: IrClass): DestinationModel? {
        val destination = declaration.argumentsOf(QuoVadisAnnotations.DESTINATION) ?: return null
        return DestinationModel(
            declaration = declaration,
            route = destination.string("route")?.takeIf { it.isNotBlank() },
            arguments = declaration.readArguments()
        )
    }

    private fun readTransition(destination: IrClass): TransitionModel? {
        val transition = destination.argumentsOf(QuoVadisAnnotations.TRANSITION) ?: return null
        val type = transition.enumEntry("type") ?: DEFAULT_TRANSITION
        return if (type == CUSTOM_TRANSITION) {
            TransitionModel(destination, preset = null, custom = transition.irClass("customTransition"))
        } else {
            TransitionModel(destination, preset = type, custom = null)
        }
    }

    private fun readModal(declaration: IrClass): ModalModel? {
        if (!declaration.hasAnnotation(QuoVadisAnnotations.MODAL)) return null
        val container = CONTAINERS.firstNotNullOfOrNull(declaration::argumentsOf)
            .takeUnless { declaration.hasAnnotation(QuoVadisAnnotations.DESTINATION) }
        return ModalModel(declaration, container?.let(declaration::scopeKey))
    }

    /** For wrappers, a companion object stands for its container, as in `@TabsContainer(MainTabs.Companion::class)`. */
    private fun boundFunctions(kind: FunctionKind, annotation: FqName, argument: String): List<BoundFunction> =
        functions.mapNotNull { function ->
            function.argumentsOf(annotation)?.irClass(argument)?.let { target ->
                val standsForContainer = target.isCompanion && kind != FunctionKind.SCREEN
                BoundFunction(function, if (standsForContainer) target.parentAsClass else target, kind)
            }
        }

    /** The direct subclasses of a container. Containers are sealed, so all of them are in this module. */
    private fun destinationsOf(container: IrClass): List<DestinationModel> = classes
        .filter { candidate -> candidate.superTypes.any { it.classOrNull == container.symbol } }
        .mapNotNull(::readDestination)

    private companion object {
        val UNIT = FqName("kotlin.Unit")
        const val DEFAULT_BACK_BEHAVIOR = "PopUntilScaffoldValueChange"
        const val DEFAULT_TRANSITION = "SlideHorizontal"
        const val CUSTOM_TRANSITION = "Custom"

        /** Annotation roles to the core library's roles. */
        val PANE_ROLES = mapOf("PRIMARY" to "Primary", "SECONDARY" to "Supporting", "EXTRA" to "Extra")
        val CONTAINERS = listOf(QuoVadisAnnotations.TABS, QuoVadisAnnotations.STACK, QuoVadisAnnotations.PANE)
    }
}

private fun IrClass.scopeKey(container: AnnotationArguments): String =
    container.string("name")?.takeIf { it.isNotEmpty() } ?: name.asString()

/** The constructor parameters of a destination or container. */
internal fun IrClass.readArguments(): List<ArgumentModel> = primaryConstructor?.parameters.orEmpty().map { parameter ->
    val argument = parameter.argumentsOf(QuoVadisAnnotations.ARGUMENT)
    ArgumentModel(
        parameter = parameter,
        key = argument?.string("key")?.takeIf { it.isNotEmpty() } ?: parameter.name.asString(),
        isAnnotated = argument != null,
        isOptional = argument?.boolean("optional") ?: false
    )
}
