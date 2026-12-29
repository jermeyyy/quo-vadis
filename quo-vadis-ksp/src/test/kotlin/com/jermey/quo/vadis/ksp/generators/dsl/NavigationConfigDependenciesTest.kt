package com.jermey.quo.vadis.ksp.generators.dsl

import com.jermey.quo.vadis.ksp.testutil.FakeCodeGenerator
import com.jermey.quo.vadis.ksp.testutil.FakeKSPLogger
import com.squareup.kotlinpoet.ClassName
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.string.shouldContain

private const val GENERATED = "com.jermey.quo.vadis.generated"

class NavigationConfigDependenciesTest : FunSpec({

    val generator = NavigationConfigGenerator(FakeCodeGenerator(), FakeKSPLogger(), GENERATED, "App")

    test("the configs of dependencies are listed in the given order") {
        val configs = listOf("ApiNavigationConfig", "FeatureNavigationConfig").map { ClassName(GENERATED, it) }

        generator.buildDependenciesProperty(configs).toString() shouldContain
            "listOf($GENERATED.ApiNavigationConfig, $GENERATED.FeatureNavigationConfig)"
    }

    test("a module without dependencies has an empty list") {
        generator.buildDependenciesProperty(emptyList()).toString() shouldContain "listOf()"
    }
})
