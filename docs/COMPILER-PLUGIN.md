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

The generated configurations contain the same containers, scopes, screens, transitions and modals, and deep links follow
the same [rules](ANNOTATIONS.md#deep-link-parameter-mapping). One thing differs:

- The plugin rejects a `@Pane` with two `@PaneItem`s for the same role. KSP accepts it and uses the last root.

`withDependencies()` also includes modules that only a platform source set depends on. KSP can't see those.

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
- **Main code of Kotlin Multiplatform modules only.** Annotated declarations in tests are ignored. Without the Quo
  Vadis Gradle plugin, the compiler plugin isn't supported.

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
