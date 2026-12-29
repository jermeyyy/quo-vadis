package com.jermey.quo.vadis.gradle

import com.jermey.quo.vadis.gradle.internal.findGeneratedConfigs
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import org.gradle.api.file.FileSystemLocation
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val GENERATED = "com/jermey/quo/vadis/generated"

private fun File.asLibrary() = FileSystemLocation { this }

private fun File.withJar(vararg entries: String): File = also { file ->
    ZipOutputStream(file.outputStream()).use { zip ->
        entries.forEach {
            zip.putNextEntry(ZipEntry(it))
            zip.closeEntry()
        }
    }
}

class GeneratedConfigsTest : FunSpec({

    test("configs are found in JARs and directories, sorted by name") {
        val root = tempdir()
        val jar = root.resolve("feature.jar")
            .withJar("$GENERATED/FeatureNavigationConfig.class", "$GENERATED/FeatureDeepLinkHandler.class", "app/A.class")
        val classes = root.resolve("classes")
        classes.resolve("$GENERATED/ApiNavigationConfig.class").apply { parentFile.mkdirs() }.createNewFile()

        findGeneratedConfigs(listOf(jar.asLibrary(), classes.asLibrary())) shouldBe
            listOf("ApiNavigationConfig.class", "FeatureNavigationConfig.class")
    }

    test("libraries without configs, other files and missing files are skipped") {
        val root = tempdir()
        val other = root.resolve("other.txt").apply { writeText("text") }
        val libraries = listOf(root, other, root.resolve("missing.jar"), root.resolve("empty.jar").withJar("app/A.class"))

        findGeneratedConfigs(libraries.map { it.asLibrary() }) shouldBe emptyList()
    }
})
