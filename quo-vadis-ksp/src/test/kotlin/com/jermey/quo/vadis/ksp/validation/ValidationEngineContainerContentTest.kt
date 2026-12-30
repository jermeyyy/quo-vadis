package com.jermey.quo.vadis.ksp.validation

import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.Modifier
import com.jermey.quo.vadis.ksp.models.DestinationInfo
import com.jermey.quo.vadis.ksp.models.StackInfo
import com.jermey.quo.vadis.ksp.models.TabInfo
import com.jermey.quo.vadis.ksp.models.TabItemInfo
import com.jermey.quo.vadis.ksp.models.TabItemType
import com.jermey.quo.vadis.ksp.testutil.FakeKSClassDeclaration
import com.jermey.quo.vadis.ksp.testutil.FakeKSFile
import com.jermey.quo.vadis.ksp.testutil.FakeKSPLogger
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private fun classDeclaration(
    name: String,
    annotation: String,
    kind: ClassKind = ClassKind.OBJECT,
    modifiers: Set<Modifier> = emptySet(),
) = FakeKSClassDeclaration(
    name = name,
    qualifiedName = "com.example.$name",
    packageName = "com.example",
    classKind = kind,
    modifiers = modifiers,
    annotationNames = listOf(annotation),
    containingFile = FakeKSFile(),
)

private fun destination(name: String) = DestinationInfo(
    classDeclaration = classDeclaration(name, "Destination"),
    className = name,
    qualifiedName = "com.example.$name",
    route = "route/$name",
    routeParams = emptyList(),
    isObject = true,
    isDataObject = false,
    isDataClass = false,
    isSealedClass = false,
    constructorParams = emptyList(),
    parentSealedClass = null,
)

/** Tests for the rules of [ValidationEngine] about what `@Stack` and `@Tabs` contain. */
class ValidationEngineContainerContentTest : FunSpec({

    val logger = FakeKSPLogger()

    beforeTest { logger.errors.clear() }

    fun validate(stacks: List<StackInfo> = emptyList(), tabs: List<TabInfo> = emptyList()) =
        ValidationEngine(logger).validate(
            stacks = stacks,
            tabs = tabs,
            panes = emptyList(),
            screens = emptyList(),
            allDestinations = emptyList(),
        )

    fun stack(destinations: List<DestinationInfo>, start: DestinationInfo?) = StackInfo(
        classDeclaration = classDeclaration("Home", "Stack", ClassKind.CLASS, setOf(Modifier.SEALED)),
        name = "home",
        className = "Home",
        packageName = "com.example",
        startDestination = "",
        startDestinationClass = classDeclaration("Settings", "Destination"),
        destinations = destinations,
        resolvedStartDestination = start,
    )

    fun tabs(kind: ClassKind) = TabInfo(
        classDeclaration = classDeclaration("MainTabs", "Tabs"),
        name = "main",
        className = "MainTabs",
        packageName = "com.example",
        tabs = listOf(
            TabItemInfo(
                classDeclaration = classDeclaration("Profile", "Destination", kind),
                tabType = TabItemType.DESTINATION,
                destinationInfo = destination("Profile"),
                stackInfo = null,
                isDefault = true,
            )
        ),
    )

    test("a stack can start with one of its destinations") {
        val start = destination("Settings")

        validate(stacks = listOf(stack(listOf(destination("Feed"), start), start))) shouldBe true

        logger.errors.shouldBeEmpty()
    }

    test("a start destination outside the stack is an error that names it") {
        validate(stacks = listOf(stack(listOf(destination("Feed")), start = null))) shouldBe false

        logger.errors shouldHaveSize 1
        logger.errors.single() shouldContain "Invalid startDestination 'Settings' for @Stack 'home'"
        logger.errors.single() shouldContain "Use one of the available destinations: [Feed]"
    }

    test("a stack without destinations is only reported as empty") {
        validate(stacks = listOf(stack(emptyList(), start = null))) shouldBe false

        logger.errors shouldHaveSize 1
        logger.errors.single() shouldContain "has no destinations"
    }

    test("a tab can be an object that isn't a data object") {
        validate(tabs = listOf(tabs(ClassKind.OBJECT))) shouldBe true

        logger.errors.shouldBeEmpty()
    }

    test("a tab that is a class is an error") {
        validate(tabs = listOf(tabs(ClassKind.CLASS))) shouldBe false

        logger.errors.single() shouldContain "DESTINATION tab 'Profile' must be an object"
    }
})
