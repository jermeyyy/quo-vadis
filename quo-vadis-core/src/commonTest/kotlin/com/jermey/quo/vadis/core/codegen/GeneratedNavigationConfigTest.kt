@file:OptIn(InternalQuoVadisApi::class, ExperimentalSharedTransitionApi::class)

package com.jermey.quo.vadis.core.codegen

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.compose.scope.PaneContainerScope
import com.jermey.quo.vadis.core.compose.scope.TabsContainerScope
import com.jermey.quo.vadis.core.compose.transition.NavTransition
import com.jermey.quo.vadis.core.dsl.navigationConfig
import com.jermey.quo.vadis.core.navigation.config.NavigationConfig
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import com.jermey.quo.vadis.core.navigation.node.PaneNode
import com.jermey.quo.vadis.core.navigation.node.ScopeKey
import com.jermey.quo.vadis.core.navigation.node.ScreenNode
import com.jermey.quo.vadis.core.navigation.node.StackNode
import com.jermey.quo.vadis.core.navigation.node.TabNode
import com.jermey.quo.vadis.core.navigation.navigator.Navigator
import com.jermey.quo.vadis.core.navigation.pane.PaneBackBehavior
import com.jermey.quo.vadis.core.navigation.pane.PaneRole
import com.jermey.quo.vadis.core.registry.DeepLinkRegistry
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private sealed interface HomeStack : NavDestination {
    data object Feed : HomeStack
    data class Article(val id: String) : HomeStack
}

private data object Settings : NavDestination

private data object MainTabs : NavDestination

private sealed interface Mail : NavDestination {
    data object Inbox : Mail
    data class Message(val id: String) : Mail
    data class Attachment(val id: String) : Mail
}

private class TestConfig(private val block: GeneratedConfigSpec.() -> Unit) : GeneratedNavigationConfig() {
    var configureCalls = 0

    override fun configure(spec: GeneratedConfigSpec) {
        configureCalls++
        spec.block()
    }

    override fun addDependencies(dependencies: GeneratedDependencies) = Unit

    override fun deepLinkHandler() = DeepLinkRegistry.Empty

    override fun hasScreen(destination: NavDestination) = destination is HomeStack

    @Composable
    override fun ScreenContent(
        destination: NavDestination,
        navigator: Navigator?,
        sharedTransitionScope: SharedTransitionScope?,
        animatedVisibilityScope: AnimatedVisibilityScope?
    ) = Unit

    @Composable
    override fun TabsWrapper(key: String, scope: TabsContainerScope, content: @Composable () -> Unit) = Unit

    @Composable
    override fun PaneWrapper(key: String, scope: PaneContainerScope, content: @Composable () -> Unit) = Unit
}

private fun GeneratedConfigSpec.homeStack() {
    stack(HomeStack::class, "home")
    stackScreen(HomeStack::class, HomeStack.Feed::class, HomeStack.Feed)
    stackScreen(HomeStack::class, HomeStack.Article::class, null)
}

class GeneratedNavigationConfigTest : FunSpec({

    test("spec is read once, on first use") {
        val config = TestConfig { homeStack() }
        config.configureCalls shouldBe 0

        config.buildNavNode(HomeStack::class)
        config.scopeRegistry
        config.roots

        config.configureCalls shouldBe 1
    }

    test("stack and tabs build the same tree as the DSL") {
        val generated = TestConfig {
            homeStack()
            tabs(MainTabs::class, "main")
            containerTab(MainTabs::class, HomeStack::class, isDefault = false)
            screenTab(MainTabs::class, Settings::class, Settings, isDefault = true)
        }
        val dsl = navigationConfig {
            stack<HomeStack>("home") {
                screen(HomeStack.Feed)
                screen<HomeStack.Article>()
            }
            tabs<MainTabs>("main") {
                containerTab<HomeStack>()
                tab(Settings, isDefault = true)
            }
        }

        fun NavigationConfig.tree() = buildNavNode(MainTabs::class, "root").shouldBeInstanceOf<TabNode>()
        generated.tree().activeStackIndex shouldBe 1
        generated.tree().stacks.map { it.key } shouldBe dsl.tree().stacks.map { it.key }
        generated.tree().stacks.map { stack -> stack.children.map { (it as ScreenNode).destination } } shouldBe
            dsl.tree().stacks.map { stack -> stack.children.map { (it as ScreenNode).destination } }
        generated.tree().wrapperKey shouldBe dsl.tree().wrapperKey
        generated.tree().tabMetadata shouldBe dsl.tree().tabMetadata
        generated.scopeRegistry.isInScope(ScopeKey("home"), HomeStack.Article("1")) shouldBe true
        generated.scopeRegistry.isInScope(ScopeKey("main"), Settings) shouldBe true
    }

    test("stack whose start destination needs arguments starts empty") {
        val config = TestConfig {
            stack(HomeStack::class, "home")
            stackScreen(HomeStack::class, HomeStack.Article::class, null)
            stackScreen(HomeStack::class, HomeStack.Feed::class, HomeStack.Feed)
        }

        config.buildNavNode(HomeStack::class).shouldBeInstanceOf<StackNode>().children.shouldBeEmpty()
    }

    test("first tab is initial when none is the default") {
        val config = TestConfig {
            tabs(MainTabs::class, "main")
            screenTab(MainTabs::class, Settings::class, Settings, isDefault = false)
        }

        config.buildNavNode(MainTabs::class).shouldBeInstanceOf<TabNode>().activeStackIndex shouldBe 0
    }

    test("panes keep their back behavior and roots") {
        val config = TestConfig {
            panes(Mail::class, "mail", PaneBackBehavior.PopUntilContentChange)
            pane(Mail::class, PaneRole.Primary, Mail.Inbox)
            pane(Mail::class, PaneRole.Supporting, null)
        }

        val node = config.buildNavNode(Mail::class).shouldBeInstanceOf<PaneNode>()
        node.backBehavior shouldBe PaneBackBehavior.PopUntilContentChange
        node.activePaneRole shouldBe PaneRole.Primary
        node.paneConfigurations.keys shouldBe setOf(PaneRole.Primary, PaneRole.Supporting)
    }

    test("pane role is looked up per scope") {
        val config = TestConfig {
            paneRole("mail", Mail.Message::class, PaneRole.Supporting)
        }

        val roles = config.paneRoleRegistry
        roles.getPaneRole(ScopeKey("mail"), Mail.Message("1")) shouldBe PaneRole.Supporting
        roles.getPaneRole(ScopeKey("mail"), Mail.Attachment("1")).shouldBeNull()
        roles.getPaneRole(ScopeKey("other"), Mail.Message("1")).shouldBeNull()
    }

    test("transitions, modals, wrapper keys and roots are registered") {
        val config = TestConfig {
            homeStack()
            transition(HomeStack.Article::class, NavTransition.Fade)
            modal(Settings::class)
            modalContainer("home")
            tabsWrapper("app.MainTabs")
            paneWrapper("app.Mail")
            root(MainTabs::class)
            root(HomeStack::class)
        }

        config.transitionRegistry.getTransition(HomeStack.Article::class) shouldBe NavTransition.Fade
        config.modalRegistry.isModalDestination(Settings::class) shouldBe true
        config.modalRegistry.isModalContainer("home") shouldBe true
        config.containerRegistry.hasTabsContainer("app.MainTabs") shouldBe true
        config.containerRegistry.hasTabsContainer("app.Mail") shouldBe false
        config.containerRegistry.hasPaneContainer("app.Mail") shouldBe true
        config.roots.toList() shouldContainExactly listOf(MainTabs::class, HomeStack::class)
        config.screenRegistry.hasContent(HomeStack.Feed) shouldBe true
        config.screenRegistry.hasContent(Settings) shouldBe false
    }

    test("combined configs resolve containers of each other") {
        val feature = TestConfig { homeStack() }
        val app = TestConfig {
            tabs(MainTabs::class, "main")
            containerTab(MainTabs::class, HomeStack::class, isDefault = true)
        }

        val tabs = (app + feature).buildNavNode(MainTabs::class).shouldBeInstanceOf<TabNode>()
        tabs.stacks.single().children.map { (it as ScreenNode).destination } shouldBe listOf(HomeStack.Feed)
    }
})
