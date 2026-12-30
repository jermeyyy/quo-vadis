package com.jermey.quo.vadis.gradle

/**
 * What generates the navigation code of a module. Both backends read the same annotations and generate objects with
 * the same names, so modules in one build can use different ones.
 */
enum class QuoVadisBackend {
    /** Generates Kotlin sources with KSP. Needs the `com.google.devtools.ksp` plugin. */
    KSP,

    /**
     * Generates code inside the Kotlin compiler, without KSP and without source files.
     *
     * This backend is experimental. It supports one Kotlin version for each Quo Vadis version and fails the build with
     * any other, and IDEs may not resolve the generated objects. Incremental Kotlin/JVM builds always recompile the files with Quo Vadis
     * annotations.
     */
    COMPILER
}
