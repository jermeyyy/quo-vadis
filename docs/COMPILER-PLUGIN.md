# Compiler Plugin Backend

Quo Vadis can generate a module's navigation code in two ways. Both read the same annotations and generate objects with
the same names, so application code doesn't change.

| | KSP (default) | Compiler plugin (experimental) |
|---|---|---|
| Runs | Before compilation | Inside the Kotlin compiler |
| Output | Kotlin sources in `build/generated` | Bytecode and klibs only, no source files |
| Needs the KSP plugin | Yes | No |
| Kotlin version | Any version that supports the used KSP version | Only the version that the Quo Vadis release was built with |
| Incremental Kotlin/JVM compilation | Yes | Yes, but files with Quo Vadis annotations are always recompiled |
| IDE | Resolves the generated objects | Resolves them in version 2026.3. Version 2026.2 needs an option. See [IDE support](#ide-support) |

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

The generated configurations contain the same containers, scopes, screens, transitions and modals, and deep links follow
the same [rules](ANNOTATIONS.md#deep-link-parameter-mapping). `BackendParityTest` compiles the same sources with both
backends and compares the results. These differences remain.

The generated code behaves differently in these cases:

| Case | KSP | Compiler plugin |
|---|---|---|
| `withDependencies()` | Includes only dependencies of `commonMain` | Also includes dependencies of platform source sets |
| Default value that uses another deep link argument, such as `title: String = "Page $page"` | Uses the default of the other argument | Uses the value from the link |
| Private deep link argument with a default value | Not supported, the generated code doesn't compile | Supported |
| `navigator` parameter with a default value, such as `koinInject()` | Keeps the default | Gets the navigator of the `NavigationHost` |
| `SharedTransitionScope` or `AnimatedVisibilityScope` parameter that isn't nullable | Accepted, and fails at runtime if there is no scope | Compile error |
| Order of `getRegisteredPatterns()` | Destinations in containers first | Source order |

The plugin also finds more mistakes. KSP accepts these:

- Two routes that match the same links, such as `item/{id}` and `item/{name}`. KSP only reports equal routes.
- Two wrappers for one container, or a wrapper for a class that isn't a container.
- A class with a route and default values that isn't a data class. KSP ignores the default values that a link doesn't set.
- A parameter of a `@Tabs` class without `@Argument`.

KSP also doesn't report the following mistakes itself. The build fails later, with an error in the generated code:

- A constructor parameter that is neither in the route nor has a default value or a nullable type, or a deep link
  argument with an unsupported type.
- A `@Screen` or wrapper function that is private, isn't top-level, or has a parameter that Quo Vadis can't provide.
- A `customTransition` class that is abstract, has a private constructor, or has no non-null `transition` property.

Only KSP warns about a tab with `@Destination` that has no route.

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

### Unsupported Kotlin versions

The Gradle plugin stops the build if a module with the compiler backend uses another Kotlin version than the one the
Quo Vadis release was built with. Patch releases count as other versions:

```
The compiler plugin of Quo Vadis <version> supports only Kotlin 2.5.0, but project ':feature' uses Kotlin 2.4.0.
```

Either use matching versions of Kotlin and Quo Vadis, or select the [KSP backend](#setup) and apply the KSP plugin.
The check covers the Kotlin Gradle plugin and `compilerVersion` in the `kotlin` block. Modules with the KSP backend
aren't checked.

## Limits

- **Kotlin version.** Compiler plugins depend on compiler internals, so upgrade Kotlin and Quo Vadis together. KSP is
  the safer choice if you upgrade Kotlin early. See [Unsupported Kotlin versions](#unsupported-kotlin-versions).
- **Incremental compilation.** The generated configuration depends on every annotated declaration of the module. The
  plugin therefore makes Kotlin recompile all files with Quo Vadis annotations whenever it compiles anything in the
  module. See [Incremental builds](#incremental-builds).
- **IDE versions.** Each IDE contains its own Kotlin compiler, so the plugin only supports some IDE versions. See
  [IDE support](#ide-support).
- **Main code of Kotlin Multiplatform modules only.** Annotated declarations in tests are ignored. Without the Quo
  Vadis Gradle plugin, the compiler plugin isn't supported.

## IDE support

The generated objects have no source files, so an IDE only knows them if it runs the plugin itself. Otherwise it marks
them as unresolved, although the build works.

| IDE | What to do |
|---|---|
| IntelliJ IDEA 2026.3 | Nothing. The plugin declares that it works with this version |
| Android Studio 2026.3 (preview) | Nothing, as for IntelliJ IDEA |
| IntelliJ IDEA and Android Studio 2026.2 | Turn off the option below |
| Other versions | Not tested. Newer ones ignore the plugin until a Quo Vadis release supports them |

After you select the backend or update Quo Vadis, sync the Gradle project.

IDEs before 2026.3 only run the compiler plugins that they contain. To allow others:

1. Choose **Help | Edit Custom VM Options**.
2. Add this line, and restart the IDE:

   ```
   -Dkotlin.k2.only.bundled.compiler.plugins.enabled=false
   ```

You can also turn off `kotlin.k2.only.bundled.compiler.plugins.enabled` in the IDE's registry. Either way, the IDE then
runs the compiler plugins of all your projects, also those that aren't made for its version. If Kotlin highlighting
stops working, remove the line again.

What the IDE can't do with the compiler plugin:

- **Go to the generated objects.** There is no source file to open.
- **Report navigation errors in the editor.** The checks in [Errors](#errors) run when you build.

If you need either, use the KSP backend.

## Incremental builds

What a Kotlin/JVM or Android build compiles after a change:

| Change | Compiled files |
|---|---|
| In a dependency, and the module doesn't use what changed | None |
| A navigation configuration appears in or disappears from the dependencies | All files of the module |
| In a module with annotations in a common source set | All files of the module |
| In a module with annotations only in platform source sets | The affected files, and the files with annotations |
| In a common source set | All files of the module, as in every multiplatform module |

The third row is due to Kotlin: by default, it rebuilds a multiplatform module if it has to compile any common file.
With KSP, a change in a platform source set doesn't cause that, so modules with a lot of platform code can build faster
with KSP.

Kotlin has an option to compile common files incrementally as well, which is off by default. The plugin works with it,
and then only the affected files and the files with annotations are compiled:

```properties
kotlin.jvm.enableIncrementalCompilationOfCommonSources=true
```

If you move a file from a common to a platform source set, Kotlin 2.5.0 can leave its classes out of the next
incremental build. This also happens without Quo Vadis. Rebuild the module with `--rerun-tasks` or `clean` after such a
move.

## Run the demo app with the plugin

The demo app of this repository uses KSP by default. To build it with the plugin, pass the Gradle property. For iOS, set
the Xcode build setting `QUO_VADIS_BACKEND`, because Xcode starts Gradle itself:

```sh
# Android
./gradlew :androidApp:assembleDebug -PquoVadis.backend=compiler

# iOS Simulator
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -derivedDataPath build/ios-derived \
  build QUO_VADIS_BACKEND=compiler

# Desktop
./gradlew :composeApp:run -PquoVadis.backend=compiler
```

To build with the plugin from the Xcode app, add the line `QUO_VADIS_BACKEND=compiler` to
`iosApp/Configuration/Config.xcconfig`. Don't commit it.

The [Appium suite](../e2e/README.md) tests whichever app was built last, so it needs no other options.

## How it works

The Gradle plugin adds `quo-vadis-compiler-plugin` to the main compilations and runs it before the Compose compiler
plugin. The plugin has two parts:

1. The frontend part declares the two objects of the module in the common source set, so that code can refer to them.
   They extend `GeneratedNavigationConfig` and `GeneratedDeepLinkRegistry` from
   `com.jermey.quo.vadis.core.codegen`.
2. The backend part reads the annotations, checks them, and fills in the functions of the objects. It also reports the
   files with annotations to Kotlin's incremental compilation.

The logic is in the two base classes, so the generated code only registers declarations and calls composables.
