package com.jermey.quo.vadis.gradle.internal

import org.gradle.api.file.FileSystemLocation
import java.io.File
import java.util.zip.ZipFile

private const val GENERATED_PACKAGE = "com/jermey/quo/vadis/generated/"
private const val CONFIG_SUFFIX = "NavigationConfig.class"

/** Returns the names of the navigation configs that Quo Vadis generated in [libraries], which are JARs or directories. */
internal fun findGeneratedConfigs(libraries: Iterable<FileSystemLocation>): List<String> =
    libraries.flatMap { library ->
        val file = library.asFile
        when {
            file.isDirectory -> File(file, GENERATED_PACKAGE).list().orEmpty().toList()
            file.isFile && file.extension == "jar" -> generatedClasses(file)
            else -> emptyList()
        }
    }.filter { it.endsWith(CONFIG_SUFFIX) }.distinct().sorted()

private fun generatedClasses(jar: File): List<String> = ZipFile(jar).use { zip ->
    zip.entries().asSequence().map { it.name }
        .filter { it.startsWith(GENERATED_PACKAGE) }
        .map { it.removePrefix(GENERATED_PACKAGE) }
        .toList()
}
