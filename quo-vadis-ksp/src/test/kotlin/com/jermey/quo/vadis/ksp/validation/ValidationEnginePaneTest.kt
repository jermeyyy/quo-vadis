package com.jermey.quo.vadis.ksp.validation

import com.google.devtools.ksp.symbol.ClassKind
import com.jermey.quo.vadis.ksp.models.PaneInfo
import com.jermey.quo.vadis.ksp.models.PaneRole
import com.jermey.quo.vadis.ksp.testutil.FakeKSPLogger
import com.jermey.quo.vadis.ksp.testutil.paneInfo
import com.jermey.quo.vadis.ksp.testutil.paneItem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

/** Tests for the `@Pane` rules of [ValidationEngine]. */
class ValidationEnginePaneTest : FunSpec({

    val logger = FakeKSPLogger()

    beforeTest { logger.errors.clear() }

    fun validate(pane: PaneInfo) = ValidationEngine(logger).validate(
        stacks = emptyList(),
        tabs = emptyList(),
        panes = listOf(pane),
        screens = emptyList(),
        allDestinations = emptyList(),
    )

    test("a pane container with a primary pane is valid, also if the pane starts empty") {
        validate(paneInfo(paneItem("Inbox", PaneRole.PRIMARY, ClassKind.CLASS))) shouldBe true

        logger.errors.shouldBeEmpty()
    }

    test("a pane container without a primary pane is an error") {
        validate(paneInfo(paneItem("Detail", PaneRole.SECONDARY), paneItem("Info", PaneRole.EXTRA))) shouldBe false

        logger.errors shouldHaveSize 1
        logger.errors.single() shouldContain "@Pane 'Mail' has no primary pane"
        logger.errors.single() shouldContain "Add @PaneItem(role = PaneRole.PRIMARY) to one of its destinations"
    }

    test("a pane container with one item for each role is valid") {
        val pane = paneInfo(
            paneItem("Inbox", PaneRole.PRIMARY),
            paneItem("Detail", PaneRole.SECONDARY),
            paneItem("Info", PaneRole.EXTRA),
        )

        validate(pane) shouldBe true

        logger.errors.shouldBeEmpty()
    }

    test("one object and several classes can have the same role") {
        val pane = paneInfo(
            paneItem("Inbox", PaneRole.PRIMARY),
            paneItem("Empty", PaneRole.SECONDARY),
            paneItem("Email", PaneRole.SECONDARY, ClassKind.CLASS),
            paneItem("Contact", PaneRole.SECONDARY, ClassKind.CLASS),
        )

        validate(pane) shouldBe true

        logger.errors.shouldBeEmpty()
    }

    test("several objects for one role are an error that names only these objects") {
        val pane = paneInfo(
            paneItem("Inbox", PaneRole.PRIMARY),
            paneItem("Email", PaneRole.SECONDARY, ClassKind.CLASS),
            paneItem("Empty", PaneRole.SECONDARY),
            paneItem("Help", PaneRole.SECONDARY, isData = false),
        )

        validate(pane) shouldBe false

        logger.errors shouldHaveSize 1
        logger.errors.single() shouldContain "@Pane 'Mail' has several objects for one role: Empty, Help in file"
        logger.errors.single() shouldContain
            "Fix: Keep @PaneItem on one of them, because a pane can start with only one object"
    }

    test("a pane container without items gets one error") {
        validate(paneInfo()) shouldBe false

        logger.errors shouldHaveSize 1
        logger.errors.single() shouldContain "has no @PaneItem entries"
    }
})
