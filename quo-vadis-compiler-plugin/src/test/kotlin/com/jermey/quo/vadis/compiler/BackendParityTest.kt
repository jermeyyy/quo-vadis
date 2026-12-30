package com.jermey.quo.vadis.compiler

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.navigation.config.NavigationConfig
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.NavNode
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.ScopeKey
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.TabNode
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.io.File
import java.lang.reflect.InvocationTargetException
import kotlin.reflect.KClass

private val MODULES = listOf("app", "rejected", "strict", "warnings", "pluginOnly", "uncompilable")

/** Containers of the module `app`, and of other modules to which it adds tabs. */
private val ROOTS = listOf("Home", "FirstIsStart", "ArgumentsAtStart", "PlainObject", "Unnamed", "Spread")
    .map { "app.stacks.$it" } +
    listOf("MainTabs", "InnerTabs", "NoDefault", "WithArguments").map { "app.tabs.$it" } +
    listOf("Mail", "Classes").map { "app.panes.$it" } +
    listOf("Wizard", "ModalTabs", "ModalPanes").map { "app.modals.$it" } +
    listOf("app.WrappedTabs", "app.WrappedPanes", "api.SharedTabs", "api.EmptyTabs")

private fun sourceFiles(module: String): Set<String> =
    File(checkNotNull(BackendParityTest::class.java.getResource("/parity/$module")).toURI())
        .walk().filter { it.isFile }.map { it.nameWithoutExtension }.toSet()

/** The compiled module `app`. */
private class App(val classes: ClassLoader) {

    /** The config of the module, together with the one of `api`. */
    val config: NavigationConfig = classes.navigationConfig("Api") + classes.navigationConfig(TEST_PREFIX)

    @Suppress("UNCHECKED_CAST")
    fun destinationClass(name: String) = classes.loadClass(name).kotlin as KClass<out NavDestination>

    fun destination(name: String) = classes.objectInstance(name) as NavDestination

    fun create(name: String, vararg arguments: Any) =
        classes.loadClass(name).constructors.first().newInstance(*arguments) as NavDestination

    fun tree(name: String): String? = config.buildNavNode(destinationClass(name), null, null)?.describe()

    /** Names of the containers that the config lists. The backends have no common type for that property. */
    fun roots(): List<String> {
        val moduleConfig = classes.navigationConfig(TEST_PREFIX)
        val roots = moduleConfig.javaClass.getMethod("getRoots").invoke(moduleConfig) as Set<*>
        return roots.map { (it as KClass<*>).java.name }
    }

    fun open(uri: String): String? = config.deepLinkRegistry.resolve(uri)?.toString()

    fun roundTrip(uri: String): String? =
        config.deepLinkRegistry.createUri(checkNotNull(config.deepLinkRegistry.resolve(uri)), "app")
}

/** Everything about the tree that generated code decides. */
private fun NavNode.describe(): String = when (this) {
    is ScreenNode -> destination.toString().substringBefore('@').substringAfterLast('.')
    is StackNode -> children.joinToString(prefix = "stack${scopeKey.describe()}[", postfix = "]") { it.describe() }
    is TabNode -> stacks.joinToString(prefix = "tabs${scopeKey.describe()}[", postfix = "] of $wrapperKey") {
        (if (it === stacks[activeStackIndex]) "*" else "") + it.describe()
    }
    is PaneNode -> paneConfigurations.entries.sortedBy { it.key }.joinToString(
        prefix = "panes${scopeKey.describe()}[",
        postfix = "] of $wrapperKey, $backBehavior"
    ) { (role, pane) -> "$role: ${pane.content.describe()}" }
}

private fun ScopeKey?.describe() = this?.let { "(${it.value})" }.orEmpty()

@OptIn(InternalQuoVadisApi::class)
class BackendParityTest : FunSpec({

    val directory = tempdir()
    val project by lazy { ParityProject(directory) }
    val result by lazy {
        val modules = Backend.entries.flatMap { MODULES.map(it::module) }
        project.compile(modules + project.uncompilableCases.map(Backend.KSP::module))
    }

    fun test(name: String, backend: Backend, block: App.() -> Unit) = test("$name, $backend") {
        withClue(result.output) { result.isCompiled(backend.module("app")) shouldBe true }
        project.withApp(backend) { classes -> assertSoftly { App(classes).block() } }
    }

    Backend.entries.forEach { backend ->
        test("stacks", backend) {
            tree("app.stacks.Home") shouldBe "stack(home)[Feed]"
            tree("app.stacks.FirstIsStart") shouldBe "stack(first)[Two]"
            tree("app.stacks.ArgumentsAtStart") shouldBe "stack(arguments)[]"
            tree("app.stacks.PlainObject") shouldBe "stack(plain)[PlainObject\$Start]"
            tree("app.stacks.Unnamed") shouldBe "stack(Unnamed)[Start]"
            tree("app.stacks.Spread") shouldBe "stack(spread)[SpreadB]"
        }

        test("tabs", backend) {
            tree("app.tabs.MainTabs") shouldBe "tabs(main)[*stack(tabStack)[Feed], stack[Settings], " +
                "stack[tabs(inner)[*stack[Inner]] of app.tabs.InnerTabs]] of app.tabs.MainTabs"
            tree("app.tabs.NoDefault") shouldBe "tabs(noDefault)[*stack[B], stack[A]] of app.tabs.NoDefault"
            tree("app.tabs.WithArguments") shouldBe "tabs(arguments)[*stack[C]] of app.tabs.WithArguments"
            tree("app.tabs.WithoutItems") shouldBe null
            tree("app.tabs.Settings") shouldBe null
            tree("api.SharedTabs") shouldBe "tabs(shared)[*stack[SharedHome], stack(feature)[Start]] of api.SharedTabs"
            tree("api.EmptyTabs") shouldBe "tabs(empty)[*stack[D]] of api.EmptyTabs"
        }

        test("panes", backend) {
            tree("app.panes.Mail") shouldBe "panes(mail)[Primary: stack[Inbox], Supporting: stack[Empty]] " +
                "of app.panes.Mail, PopUntilContentChange"
            tree("app.panes.Classes") shouldBe "panes(classes)[Primary: stack[Classes\$Root], Extra: stack[]] " +
                "of app.panes.Classes, PopUntilScaffoldValueChange"
            fun role(scope: String, name: String) =
                config.paneRoleRegistry.getPaneRole(ScopeKey(scope), destinationClass("app.panes.$name"))
            role("mail", "Mail\$Inbox") shouldBe PaneRole.Primary
            role("mail", "Mail\$Email") shouldBe PaneRole.Supporting
            role("mail", "Mail\$Contact") shouldBe PaneRole.Supporting
            role("mail", "Mail\$Other") shouldBe null
            role("classes", "Classes\$Comments") shouldBe PaneRole.Extra
        }

        test("scopes and roots", backend) {
            val scopes = config.scopeRegistry
            scopes.isInScope(ScopeKey("main"), destination("app.tabs.Settings")) shouldBe true
            scopes.isInScope(ScopeKey("main"), destination("app.tabs.TabStack\$Feed")) shouldBe true
            scopes.isInScope(ScopeKey("main"), destination("app.stacks.Home\$Feed")) shouldBe false
            scopes.isInScope(ScopeKey("shared"), destination("app.tabs.Feature\$Start")) shouldBe true
            scopes.isInScope(ScopeKey("mail"), destination("app.panes.Mail\$Other")) shouldBe true
            scopes.getScopeKey(destination("app.stacks.Home\$Feed")) shouldBe ScopeKey("home")
            roots() shouldContainExactlyInAnyOrder ROOTS
        }

        test("modals", backend) {
            val modals = config.modalRegistry
            modals.isModalDestination(destinationClass("app.modals.Confirm")) shouldBe true
            modals.isModalDestination(destinationClass("app.modals.Fade")) shouldBe false
            listOf("wizard", "modalTabs", "modalPanes").forEach { modals.isModalContainer(it) shouldBe true }
            modals.isModalContainer("home") shouldBe false
        }

        test("transitions", backend) {
            fun transition(name: String) = config.transitionRegistry.getTransition(destinationClass("app.modals.$name"))
            transition("Default") shouldBe NavTransition.SlideHorizontal
            transition("SlideHorizontal") shouldBe NavTransition.SlideHorizontal
            transition("SlideVertical") shouldBe NavTransition.SlideVertical
            transition("Fade") shouldBe NavTransition.Fade
            transition("None") shouldBe NavTransition.None
            transition("CustomClass") shouldBe NavTransition.SlideVertical
            transition("CustomObject") shouldBe NavTransition.Fade
            transition("CustomDefaults") shouldBe NavTransition.Fade
            transition("Confirm") shouldBe null
        }

        test("screens", backend) {
            fun screen(destination: NavDestination) = classes.render("screen", destination)
            screen(destination("app.Home")) shouldBe "Home Navigator remembered"
            screen(create("app.Detail", "4")) shouldBe "Detail 4 Navigator null null default 4"
            screen(create("app.Renamed", "4")) shouldBe "Renamed 4 Navigator null null"
            screen(destination("app.Plain")) shouldBe "Plain"
            screen(classes.loadClass("app.Box").getField("Companion").get(null) as NavDestination) shouldBe "Box"
            screen(create("api.Remote", "4")) shouldBe "Remote 4"
            screen(destination("app.stacks.Home\$Feed")) shouldBe "stacks.Home"
            config.screenRegistry.hasContent(destination("app.Home")) shouldBe true
            config.screenRegistry.hasContent(destination("app.WithoutScreen")) shouldBe false
            classes.render("screenWithoutNavigator", destination("app.Plain")) shouldBe "Plain"
            shouldThrow<InvocationTargetException> {
                classes.render("screenWithoutNavigator", destination("app.Home"))
            }.cause?.message shouldContain "inside a NavigationHost"
        }

        test("container wrappers", backend) {
            classes.render("tabs", "app.WrappedTabs") shouldBe "wrapper TabsContainerScope, content"
            classes.render("tabs", "app.tabs.MainTabs") shouldBe "content"
            classes.render("panes", "app.WrappedPanes") shouldBe "wrapper PaneContainerScope, content"
            classes.render("panes", "app.panes.Mail") shouldBe "content"
        }

        test("deep links to destinations", backend) {
            open("app://home") shouldBe "Home"
            open("app://object") shouldBe "PlainObject"
            open("app://settings") shouldBe "Settings"
            open("app://shared/home") shouldBe "SharedHome"
            open("app://remote/4") shouldBe "Remote(id=4)"
            open("app://shop/a/item/42") shouldBe "Item(shop=a, id=42)"
            open("app://shop/a/item/new") shouldBe "NewItem(shop=a)"
            open("app://shop/a/item/x") shouldBe null
            open("app://class/4") shouldBe "PlainClass(id=4)"
            open("app://noArguments") shouldBe "NoArguments"
            open("app://renamed/4") shouldBe "Renamed(itemId=4)"
            open("app://unused/4") shouldBe "Unused"
            open("app://unknown") shouldBe null
        }

        test("deep link arguments", backend) {
            open("app://types/1/1.5/2.5/true/Price") shouldBe "Types(l=1, f=1.5, d=2.5, b=true, e=Price, n=null)"
            open("app://types/1/1.5/2.5/true/Price?n=3") shouldBe "Types(l=1, f=1.5, d=2.5, b=true, e=Price, n=3)"
            open("app://types/1/1.5/2.5/maybe/Price") shouldBe null
            open("app://types/1/1.5/2.5/true/Other") shouldBe null
            open("app://search?q=a%26b&page=2&sort=Price") shouldBe
                "Search(text=a&b, page=2, sort=Price, note=default)"
            open("app://search?q=shoes&page=x&note=y") shouldBe "Search(text=shoes, page=1, sort=Name, note=default)"
            open("app://search") shouldBe null
            open("app://book?page=5&title=T") shouldBe "Book(page=5, title=T)"
            open("app://nullable") shouldBe "NullableArgument(x=null, y=null)"
            open("app://nullable?x=1&y=2") shouldBe "NullableArgument(x=1, y=null)"
            open("app://constant?kind=a&x=1") shouldBe "Constant(x=1)"
            open("app://constant?kind=b&x=1") shouldBe "Constant(x=1)"
            open("app://unusedQuery") shouldBe "UnusedQuery"
        }

        test("links from destinations", backend) {
            listOf(
                "app://home",
                "app://shop/a%2Fb/item/42",
                "app://search?q=50%25%20c&page=1&sort=Name",
                "app://types/1/1.5/2.5/true/Price",
                "app://renamed/4",
                "app://class/4",
                "app://constant?kind=a&x=1",
                "app://nullable?x=1"
            ).forEach { uri -> roundTrip(uri) shouldBe uri }
            roundTrip("app://nullable") shouldBe "app://nullable"
            roundTrip("app://unused/4") shouldBe null
            config.deepLinkRegistry.createUri(destination("app.links.NoRoute"), "app") shouldBe null
        }
    }

    test("both backends register the same routes") {
        val (ksp, compiler) = Backend.entries.map { backend ->
            project.withApp(backend) { App(it).config.deepLinkRegistry.getRegisteredPatterns() }
        }
        compiler shouldContainExactlyInAnyOrder ksp
    }

    // docs/COMPILER-PLUGIN.md lists the differences that these tests describe

    test("only the compiler plugin supports defaults that use other link arguments") {
        fun open(backend: Backend) = project.withApp(backend) { App(it).open("app://book?page=5") }
        open(Backend.KSP) shouldBe "Book(page=5, title=Page 1)"
        open(Backend.COMPILER) shouldBe "Book(page=5, title=Page 5)"
    }

    Backend.entries.forEach { backend ->
        test("mistakes are errors in the file that has them, $backend") {
            result.filesWithErrors(backend.module("rejected")) shouldBe sourceFiles("rejected")
            result.filesWithErrors(backend.module("strict")) shouldBe setOf("MissingScreen")
        }

        test("likely mistakes are warnings, $backend") {
            result.isCompiled(backend.module("warnings")) shouldBe true
            result.filesWithWarnings(backend.module("warnings")) shouldBe sourceFiles("warnings") - "NoWarnings"
        }
    }

    test("only the compiler plugin reports some mistakes") {
        result.isCompiled(Backend.KSP.module("pluginOnly")) shouldBe true
        result.filesWithErrors(Backend.COMPILER.module("pluginOnly")) shouldBe sourceFiles("pluginOnly")
    }

    test("the code that KSP generates for other mistakes doesn't compile") {
        project.uncompilableCases.filter { result.isCompiled(Backend.KSP.module(it)) } shouldBe emptyList()
        result.filesWithErrors(Backend.COMPILER.module("uncompilable")) shouldBe sourceFiles("uncompilable")
    }
})
