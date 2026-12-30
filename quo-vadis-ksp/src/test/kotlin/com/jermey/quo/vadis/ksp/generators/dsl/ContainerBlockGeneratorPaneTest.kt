package com.jermey.quo.vadis.ksp.generators.dsl

import com.google.devtools.ksp.symbol.ClassKind
import com.jermey.quo.vadis.ksp.models.PaneBackBehavior
import com.jermey.quo.vadis.ksp.models.PaneInfo
import com.jermey.quo.vadis.ksp.models.PaneRole
import com.jermey.quo.vadis.ksp.testutil.FakeKSPLogger
import com.jermey.quo.vadis.ksp.testutil.paneInfo
import com.jermey.quo.vadis.ksp.testutil.paneItem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

/** Tests for the `panes<T>` blocks of [ContainerBlockGenerator]. */
class ContainerBlockGeneratorPaneTest : FunSpec({

    val inbox = paneItem("Inbox", PaneRole.PRIMARY)

    fun generate(pane: PaneInfo) = ContainerBlockGenerator(FakeKSPLogger())
        .generate(tabs = emptyList(), stacks = emptyList(), panes = listOf(pane))
        .toString()

    PaneBackBehavior.entries.forEach { behavior ->
        test("back behavior $behavior is generated, also if it's the default of @Pane") {
            generate(paneInfo(inbox, backBehavior = behavior)) shouldContain
                "backBehavior = PaneBackBehavior.$behavior"
        }
    }

    context("pane roots") {
        test("data objects and plain objects are the root of their pane") {
            val output = generate(paneInfo(inbox, paneItem("Empty", PaneRole.SECONDARY, isData = false)))

            output shouldContain "root(com.example.Inbox)"
            output shouldContain "root(com.example.Empty)"
            output shouldNotContain "//"
        }

        test("a class that needs arguments leaves its pane empty") {
            val output = generate(paneInfo(inbox, paneItem("Detail", PaneRole.SECONDARY, ClassKind.CLASS)))

            output shouldContain "secondary {"
            output shouldNotContain "root(com.example.Detail)"
            output shouldNotContain "TODO"
        }

        test("the object is the root if classes have the same role, in any order") {
            val empty = paneItem("Empty", PaneRole.SECONDARY)
            val detail = paneItem("Detail", PaneRole.SECONDARY, ClassKind.CLASS)

            listOf(paneInfo(inbox, empty, detail), paneInfo(inbox, detail, empty)).forEach { pane ->
                val output = generate(pane)

                output shouldContain "root(com.example.Empty)"
                // A second block for the role would replace the first one
                output.split("secondary {") shouldHaveSize 2
            }
        }
    }
})
