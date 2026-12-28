# Compiler Plugin Backend

Quo Vadis can generate a module's navigation code in two ways. Both read the same annotations and generate objects with
the same names, so application code doesn't change.

| | KSP (default) | Compiler plugin (experimental) |
|---|---|---|
| Runs | Before compilation | Inside the Kotlin compiler |
| Output | Kotlin sources in `build/generated` | Bytecode and klibs only, no source files |
| Needs the KSP plugin | Yes | No |
| Kotlin version | Any version that supports the used KSP version | Only the version that the Quo Vadis release was built with |
| Incremental Kotlin/JVM compilation | Yes | Off in modules that use it |
| IDE | Resolves the generated objects | May mark the generated objects as unresolved, although the build works |

## Setup

Select the backend for one module:

```kotlin
import com.jermey.quo.vadis.gradle.QuoVadisBackend

plugins {
    kotlin("multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.jermeyyy.quo-vadis")
}

quoVadis {
    backend = QuoVadisBackend.COMPILER
}
```

Or for all modules that don't select one themselves, in `gradle.properties`:

```properties
quoVadis.backend=compiler
```

The values are `ksp` and `compiler`. Modules of one build can use different backends, because their generated
configurations have the same API. This also lets you move one module at a time, and go back by changing one line.

The other options of the `quoVadis` block work with both backends:

- `modulePrefix` names the generated objects, such as `<Prefix>NavigationConfig` and `<Prefix>DeepLinkHandler`.
- `apiModule = true` allows destinations without a `@Screen`, for modules whose screens are in other modules.
- `kspValidation = false` turns off the checks of the annotations.

## Differences from KSP

The generated configurations contain the same containers, scopes, screens, transitions and modals. The compiler plugin
follows the documentation where KSP doesn't:

- Deep links with parameters, such as `detail/{id}`, resolve. The handler that KSP generates only resolves routes
  without parameters.
- Routes with renamed query parameters (`search?q={query}`) and arguments with default values work in deep links. If a
  required value is missing or can't be parsed, the link doesn't match, instead of an exception. In other arguments
  such a value counts as absent, so they keep their default or are null.
- `createUri` returns null if a destination can't provide a parameter of its route's path, for example a tab whose
  parent container has the argument. KSP leaves the placeholder in the URI.
- `@PaneItem` classes that aren't objects get no root screen in their pane until the app navigates to them, and
  `PaneRole.SECONDARY` is supported.

## Errors

Problems are compile errors or warnings at the annotated declaration, with a suggested fix:

```
e: MainDestination.kt:12:1 Destination 'Settings' has no screen. Fix: Add a composable function with
@Screen(Settings::class), or set apiModule = true if other modules provide the screens
```

Besides the rules in [ANNOTATIONS.md](ANNOTATIONS.md#validation--error-messages), the plugin checks what only it needs:

- `@Screen`, `@TabsContainer` and `@PaneContainer` functions must be top-level, and not private.
- Their parameters are matched by type. Parameters of other types need a default value.
- Destinations that have a route and arguments with default values must be data classes. At most
  four of these arguments can be private or used by other default values.
- `@Pane` containers need a `@PaneItem` with the primary role.

## Limits

- **Kotlin version.** Compiler plugins depend on compiler internals, so upgrade Kotlin and Quo Vadis together. KSP is
  the safer choice if you upgrade Kotlin early.
- **Incremental compilation.** The generated configuration depends on every annotated declaration of the module. The
  Gradle plugin therefore compiles the whole module after a change. Modules that don't use the backend aren't affected.
- **Main code of Kotlin Multiplatform modules only.** Annotated declarations in tests are ignored. Without the Quo
  Vadis Gradle plugin, the compiler plugin isn't supported.
- **No URI encoding.** As with KSP, values in deep links aren't percent-encoded or decoded, so values with characters such
  as `/`, `&` or `=` don't survive `createUri`.

## How it works

The Gradle plugin adds `quo-vadis-compiler-plugin` to the main compilations and runs it before the Compose compiler
plugin. The plugin has two parts:

1. The frontend part declares the two objects of the module in the common source set, so that code can refer to them.
   They extend `GeneratedNavigationConfig` and `GeneratedDeepLinkRegistry` from
   `com.jermey.quo.vadis.core.codegen`.
2. The backend part reads the annotations, checks them, and fills in the functions of the objects.

The logic is in the two base classes, so the generated code only registers declarations and calls composables.
