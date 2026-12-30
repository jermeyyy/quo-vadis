package com.jermey.quo.vadis.compiler

import com.tschuchort.compiletesting.KotlinCompilation
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

private const val IMPORTS = """
package app

import androidx.compose.animation.*
import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.annotations.*
import com.jermey.quo.vadis.core.compose.scope.*
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.navigator.Navigator
import com.jermey.quo.vadis.core.compose.transition.NavTransition
"""

private fun messages(source: String, exitCode: KotlinCompilation.ExitCode, isApiModule: Boolean): String {
    val result = compile("$IMPORTS\n$source", isApiModule = isApiModule)
    return withClue(result.messages) {
        result.exitCode shouldBe exitCode
        result.messages
    }
}

private fun errors(source: String, isApiModule: Boolean = true): String =
    messages(source, KotlinCompilation.ExitCode.COMPILATION_ERROR, isApiModule)

private fun warnings(source: String, isApiModule: Boolean = true): String =
    messages(source, KotlinCompilation.ExitCode.OK, isApiModule)

class ValidationTest : FunSpec({

    context("stacks and panes") {
        test("must be sealed") {
            val messages = errors(
                """
                @Stack(name = "s", startDestination = A::class) abstract class S : NavDestination
                @Destination data object A : S()
                @Pane(name = "p") abstract class P : NavDestination
                @PaneItem(role = PaneRole.PRIMARY) @Destination data object B : P()
                """
            )
            messages shouldContain "@Stack 'S' must be sealed"
            messages shouldContain "@Pane 'P' must be sealed"
            messages shouldContain "Source0.kt"
        }

        test("a stack needs destinations, one of them the start") {
            val messages = errors(
                """
                @Destination data object Elsewhere : NavDestination
                @Stack(name = "a", startDestination = Elsewhere::class) sealed class Empty : NavDestination
                @Stack(name = "b", startDestination = Elsewhere::class) sealed class Wrong : NavDestination {
                    @Destination data object Start : Wrong()
                }
                """
            )
            messages shouldContain "@Stack 'Empty' has no destinations"
            messages shouldContain "'Elsewhere' isn't a destination of @Stack 'Wrong'. Fix: Use one of [Start]"
        }

        test("panes need a primary role, and at most one object for each role") {
            val messages = errors(
                """
                @Pane(name = "a") sealed class NoPrimary : NavDestination {
                    @PaneItem(role = PaneRole.EXTRA) @Destination data object One : NoPrimary()
                }
                @Pane(name = "b") sealed class Twice : NavDestination {
                    @PaneItem(role = PaneRole.PRIMARY) @Destination data object Two : Twice()
                    @PaneItem(role = PaneRole.PRIMARY) @Destination data object Three : Twice()
                    @PaneItem(role = PaneRole.PRIMARY) @Destination data class Four(val id: String) : Twice()
                }
                """
            )
            messages shouldContain "@Pane 'NoPrimary' has no primary pane"
            messages shouldContain
                "@Pane 'Twice' has several objects for one role: Two, Three. Fix: Keep @PaneItem on one of them"
        }

        test("@Modal needs a destination or container") {
            errors("@Modal data object M : NavDestination") shouldContain "@Modal on 'M' needs a destination"
        }
    }

    context("tabs") {
        test("an item needs one kind of content and a @Tabs parent") {
            val messages = errors(
                """
                @Tabs(name = "t") object T : NavDestination
                object NotTabs : NavDestination
                @TabItem(parent = T::class) data object None : NavDestination
                @TabItem(parent = T::class) @Destination @Tabs(name = "x") data object Both : NavDestination
                @TabItem(parent = T::class) @Destination data class NoObject(val id: String = "") : NavDestination
                @TabItem(parent = NotTabs::class) @Destination data object Orphan : NavDestination
                """
            )
            messages shouldContain "@TabItem 'None' needs exactly one"
            messages shouldContain "but has @Destination and @Tabs"
            messages shouldContain "Tab 'NoObject' must be an object"
            messages shouldContain "Parent 'NotTabs' of @TabItem 'Orphan' has no @Tabs"
        }

        test("only one tab can be the default") {
            errors(
                """
                @Tabs(name = "t") object T : NavDestination
                @TabItem(parent = T::class, isDefault = true) @Destination data object A : NavDestination
                @TabItem(parent = T::class, isDefault = true) @Destination data object B : NavDestination
                """
            ) shouldContain "@Tabs 'T' has several default tabs: A, B"
        }

        test("a missing default or missing tabs are warnings") {
            val messages = warnings(
                """
                @Tabs(name = "t") object T : NavDestination
                @TabItem(parent = T::class) @Destination data object A : NavDestination
                @Tabs(name = "u") object U : NavDestination
                """
            )
            messages shouldContain "@Tabs 'T' has no default tab"
            messages shouldContain "@Tabs 'U' has no tabs in this module"
        }

        test("can't contain each other") {
            errors(
                """
                @TabItem(parent = B::class, isDefault = true) @Tabs(name = "a") object A : NavDestination
                @TabItem(parent = A::class, isDefault = true) @Tabs(name = "b") object B : NavDestination
                """
            ) shouldContain "Tabs contain each other: A -> B -> A"
        }

        test("nesting of more than three levels is a warning") {
            val messages = warnings(
                """
                @Tabs(name = "a") object A : NavDestination
                @TabItem(parent = A::class, isDefault = true) @Tabs(name = "b") object B : NavDestination
                @TabItem(parent = B::class, isDefault = true) @Tabs(name = "c") object C : NavDestination
                @TabItem(parent = C::class, isDefault = true) @Tabs(name = "d") object D : NavDestination
                @TabItem(parent = D::class, isDefault = true) @Destination data object E : NavDestination
                """
            )
            messages shouldContain "more than 3 levels deep in 'A'"
            messages shouldNotContain "levels deep in 'B'"
        }

        test("container parameters need @Argument") {
            errors(
                "@Tabs(name = \"t\") data class T(val a: String, @Argument val b: String) : NavDestination"
            ) shouldContain
                "Constructor parameters of @Tabs 'T' without @Argument: a"
        }

        test("container argument keys must be unique, and optional arguments need a default") {
            val messages = errors(
                """
                @Tabs(name = "t")
                data class T(@Argument(key = "k") val a: String, @Argument(key = "k") val b: String) : NavDestination
                @Tabs(name = "u") data class U(@Argument(optional = true) val c: String) : NavDestination
                @Tabs(name = "v") data class V(@Argument(optional = true) val d: String = "") : NavDestination
                """
            )
            messages shouldContain "Several arguments of 'T' use the key 'k'"
            messages shouldContain "Optional argument 'c' of 'U' has no default value"
            messages shouldNotContain "'V' has no default value"
        }
    }

    context("routes and arguments") {
        test("two routes can't match the same links") {
            errors(
                """
                @Destination(route = "item/{id}") data class A(val id: String) : NavDestination
                @Destination(route = "item/{name}?x={x}") data class B(val name: String, val x: String?) : NavDestination
                """
            ) shouldContain "Route 'item/{id}' of 'A' matches the same links as B"
        }

        test("a route must provide all required arguments, in a supported type") {
            val messages = errors(
                """
                class Custom
                @Destination(route = "a") data class A(@Argument val id: String) : NavDestination
                @Destination(route = "b/{c}") data class B(@Argument val c: Custom) : NavDestination
                @Destination(route = "c") data class C(val a: Int = 1, val b: Custom? = null) : NavDestination
                """
            )
            messages shouldContain "Route 'a' has no value for 'id' of 'A'. Fix: Add '{id}'"
            messages shouldContain "'c' of 'B' can't be read from a deep link"
            messages shouldNotContain "of 'C'"
        }

        test("argument keys must be unique, and optional arguments need a default outside the path") {
            val messages = errors(
                """
                @Destination data class A(@Argument(key = "k") val a: Int, @Argument(key = "k") val b: Int) : NavDestination
                @Destination data class B(@Argument(optional = true) val id: String) : NavDestination
                @Destination(route = "c/{id}")
                data class C(@Argument(optional = true) val id: String = "") : NavDestination
                """
            )
            messages shouldContain "Several arguments of 'A' use the key 'k'"
            messages shouldContain "Optional argument 'id' of 'B' has no default value"
            messages shouldContain "'{id}' is part of the path of 'C'"
        }

        test("a route uses the key of an argument, not the parameter name") {
            errors(
                """
                @Destination(route = "a/{id}") data class A(@Argument(key = "itemId") val id: String) : NavDestination
                """
            ) shouldContain "Route 'a/{id}' has no value for 'id' of 'A'. Fix: Add '{itemId}'"
        }

        test("a route with default values needs a data class") {
            val messages = errors(
                """
                @Destination(route = "a?b={b}") class A(val b: Int = 1) : NavDestination
                @Destination(route = "c/{d}") class C(val d: Int) : NavDestination
                """
            )
            messages shouldContain "'A' has a route and arguments with default values, but isn't a data class"
            messages shouldNotContain "'C'"
        }

        test("only a few default values can be private or used by other defaults") {
            fun parameters(count: Int) =
                (1..count).joinToString { "@Argument(optional = true) private val p$it: Int = 0" }
            val messages = errors(
                """
                @Destination(route = "a") data class A(${parameters(count = 4)}) : NavDestination
                @Destination(route = "b") data class B(${parameters(count = 5)}) : NavDestination
                @Destination(route = "c") data class C(
                    val a: Int = 0, val b: Int = a, val c: Int = b, val d: Int = c, val e: Int = d, val f: Int = e
                ) : NavDestination
                @Destination(route = "d?a={a}&b={b}&c={c}&d={d}&e={e}") data class D(
                    val a: Int = 0, val b: Int = a, val c: Int = b, val d: Int = c, val e: Int = d, val f: Int = e
                ) : NavDestination
                """
            )
            messages shouldNotContain "'A' has"
            messages shouldContain "'B' has 5 link arguments"
            messages shouldNotContain "'C' has"
            messages shouldContain "at most 4 are supported: a, b, c, d, e"
        }

        test("an unused route parameter is a warning") {
            warnings("@Destination(route = \"a/{id}\") data object A : NavDestination") shouldContain
                "Nothing in 'A' receives the route parameter '{id}'"
        }

        test("a custom transition needs a usable class") {
            val messages = errors(
                """
                class NoProperty
                @Transition(type = TransitionType.Custom) @Destination data object A : NavDestination
                @Transition(type = TransitionType.Custom, customTransition = NoProperty::class)
                @Destination data object B : NavDestination
                abstract class Abstract { val transition: NavTransition = NavTransition.Fade }
                @Transition(type = TransitionType.Custom, customTransition = Abstract::class)
                @Destination data object C : NavDestination
                object Nullable { val transition: NavTransition? = null }
                @Transition(type = TransitionType.Custom, customTransition = Nullable::class)
                @Destination data object D : NavDestination
                class Hidden private constructor() { val transition: NavTransition = NavTransition.Fade }
                @Transition(type = TransitionType.Custom, customTransition = Hidden::class)
                @Destination data object E : NavDestination
                """
            )
            listOf("A", "B", "C", "D", "E").forEach { messages shouldContain "Custom @Transition on '$it'" }
        }
    }

    context("screens and wrappers") {
        test("each destination needs one screen") {
            val messages = errors(
                """
                @Destination data object Missing : NavDestination
                @Destination data object Twice : NavDestination
                object Plain : NavDestination
                @Screen(Twice::class) @Composable fun One() {}
                @Screen(Twice::class) @Composable fun Two() {}
                @Screen(Plain::class) @Composable fun Three() {}
                """,
                isApiModule = false
            )
            messages shouldContain "Destination 'Missing' has no screen"
            messages shouldContain "Several functions are bound to 'Twice': One, Two"
            messages shouldContain "refers to 'Plain', which has no @Destination"
        }

        test("containers and complete modules need no further screens") {
            warnings(
                """
                @Tabs(name = "t") @Destination(route = "t") object T : NavDestination
                @TabItem(parent = T::class, isDefault = true) @Destination data object A : NavDestination
                @Screen(A::class) @Composable fun AScreen() {}
                """,
                isApiModule = false
            ) shouldNotContain "Destination"
        }

        test("functions must be callable from generated code") {
            val messages = errors(
                """
                @Destination data object A : NavDestination
                @Destination data object B : NavDestination
                @Tabs(name = "t") object T : NavDestination
                @Screen(A::class) @Composable private fun Hidden() {}
                @Screen(B::class) @Composable fun Extra(title: String, scope: AnimatedVisibilityScope) {}
                @TabsContainer(T::class) @Composable fun Wrapper(scope: PaneContainerScope) {}
                """
            )
            messages shouldContain "Generated code can't call 'Hidden'"
            messages shouldContain "no value for parameter 'title' of 'Extra'"
            messages shouldContain "no value for parameter 'scope' of 'Extra'"
            messages shouldContain "no value for parameter 'scope' of 'Wrapper'"
            messages shouldContain "TabsContainerScope, @Composable () -> Unit"
        }
    }
})
