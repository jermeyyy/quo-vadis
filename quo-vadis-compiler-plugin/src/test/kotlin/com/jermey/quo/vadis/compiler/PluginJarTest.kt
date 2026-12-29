package com.jermey.quo.vadis.compiler

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.io.File
import java.util.jar.JarFile

class PluginJarTest : FunSpec({

    // IDEs ignore a plugin without a start build, and accept any newer IDE if the end build is missing.
    test("the jar declares a closed range of IDE builds") {
        val jar = File(checkNotNull(System.getProperty("quoVadis.test.compilerPluginJar")))
        val attributes = JarFile(jar).use { it.manifest.mainAttributes }

        val since = attributes.getValue("Kotlin-Compiler-Plugin-Since-Build").shouldNotBeNull()
        val until = attributes.getValue("Kotlin-Compiler-Plugin-Until-Build").shouldNotBeNull()
        since.toInt() shouldBe until.removeSuffix(".*").toInt()
    }
})
