package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.ScopeKey
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.TabNode
import com.jermey.quo.vadis.core.navigation.pane.PaneBackBehavior
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import com.tschuchort.compiletesting.JvmCompilationResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.reflect.KClass

private const val IMPORTS = """
package app

import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
"""

@Suppress("UNCHECKED_CAST")
private fun JvmCompilationResult.destinationClass(name: String) =
    classLoader.loadClass("app.$name").kotlin as KClass<out NavDestination>

private fun JvmCompilationResult.destination(name: String) = objectInstance("app.$name") as NavDestination

private fun JvmCompilationResult.build(name: String): NavNode? =
    navigationConfig.buildNavNode(destinationClass(name), null, null)

private fun StackNode.destinations() = children.map { (it as ScreenNode).destination }

@OptIn(InternalQuoVadisApi::class)
class ContainersTest : FunSpec({

    test("a stack starts with its start destination") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Stack(name = "home", startDestination = Home.Feed::class)
            sealed class Home : NavDestination {
                @Destination data class Article(@Argument val id: String) : Home()
                @Destination data object Feed : Home()
            }
            """
        )

        val stack = result.build("Home").shouldBeInstanceOf<StackNode>()
        stack.destinations() shouldContainExactly listOf(result.destination("Home\$Feed"))
        stack.scopeKey shouldBe ScopeKey("home")
        val scopes = result.navigationConfig.scopeRegistry
        scopes.getScopeKey(result.destination("Home\$Feed")) shouldBe ScopeKey("home")
        result.navigationConfig.roots shouldContainExactlyInAnyOrder setOf(result.destinationClass("Home"))
    }

    test("Unit as the start destination stands for the first destination") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Stack(name = "a", startDestination = Unit::class) sealed class A : NavDestination {
                @Destination data object Two : A()
                @Destination data object One : A()
            }
            """
        )

        result.build("A").shouldBeInstanceOf<StackNode>().destinations() shouldContainExactly
            listOf(result.destination("A\$Two"))
    }

    test("a stack whose start destination has arguments starts empty") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Stack(name = "home", startDestination = Home.Article::class)
            sealed interface Home : NavDestination {
                @Destination data object Feed : Home
                @Destination data class Article(@Argument val id: String) : Home
            }
            """
        )

        result.build("Home").shouldBeInstanceOf<StackNode>().children.shouldBeEmpty()
    }

    test("tabs hold screens, stacks and nested tabs, with the default tab first") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Tabs(name = "main") object MainTabs : NavDestination

            @TabItem(parent = MainTabs::class)
            @Destination(route = "settings")
            data object Settings : NavDestination
            """,
            """
            $IMPORTS
            @TabItem(parent = MainTabs::class, isDefault = true)
            @Stack(name = "home", startDestination = Home.Feed::class)
            sealed class Home : NavDestination {
                @Destination data object Feed : Home()
            }

            @TabItem(parent = MainTabs::class)
            @Tabs(name = "inner")
            object InnerTabs : NavDestination

            @TabItem(parent = InnerTabs::class) @Destination data object Inner : NavDestination
            """
        )

        val tabs = result.build("MainTabs").shouldBeInstanceOf<TabNode>()
        tabs.activeStackIndex shouldBe 0
        tabs.stacks.size shouldBe 3
        tabs.wrapperKey shouldBe "app.MainTabs"
        tabs.stacks.first().destinations() shouldContainExactly listOf(result.destination("Home\$Feed"))
        tabs.stacks.flatMap { it.children }.filterIsInstance<TabNode>().single().wrapperKey shouldBe "app.InnerTabs"

        val scopes = result.navigationConfig.scopeRegistry
        scopes.isInScope(ScopeKey("main"), result.destination("Settings")) shouldBe true
        scopes.isInScope(ScopeKey("main"), result.destination("Home\$Feed")) shouldBe true
        result.navigationConfig.roots shouldContainExactlyInAnyOrder
            setOf(result.destinationClass("MainTabs"), result.destinationClass("InnerTabs"))
    }

    test("panes have roots, roles and the declared back behavior") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Pane(name = "mail", backBehavior = PaneBackBehavior.PopUntilContentChange)
            sealed class Mail : NavDestination {
                @PaneItem(role = PaneRole.PRIMARY) @Destination data object Inbox : Mail()
                @PaneItem(role = PaneRole.SECONDARY) @Destination data object Empty : Mail()
                @Destination data object Other : Mail()
            }
            """
        )

        val panes = result.build("Mail").shouldBeInstanceOf<PaneNode>()
        panes.backBehavior shouldBe PaneBackBehavior.PopUntilContentChange
        panes.paneConfigurations.keys shouldBe setOf(PaneRole.Primary, PaneRole.Supporting)

        val roles = result.navigationConfig.paneRoleRegistry
        roles.getPaneRole(ScopeKey("mail"), result.destination("Mail\$Empty")) shouldBe PaneRole.Supporting
        roles.getPaneRole(ScopeKey("mail"), result.destination("Mail\$Other")).shouldBeNull()
        val scopes = result.navigationConfig.scopeRegistry
        scopes.isInScope(ScopeKey("mail"), result.destination("Mail\$Other")) shouldBe true
    }

    test("an object is the root of its pane if classes have the same role") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Pane(name = "mail")
            sealed class Mail : NavDestination {
                @PaneItem(role = PaneRole.PRIMARY) @Destination data object Inbox : Mail()
                @PaneItem(role = PaneRole.SECONDARY) @Destination data class Email(val id: String) : Mail()
                @PaneItem(role = PaneRole.SECONDARY) @Destination data object Empty : Mail()
                @PaneItem(role = PaneRole.SECONDARY) @Destination data class Contact(val id: String) : Mail()
            }
            """
        )

        val panes = result.build("Mail").shouldBeInstanceOf<PaneNode>()
        panes.paneConfigurations.getValue(PaneRole.Supporting).content.shouldBeInstanceOf<StackNode>()
            .destinations() shouldContainExactly listOf(result.destination("Mail\$Empty"))

        val roles = result.navigationConfig.paneRoleRegistry
        listOf("Email", "Empty", "Contact").forEach { name ->
            roles.getPaneRole(ScopeKey("mail"), result.destinationClass("Mail\$$name")) shouldBe PaneRole.Supporting
        }
    }

    test("panes use the back behavior documented on @Pane by default") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Pane(name = "mail")
            sealed class Mail : NavDestination {
                @PaneItem(role = PaneRole.PRIMARY) @Destination data object Inbox : Mail()
            }
            """
        )

        result.build("Mail").shouldBeInstanceOf<PaneNode>().backBehavior shouldBe
            PaneBackBehavior.PopUntilScaffoldValueChange
    }

    test("transitions come from presets, objects and classes") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            object FromObject { val transition: NavTransition = NavTransition.Fade }
            class FromClass { val transition: NavTransition get() = NavTransition.SlideVertical }

            @Transition(type = TransitionType.None) @Destination data object A : NavDestination
            @Transition @Destination data object B : NavDestination
            @Transition(type = TransitionType.Custom, customTransition = FromObject::class)
            @Destination data object C : NavDestination
            @Transition(type = TransitionType.Custom, customTransition = FromClass::class)
            @Destination data object D : NavDestination
            """
        )

        val transitions = result.navigationConfig.transitionRegistry
        fun transition(name: String) = transitions.getTransition(result.destinationClass(name))
        transition("A") shouldBe NavTransition.None
        transition("B") shouldBe NavTransition.SlideHorizontal
        transition("C") shouldBe NavTransition.Fade
        transition("D") shouldBe NavTransition.SlideVertical
    }

    test("modal destinations and containers are registered") {
        val result = compileSuccessfully(
            """
            $IMPORTS
            @Modal @Destination data object Confirm : NavDestination

            @Modal
            @Stack(name = "wizard", startDestination = Wizard.Start::class)
            sealed class Wizard : NavDestination {
                @Destination data object Start : Wizard()
            }
            """
        )

        val modals = result.navigationConfig.modalRegistry
        modals.isModalDestination(result.destinationClass("Confirm")) shouldBe true
        modals.isModalContainer("wizard") shouldBe true
    }

    test("tabs can be added to a parent from another module") {
        val api = compileSuccessfully(
            """
            $IMPORTS
            @Tabs(name = "main") object MainTabs : NavDestination

            @TabItem(parent = MainTabs::class, isDefault = true)
            @Destination data object Home : NavDestination
            """,
            modulePrefix = "Api"
        )
        val feature = compileSuccessfully(
            """
            $IMPORTS
            @TabItem(parent = MainTabs::class)
            @Stack(name = "feature", startDestination = Feature.Start::class)
            sealed class Feature : NavDestination {
                @Destination data object Start : Feature()
            }
            """,
            dependencies = listOf(api)
        )

        val config = feature.navigationConfig("Api") + feature.navigationConfig
        val tabs = config.buildNavNode(feature.destinationClass("MainTabs"), null, null).shouldBeInstanceOf<TabNode>()
        tabs.stacks.flatMap { it.destinations() }.map { it.toString() } shouldContainExactly listOf("Home", "Start")
        config.scopeRegistry.isInScope(ScopeKey("main"), feature.destination("Feature\$Start")) shouldBe true
    }
})
