package com.jermey.quo.vadis.gradle

import org.gradle.api.provider.Property

/**
 * Extension for configuring the code generation of the Quo Vadis navigation library.
 *
 * Example usage:
 * ```kotlin
 * quoVadis {
 *     modulePrefix = "customPrefix"
 *     useLocalKsp = true // for development
 * }
 * ```
 */
abstract class QuoVadisExtension {
    /**
     * Module prefix for generated code.
     * Used to distinguish generated code from different modules.
     * Defaults to project.name converted to camelCase.
     */
    abstract val modulePrefix: Property<String>

    /**
     * What generates the navigation code. Defaults to the `quoVadis.backend` Gradle property (`ksp` or `compiler`),
     * and to [QuoVadisBackend.KSP] without it.
     */
    abstract val backend: Property<QuoVadisBackend>

    /**
     * Whether to use the local KSP processor or compiler plugin (project dependency).
     * Useful during development. Defaults to false.
     * When false, uses Maven Central artifact.
     */
    abstract val useLocalKsp: Property<Boolean>

    /**
     * Whether this module is an API-only module that defines destinations without @Screen bindings.
     * When true, missing screens are not reported.
     * Defaults to false.
     */
    abstract val apiModule: Property<Boolean>

    /**
     * Whether to validate navigation definitions, with either backend.
     * When false, all validation is skipped and code is generated regardless of correctness.
     * Useful for debugging in advanced use cases. Defaults to true.
     */
    abstract val kspValidation: Property<Boolean>
}
