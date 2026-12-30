package com.jermey.quo.vadis.ksp.validation

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.FileLocation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSNode
import com.google.devtools.ksp.symbol.Modifier
import com.jermey.quo.vadis.ksp.models.DestinationInfo
import com.jermey.quo.vadis.ksp.models.PaneInfo
import com.jermey.quo.vadis.ksp.models.PaneRole
import com.jermey.quo.vadis.ksp.models.ScreenInfo
import com.jermey.quo.vadis.ksp.models.StackInfo
import com.jermey.quo.vadis.ksp.models.TabInfo
import com.jermey.quo.vadis.ksp.models.TabItemType

/**
 * Comprehensive validation engine for Quo Vadis navigation annotations.
 *
 * This engine performs validation of all navigation annotations and their relationships,
 * providing clear error messages with source locations and fix suggestions to help developers
 * quickly identify and resolve configuration issues at compile time.
 *
 * ## Error Message Format
 *
 * All validation messages follow a consistent inline format:
 * ```
 * {Description} in file '{fileName}' (line {lineNumber}). Fix: {Suggestion}
 * ```
 *
 * ## Validation Categories
 *
 * The engine validates across four main categories:
 *
 * ### 1. Structural Validations
 * - Invalid start destination references
 * - Invalid initial tab references
 * - Empty containers (no destinations)
 * - Pane containers without a primary pane
 * - Pane containers with several objects for one role
 *
 * ### 2. Route Validations
 * - Route parameter mismatches (route param without constructor param)
 * - Constructor params not in route pattern
 * - Duplicate routes across destinations
 *
 * ### 3. Reference Validations
 * - Invalid root graph references (@TabItem/@PaneItem referencing non-@Stack class)
 * - Missing screen bindings
 * - Duplicate screen bindings for same destination
 *
 * ### 4. Type Validations
 * - Non-sealed class containers
 *
 * ## Usage
 *
 * ```kotlin
 * val validationEngine = ValidationEngine(logger)
 * val isValid = validationEngine.validate(stacks, tabs, panes, screens, allDestinations, resolver)
 * if (!isValid) {
 *     // Stop processing - errors have been reported via logger
 *     return emptyList()
 * }
 * ```
 *
 * @param logger KSP logger for reporting errors and warnings with source locations
 * @param apiModule When true, relaxes validation for API-only modules (e.g., skips missing @Screen binding checks)
 */
class ValidationEngine(
    private val logger: KSPLogger,
    private val apiModule: Boolean = false
) {

    private var hasErrors = false

    /**
     * Validates all extracted annotation metadata and reports issues.
     *
     * Performs comprehensive validation across all annotation types and their relationships.
     * Errors are reported directly via the KSPLogger with source locations, allowing the IDE
     * to display them at the correct positions.
     *
     * The validation is performed in this order:
     * 1. Structural validations (container relationships)
     * 2. Route validations (route patterns and parameters)
     * 3. Reference validations (cross-references between annotations)
     * 4. Type validations (class modifiers and types)
     *
     * @param stacks List of all extracted @Stack annotations with their metadata
     * @param tabs List of all extracted @Tab annotations with their metadata
     * @param panes List of all extracted @Pane annotations with their metadata
     * @param screens List of all extracted @Screen annotations with their metadata
     * @param allDestinations List of all @Destination classes found in the codebase
     * @return `true` if validation passed with no errors, `false` if any errors were found.
     *         Note that warnings do not cause validation to fail.
     */
    fun validate(
        stacks: List<StackInfo>,
        tabs: List<TabInfo>,
        panes: List<PaneInfo>,
        screens: List<ScreenInfo>,
        allDestinations: List<DestinationInfo>
    ): Boolean {
        hasErrors = false

        // Structural validations
        validateContainerStartDestinations(stacks)
        validateEmptyContainers(stacks, tabs, panes)
        validatePrimaryPane(panes)
        validatePaneRoots(panes)
        validateDefaultTab(tabs)

        // Route validations
        validateRouteParameters(allDestinations)
        validateTabItemInheritedRouteParams(tabs, allDestinations)
        validateDuplicateRoutes(allDestinations)

        // Argument validations
        validateArgumentAnnotations(allDestinations)

        // Reference validations
        validateScreenBindings(screens, allDestinations)

        // Type validations
        validateContainerTypes(stacks, tabs, panes)

        // Data class @Tabs validations
        validateTabsDataClassArguments(tabs)

        // Mixed tab type validations
        validateTabItemAnnotations(tabs)
        validateDestinationTabs(tabs)
        val hasCycles = validateCircularTabNesting(tabs)
        if (!hasCycles) {
            validateTabNestingDepth(tabs)
        }

        return !hasErrors
    }

    // =========================================================================
    // Structural Validations
    // =========================================================================

    /**
     * Validates that @Stack(startDestination) references an existing destination.
     */
    private fun validateContainerStartDestinations(stacks: List<StackInfo>) {
        stacks.forEach { stack ->
            // Stacks without destinations are reported by validateEmptyContainers
            if (stack.resolvedStartDestination == null && stack.destinations.isNotEmpty()) {
                val start = stack.startDestinationClass?.simpleName?.asString() ?: stack.startDestination
                val availableDestinations = stack.destinations.map { it.className }
                reportError(
                    stack.classDeclaration,
                    "Invalid startDestination '$start' for @Stack '${stack.name}'",
                    "Use one of the available destinations: $availableDestinations"
                )
            }
        }
    }

    /**
     * Validates that @Stack, @Tabs, and @Pane containers have at least one destination.
     */
    private fun validateEmptyContainers(
        stacks: List<StackInfo>,
        tabs: List<TabInfo>,
        panes: List<PaneInfo>
    ) {
        stacks.filter { it.destinations.isEmpty() }.forEach { stack ->
            reportError(
                stack.classDeclaration,
                "@Stack '${stack.className}' has no destinations",
                "Add at least one @Destination annotated subclass inside this sealed class"
            )
        }

        tabs.filter { it.tabs.isEmpty() }.forEach { tab ->
            val isPubliclyVisible = !tab.classDeclaration.modifiers.any {
                it == Modifier.INTERNAL || it == Modifier.PRIVATE
            }
            val message = if (isPubliclyVisible) {
                "@Tabs container '${tab.className}' has no @TabItem entries" +
                        " (this is expected if @TabItem children are in downstream modules)"
            } else {
                "@Tabs container '${tab.className}' has no @TabItem entries"
            }
            reportWarning(
                tab.classDeclaration,
                message,
                "Add at least one class annotated with @TabItem(parent = ${tab.className}::class)"
            )
        }

        panes.filter { it.panes.isEmpty() }.forEach { pane ->
            reportError(
                pane.classDeclaration,
                "@Pane container '${pane.className}' has no @PaneItem entries",
                "Add at least one class annotated with @PaneItem targeting this @Pane"
            )
        }
    }

    /**
     * Validates that each `@Pane` container has a primary pane, because `PaneNode` can't be created without one.
     * Containers without any pane are reported by [validateEmptyContainers].
     */
    private fun validatePrimaryPane(panes: List<PaneInfo>) {
        panes.filter { pane -> pane.panes.isNotEmpty() && pane.panes.none { it.role == PaneRole.PRIMARY } }
            .forEach { pane ->
                reportError(
                    pane.classDeclaration,
                    "@Pane '${pane.className}' has no primary pane",
                    "Add @PaneItem(role = PaneRole.PRIMARY) to one of its destinations"
                )
            }
    }

    /**
     * Validates that each `@Pane` container has at most one object for each role, because an object is the root of its
     * pane. Classes can share a role: they only open in that pane.
     */
    private fun validatePaneRoots(panes: List<PaneInfo>) {
        panes.forEach { pane ->
            val objectsByRole = pane.panes.filter { it.destination.isObject }.groupBy { it.role }
            objectsByRole.values.filter { it.size > 1 }.forEach { objects ->
                reportError(
                    pane.classDeclaration,
                    "@Pane '${pane.className}' has several objects for one role: " +
                        objects.joinToString { it.destination.className },
                    "Keep @PaneItem on one of them, because a pane can start with only one object"
                )
            }
        }
    }

    /**
     * Validates that each `@Tabs` container has at most one `@TabItem` with `isDefault = true`.
     *
     * For non-cross-module tabs, emits a warning if no default is set.
     * For cross-module tabs, the zero-default warning is skipped (partial visibility).
     */
    private fun validateDefaultTab(tabs: List<TabInfo>) {
        tabs.forEach { tab ->
            val defaultCount = tab.tabs.count { it.isDefault }
            if (defaultCount > 1) {
                reportError(
                    tab.classDeclaration,
                    "Multiple @TabItem entries marked as isDefault in @Tabs '${tab.className}' (name='${tab.name}'). " +
                        "Only one tab can be the default.",
                    "Remove isDefault = true from all but one @TabItem"
                )
            }
            if (defaultCount == 0 && !tab.isCrossModule && tab.tabs.isNotEmpty()) {
                reportWarning(
                    tab.classDeclaration,
                    "No @TabItem marked as isDefault in @Tabs '${tab.className}' (name='${tab.name}'). " +
                        "The first discovered tab will be used as default.",
                    "Consider marking one tab with " +
                        "@TabItem(parent = ${tab.className}::class, isDefault = true)"
                )
            }
        }
    }

    // =========================================================================
    // Route Validations
    // =========================================================================

    /**
     * Validates that route parameters have matching constructor parameters.
     * Parameters are matched by their @Argument key, or by their name without one.
     * Only @Argument-annotated params that need a value but aren't in the route are errors: a deep link could never
     * provide them. Params with a default value or a nullable type can still be set by a query parameter.
     * Regular constructor params without @Argument can be passed programmatically.
     */
    private fun validateRouteParameters(destinations: List<DestinationInfo>) {
        destinations.forEach { destination ->
            if (destination.route != null) {
                val constructorParamNames = destination.constructorParams.map { it.routeKey }.toSet()

                // Check route params have matching constructor params
                destination.routeParams.forEach { routeParam ->
                    if (routeParam !in constructorParamNames) {
                        reportWarning(
                            destination.classDeclaration,
                            "Route param '{$routeParam}' in @Destination on ${destination.className} " +
                                    "has no matching constructor parameter. This is acceptable for child " +
                                    "destinations inheriting route params from a parent container (e.g., @Tabs). " +
                                    "The route template will be preserved in generated code for deep link matching.",
                            "Add a constructor parameter named '$routeParam' if this destination should own " +
                                    "this parameter, or ignore this warning if the parameter is inherited from " +
                                    "a parent container"
                        )
                    }
                }

                if (destination.isInstantiable) validateArgumentsInRoute(destination)
            }
        }
    }

    private fun validateArgumentsInRoute(destination: DestinationInfo) {
        destination.constructorParams
            .filter { it.isArgument && !it.hasDefault && !it.type.isMarkedNullable }
            .filter { it.routeKey !in destination.routeParams }
            .forEach { param ->
                val key = param.routeKey
                val subject = if (key == param.name) "param '$key'" else "key '$key' on '${param.name}'"
                reportError(
                    destination.classDeclaration,
                    "@Argument $subject in ${destination.className} is not in route pattern '${destination.route}'",
                    "Add '{$key}' to the route pattern, give the parameter a default value, " +
                        "or remove @Argument annotation"
                )
            }
    }

    /**
     * Validates that route parameters in DESTINATION-type tab items are either owned by the child
     * (present in its constructor) or inherited from the parent @Tabs container's route.
     *
     * Warns when a route parameter appears in a child destination's route but is neither
     * a child constructor parameter nor present in the parent @Tabs @Destination route pattern.
     */
    private fun validateTabItemInheritedRouteParams(
        tabs: List<TabInfo>,
        allDestinations: List<DestinationInfo>
    ) {
        tabs.forEach { tab ->
            val parentQualifiedName = tab.classDeclaration.qualifiedName?.asString() ?: return@forEach
            val parentDestination = allDestinations.find { it.qualifiedName == parentQualifiedName }
            if (parentDestination == null || parentDestination.route == null) return@forEach

            val parentRouteParams = parentDestination.routeParams.toSet()

            tab.tabs.filter { it.tabType == TabItemType.DESTINATION }.forEach { tabItem ->
                val tabItemDestination = tabItem.destinationInfo ?: return@forEach
                val constructorParamNames = tabItemDestination.constructorParams.map { it.routeKey }.toSet()

                tabItemDestination.routeParams.forEach { routeParam ->
                    if (routeParam in constructorParamNames) return@forEach
                    if (routeParam !in parentRouteParams) {
                        reportWarning(
                            tabItemDestination.classDeclaration,
                            "Route param '{$routeParam}' in @Destination on ${tabItemDestination.className} " +
                                    "is not defined in parent @Tabs container ${tab.className}'s " +
                                    "route '${parentDestination.route}' nor in child constructor",
                            "Ensure the route parameter appears in the parent @Tabs @Destination route pattern, " +
                                    "add it as a constructor parameter, or remove it from this route"
                        )
                    }
                }
            }
        }
    }

    /**
     * Validates that no two destinations have the same route pattern.
     */
    private fun validateDuplicateRoutes(destinations: List<DestinationInfo>) {
        val routeToDestinations = destinations
            .filter { it.route != null }
            .groupBy { it.route }

        routeToDestinations.filter { it.value.size > 1 }.forEach { (route, dests) ->
            val destNames = dests.map { it.className }
            dests.forEach { dest ->
                val otherDests = destNames.filter { it != dest.className }
                reportError(
                    dest.classDeclaration,
                    "Duplicate route '$route' - also used by: ${otherDests.joinToString(", ")}",
                    "Use a unique route pattern for this destination"
                )
            }
        }
    }

    // =========================================================================
    // Argument Validations
    // =========================================================================

    /**
     * Validates @Argument annotation usage on constructor parameters.
     *
     * Checks:
     * - Optional argument must have a default value
     * - Path parameters cannot be marked as optional
     * - No duplicate argument keys within a destination
     */
    private fun validateArgumentAnnotations(destinations: List<DestinationInfo>) {
        destinations.forEach { destination ->
            val argumentParams = destination.constructorParams.filter { it.isArgument }
            val pathParams = extractPathParams(destination.route)
            val seenKeys = mutableSetOf<String>()

            argumentParams.forEach { param ->
                val key = param.argumentKey

                // Check for duplicate keys
                if (key in seenKeys) {
                    reportError(
                        destination.classDeclaration,
                        "Duplicate argument key '$key' in ${destination.className}",
                        "Use unique keys for each @Argument parameter"
                    )
                }
                seenKeys.add(key)

                // Optional argument must have default value
                if (param.isOptionalArgument && !param.hasDefault) {
                    reportError(
                        destination.classDeclaration,
                        "@Argument(optional = true) on '${param.name}' in ${destination.className} " +
                                "requires a default value",
                        "Add a default value: ${param.name}: ${param.type} = defaultValue"
                    )
                }

                // Path parameter cannot be optional
                if (param.isOptionalArgument && key in pathParams) {
                    reportError(
                        destination.classDeclaration,
                        "Path parameter '{$key}' in ${destination.className} cannot be optional",
                        "Move this parameter to query parameters (after '?') or remove @Argument(optional = true)"
                    )
                }
            }
        }
    }

    /**
     * Extract path parameters (not query parameters) from a route pattern.
     *
     * Path parameters are those in the URL path, not after the '?' query separator.
     * Example: "user/{userId}/post/{postId}?tab={tab}" → ["userId", "postId"]
     *
     * @param route The route pattern string or null
     * @return Set of path parameter names
     */
    private fun extractPathParams(route: String?): Set<String> {
        if (route == null) return emptySet()
        val pathPart = route.substringBefore('?')
        val regex = Regex("\\{([^}]+)\\}")
        return regex.findAll(pathPart).map { it.groupValues[1] }.toSet()
    }

    /**
     * Validates screen bindings:
     * - @Screen must reference a valid @Destination class
     * - Each destination should have at most one @Screen (error if duplicates)
     * - Error if destination has no @Screen (destinations must be rendered). Containers and abstract classes don't
     *   need one
     */
    private fun validateScreenBindings(
        screens: List<ScreenInfo>,
        destinations: List<DestinationInfo>
    ) {
        val destinationQualifiedNames = destinations.map { it.qualifiedName }.toSet()
        val screenDestinations = mutableMapOf<String, MutableList<ScreenInfo>>()

        // Check each @Screen references a valid destination
        screens.forEach { screen ->
            val destName = screen.destinationClass.qualifiedName?.asString() ?: return@forEach

            if (destName !in destinationQualifiedNames) {
                // Cross-module: @Screen references a destination from a compiled dependency.
                // Classes without a containingFile come from compiled .class files (other modules).
                // We skip validation for these because @Destination has SOURCE retention and
                // is not preserved in compiled bytecode, making annotation checks unreliable.
                val isCrossModuleDestination = screen.destinationClass.containingFile == null

                if (!isCrossModuleDestination) {
                    reportError(
                        screen.functionDeclaration,
                        "@Screen(${screen.destinationClass.simpleName.asString()}::class) " +
                                "references a class without @Destination",
                        "Add @Destination annotation to ${screen.destinationClass.simpleName.asString()} " +
                                "or reference a valid destination"
                    )
                }
            }

            screenDestinations.getOrPut(destName) { mutableListOf() }.add(screen)
        }

        // Check for duplicate screen bindings
        screenDestinations.filter { it.value.size > 1 }.forEach { (_, screenList) ->
            val screenNames = screenList.map { it.functionName }
            screenList.forEach { screen ->
                reportError(
                    screen.functionDeclaration,
                    "Multiple @Screen bindings for ${screen.destinationClass.simpleName.asString()}: " +
                            screenNames.joinToString(", "),
                    "Keep only one @Screen function for this destination"
                )
            }
        }

        // Error: destinations must have screens (skip cross-module and API-only module destinations)
        val boundDestinations = screenDestinations.keys
        destinations.filter { it.isInstantiable && !it.isContainer }.forEach { destination ->
            if (destination.qualifiedName !in boundDestinations && !destination.isCrossModule && !apiModule) {
                reportError(
                    destination.classDeclaration,
                    "Missing @Screen binding for '${destination.className}'",
                    "Add a @Composable function annotated with @Screen(${destination.className}::class)"
                )
            }
        }
    }

    // =========================================================================
    // Type Validations
    // =========================================================================

    /**
     * Validates container class types.
     *
     * - @Stack must be a sealed class
     * - @Tabs can be any class type (object, class, sealed class, interface) implementing NavDestination
     * - @Pane must be a sealed class
     */
    private fun validateContainerTypes(
        stacks: List<StackInfo>,
        tabs: List<TabInfo>,
        panes: List<PaneInfo>
    ) {
        stacks.forEach { stack ->
            if (!stack.classDeclaration.isSealed()) {
                reportError(
                    stack.classDeclaration,
                    "@Stack '${stack.className}' must be a sealed class",
                    "Change 'class ${stack.className}' to 'sealed class ${stack.className}'"
                )
            }
        }

        // @Tabs does not require sealed class — any class type is valid

        panes.forEach { pane ->
            if (!pane.classDeclaration.isSealed()) {
                reportError(
                    pane.classDeclaration,
                    "@Pane '${pane.className}' must be a sealed class",
                    "Change 'class ${pane.className}' to 'sealed class ${pane.className}'"
                )
            }
        }
    }

    // =========================================================================
    // Mixed Tab Type Validations
    // =========================================================================

    /**
     * Validates that each @TabItem has valid annotation combinations.
     *
     * A @TabItem must have exactly one of:
     * - @Stack (for nested navigation with STACK type)
     * - @Destination (for single screen with DESTINATION type)
     * - @Tabs (for nested tab containers with TABS type)
     *
     * Having incompatible combinations is an error.
     */
    private fun validateTabItemAnnotations(tabs: List<TabInfo>) {
        // Annotation conflict/missing detection is handled in TabExtractor.detectTabItemType().
        // A TabItemInfo that reaches the validator always has a valid tabType,
        // so no annotation re-checking is needed here.
    }

    /**
     * Validates that DESTINATION tabs are objects with valid destinations.
     *
     * For tabs with [TabItemType.DESTINATION], the tab class must:
     * - Be an object
     * - Be annotated with @Destination
     * - Have a route (warning if missing, for deep linking support)
     */
    private fun validateDestinationTabs(tabs: List<TabInfo>) {
        tabs.forEach { tab ->
            tab.tabs.filter { it.tabType == TabItemType.DESTINATION }.forEach { tabItem ->
                val classDecl = tabItem.classDeclaration

                if (classDecl.classKind != ClassKind.OBJECT) {
                    reportError(
                        classDecl,
                        "DESTINATION tab '${classDecl.simpleName.asString()}' must be an object",
                        "Change to 'data object ${classDecl.simpleName.asString()}'"
                    )
                }

                // Must have @Destination with route
                val destInfo = tabItem.destinationInfo
                if (destInfo == null) {
                    reportError(
                        classDecl,
                        "DESTINATION tab '${classDecl.simpleName.asString()}' is missing @Destination",
                        "Add @Destination annotation with a route"
                    )
                } else if (destInfo.route.isNullOrEmpty()) {
                    // Keep as warning since it still works without route
                    reportWarning(
                        classDecl,
                        "@Destination on DESTINATION tab '${classDecl.simpleName.asString()}' has no route",
                        "Add a route parameter for deep linking support"
                    )
                }
            }
        }
    }

    /**
     * Detects circular nesting in tab containers.
     *
     * Builds a directed graph from @TabItem entries with type TABS pointing to other
     * @Tabs containers, then checks for cycles using DFS traversal.
     *
     * @return `true` if any cycles were detected, `false` otherwise.
     */
    private fun validateCircularTabNesting(tabs: List<TabInfo>): Boolean {
        // Build adjacency: tabQualifiedName -> list of referenced @Tabs qualified names
        val tabsByQualifiedName = tabs.associateBy {
            it.classDeclaration.qualifiedName?.asString() ?: it.className
        }
        val adjacency = mutableMapOf<String, List<String>>()

        tabs.forEach { tab ->
            val tabName = tab.classDeclaration.qualifiedName?.asString() ?: tab.className
            val referencedTabs = tab.tabs
                .filter { it.tabType == TabItemType.TABS }
                .mapNotNull { tabItem ->
                    val itemName = tabItem.classDeclaration.qualifiedName?.asString()
                    if (itemName != null && tabsByQualifiedName.containsKey(itemName)) itemName else null
                }
            adjacency[tabName] = referencedTabs
        }

        // DFS cycle detection
        val visited = mutableSetOf<String>()
        val inStack = mutableSetOf<String>()
        val path = mutableListOf<String>()
        var foundCycle = false

        fun dfs(node: String): Boolean {
            if (node in inStack) {
                val cycleStart = path.indexOf(node)
                val cyclePath = path.subList(cycleStart, path.size) + node
                val cycleStr = cyclePath.joinToString(" -> ") { it.substringAfterLast('.') }
                val tabInfo = tabsByQualifiedName[node]
                if (tabInfo != null) {
                    reportError(
                        tabInfo.classDeclaration,
                        "Circular tab nesting detected: $cycleStr",
                        "Tab containers cannot reference each other cyclically"
                    )
                }
                return true
            }
            if (node in visited) return false

            visited.add(node)
            inStack.add(node)
            path.add(node)

            val hasCycle = adjacency[node]?.any { neighbor -> dfs(neighbor) } == true
            if (hasCycle) foundCycle = true
            inStack.remove(node)
            path.removeAt(path.lastIndex)
            return hasCycle
        }

        adjacency.keys.forEach { node ->
            if (node !in visited) {
                dfs(node)
            }
        }

        return foundCycle
    }

    /**
     * Warns when tab nesting depth exceeds 3 levels.
     *
     * Computes the maximum nesting depth for each @Tabs container by traversing
     * TABS-type items that point to other @Tabs containers.
     *
     * Must only be called after [validateCircularTabNesting] confirms no cycles exist,
     * so the recursive depth computation is guaranteed to terminate and produce correct results.
     */
    private fun validateTabNestingDepth(tabs: List<TabInfo>) {
        val tabsByQualifiedName = tabs.associateBy {
            it.classDeclaration.qualifiedName?.asString() ?: it.className
        }
        val depthCache = mutableMapOf<String, Int>()

        fun computeDepth(tabName: String): Int {
            depthCache[tabName]?.let { return it }
            val tab = tabsByQualifiedName[tabName] ?: return 1

            val maxChildDepth = tab.tabs
                .filter { it.tabType == TabItemType.TABS }
                .maxOfOrNull { tabItem ->
                    val itemName = tabItem.classDeclaration.qualifiedName?.asString()
                    if (itemName != null && tabsByQualifiedName.containsKey(itemName)) {
                        computeDepth(itemName)
                    } else {
                        0
                    }
                } ?: 0

            val depth = 1 + maxChildDepth
            depthCache[tabName] = depth
            return depth
        }

        tabsByQualifiedName.forEach { (name, tab) ->
            val depth = computeDepth(name)
            @Suppress("MagicNumber")
            if (depth > 3) {
                reportWarning(
                    tab.classDeclaration,
                    "Tab nesting depth exceeds 3 levels at '${tab.className}'",
                    "Deep nesting may cause usability issues"
                )
            }
        }
    }

    // =========================================================================
    // Data Class Tabs Validations
    // =========================================================================

    /**
     * Validates @Argument annotation usage on @Tabs data class constructor parameters.
     *
     * Checks:
     * - Data class @Tabs with no constructor params → warning (use object instead)
     * - Data class @Tabs where some params have @Argument and some don't → error
     * - Data class @Tabs where no params have @Argument → error
     */
    private fun validateTabsDataClassArguments(tabs: List<TabInfo>) {
        tabs.filter { it.isDataClass && !it.isCrossModule }.forEach { tab ->
            val params = tab.constructorParams

            // Defensive: Kotlin compiler rejects data classes with no constructor
            // parameters, so this branch is unreachable from real source code.
            // Kept for safety against synthetic/test inputs.
            if (params.isEmpty()) {
                reportWarning(
                    tab.classDeclaration,
                    "@Tabs data class '${tab.className}' has no constructor parameters",
                    "Use 'object ${tab.className}' instead of an empty data class"
                )
                return@forEach
            }

            val annotatedParams = params.filter { it.isArgument }
            val unannotatedParams = params.filter { !it.isArgument }

            if (annotatedParams.isEmpty()) {
                reportError(
                    tab.classDeclaration,
                    "@Tabs data class '${tab.className}' has constructor parameters " +
                            "without @Argument annotations",
                    "Add @Argument to all constructor parameters or use 'object' instead"
                )
            } else if (unannotatedParams.isNotEmpty()) {
                val names = unannotatedParams.joinToString(", ") { "'${it.name}'" }
                reportError(
                    tab.classDeclaration,
                    "@Tabs data class '${tab.className}' has constructor parameters " +
                            "$names missing @Argument annotation",
                    "All constructor parameters of a @Tabs data class must have @Argument"
                )
            }

            // Validate argument constraints (duplicate keys, optional-without-default)
            val seenKeys = mutableSetOf<String>()
            annotatedParams.forEach { param ->
                val key = param.argumentKey

                if (key in seenKeys) {
                    reportError(
                        tab.classDeclaration,
                        "Duplicate argument key '$key' in ${tab.className}",
                        "Use unique keys for each @Argument parameter"
                    )
                }
                seenKeys.add(key)

                if (param.isOptionalArgument && !param.hasDefault) {
                    reportError(
                        tab.classDeclaration,
                        "@Argument(optional = true) on '${param.name}' in ${tab.className} " +
                                "requires a default value",
                        "Add a default value: ${param.name}: ${param.type} = defaultValue"
                    )
                }
            }
        }
    }

    // =========================================================================
    // Helper Functions
    // =========================================================================

    /** Whether the destination is also a container, which shows the screens of its content. */
    private val DestinationInfo.isContainer: Boolean
        get() = classDeclaration.annotations.any { it.shortName.asString() in CONTAINER_ANNOTATIONS }

    /**
     * Checks if a class declaration has the SEALED modifier.
     */
    private fun KSClassDeclaration.isSealed(): Boolean =
        modifiers.contains(Modifier.SEALED)

    // =========================================================================
    // Error Reporting
    // =========================================================================

    /**
     * Formats a validation message with file location and fix suggestion.
     * Format: "{Description} in file '{fileName}' (line {lineNumber}). Fix: {Suggestion}"
     */
    private fun formatMessage(description: String, fix: String, node: KSNode): String {
        val location = node.location as? FileLocation
        val fileName = location?.filePath?.substringAfterLast('/') ?: "unknown"
        val lineNumber = location?.lineNumber ?: 0
        return if (lineNumber > 0) {
            "$description in file '$fileName' (line $lineNumber). Fix: $fix"
        } else {
            "$description in file '$fileName'. Fix: $fix"
        }
    }

    private fun reportError(node: KSNode, description: String, fix: String) {
        hasErrors = true
        logger.error(formatMessage(description, fix, node), node)
    }

    private fun reportWarning(node: KSNode, description: String, fix: String) {
        logger.warn(formatMessage(description, fix, node), node)
    }

    private companion object {
        val CONTAINER_ANNOTATIONS = setOf("Stack", "Tabs", "Pane")
    }
}
