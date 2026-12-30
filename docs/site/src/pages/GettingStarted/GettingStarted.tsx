import { Link } from 'react-router-dom'
import CodeBlock from '@components/CodeBlock/CodeBlock'
import styles from './GettingStarted.module.css'
import {
  stackDestinationWithSettings,
  screenBindingWithImports,
  navigationHostWithImports,
  gradlePluginInstallation,
  manualKspConfiguration,
} from '@data/codeExamples'

const compilerBackendCode = `import com.jermey.quo.vadis.gradle.QuoVadisBackend

quoVadis {
    backend = QuoVadisBackend.COMPILER
}`

const desktopDispatcherCode = `kotlin {
    sourceSets {
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
        }
    }
}`

const validationExampleError = `Missing @Screen binding for 'HomeDestination.Feed' in file 'HomeDestination.kt' (line 12). 
Fix: Add a @Composable function annotated with @Screen(HomeDestination.Feed::class)`

export default function GettingStarted() {
  return (
    <article className={styles.gettingStarted}>
      <h1>Getting Started</h1>

      <p>
        This guide will walk you through setting up Quo Vadis in your Kotlin Multiplatform project.
        Follow these steps to get navigation working in minutes.
      </p>

      <section>
        <h2 id="installation">Installation</h2>

        <p>
          Choose one of the following installation methods. The Gradle plugin approach is recommended
          as it handles KSP configuration automatically.
        </p>

        <h3 id="gradle-plugin">Option 1: Using Gradle Plugin (Recommended)</h3>
        <p>
          The Gradle plugin automatically configures KSP and registers generated sources, making setup
          simpler and more reliable.
        </p>
        <CodeBlock code={gradlePluginInstallation} language="kotlin" title="build.gradle.kts" />

        <h3 id="manual-config">Option 2: Manual Configuration</h3>
        <p>
          If you need more control over the build configuration, you can set up KSP manually.
        </p>
        <CodeBlock code={manualKspConfiguration} language="kotlin" title="build.gradle.kts" />

        <h3 id="compiler-plugin">Experimental: compiler plugin instead of KSP</h3>
        <p>
          Quo Vadis can generate the same code inside the Kotlin compiler, without the KSP plugin. It is opt-in,
          supports only the Kotlin version of the Quo Vadis release, and recompiles all annotated files in incremental builds
          in the modules that use it. It needs the Gradle plugin from Option 1. If you configured KSP manually, first
          remove the <code>ksp</code> block, the <code>kspCommonMainMetadata</code> dependency, the generated source
          directory and the task dependencies. IntelliJ IDEA and Android Studio 2026.3 recognize the generated objects.
          Version 2026.2 marks them as unresolved, although the build works, unless you add{' '}
          <code>-Dkotlin.k2.only.bundled.compiler.plugins.enabled=false</code> to its custom VM options.
          The IDE then loads the compiler plugins of all your projects. If Kotlin highlighting stops working, remove the option.
        </p>
        <CodeBlock code={compilerBackendCode} language="kotlin" title="build.gradle.kts" />

        <h3 id="desktop-dispatcher">Desktop (JVM) main dispatcher</h3>
        <p>
          Desktop apps must add <code>kotlinx-coroutines-swing</code> (matching your kotlinx-coroutines version)
          to <code>desktopMain</code> or <code>jvmMain</code>. Since Compose Multiplatform 1.12 it is no longer on
          the desktop runtime classpath transitively, and the navigator uses <code>Dispatchers.Main</code>.
          Without it the app fails with &quot;Module with the Main dispatcher is missing&quot;. Quo Vadis does not
          ship this dependency; the official Compose Multiplatform project template already includes it.
        </p>
        <CodeBlock code={desktopDispatcherCode} language="kotlin" title="build.gradle.kts" />
      </section>

      <section>
        <h2 id="define-stack">Define Your Navigation Stack</h2>
        <p>
          Create a sealed class extending <code>NavDestination</code> and annotate it with <code>@Stack</code>.
          Each destination is defined as a nested class with the <code>@Destination</code> annotation.
        </p>
        <CodeBlock code={stackDestinationWithSettings} language="kotlin" title="HomeDestination.kt" />

        <div className={styles.note}>
          <p><strong>💡 Tip:</strong> Use <code>@Argument</code> on data class properties to enable 
          automatic serialization for deep links. Optional arguments should have default values.</p>
        </div>
      </section>

      <section>
        <h2 id="bind-screens">Bind Screens with @Screen</h2>
        <p>
          Use the <code>@Screen</code> annotation to connect your composables to destinations.
          The navigator is automatically injected, and destination data classes receive the destination instance.
        </p>
        <CodeBlock code={screenBindingWithImports} language="kotlin" title="Screens.kt" />
      </section>

      <section>
        <h2 id="setup-navigation-host">Setup NavigationHost</h2>
        <p>
          Finally, set up the <code>NavigationHost</code> in your app's entry point. The generated
          configuration combines all registries from your annotated destinations.
        </p>
        <CodeBlock code={navigationHostWithImports} language="kotlin" title="App.kt" />
      </section>

      <section>
        <h2 id="generated-code">What Gets Generated</h2>
        <p>
          KSP generates several classes based on your annotations. The prefix is configurable
          via <code>modulePrefix</code> in your Gradle configuration.
        </p>

        <table>
          <thead>
            <tr>
              <th>Generated Class</th>
              <th>Purpose</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td><code>{'{Prefix}'}NavigationConfig</code></td>
              <td>Main configuration with all registries</td>
            </tr>
            <tr>
              <td><code>{'{Prefix}'}ScreenRegistry</code></td>
              <td>Maps destinations to composables</td>
            </tr>
            <tr>
              <td><code>{'{Prefix}'}DeepLinkHandler</code></td>
              <td>Handles URI-based navigation</td>
            </tr>
            <tr>
              <td><code>{'{Prefix}'}ScopeRegistry</code></td>
              <td>Scope membership for containers</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section>
        <h2 id="compile-time-safety">Compile-Time Safety</h2>
        <p>
          Quo Vadis validates your navigation configuration at compile time. If there are
          issues with your annotations, the build will fail with clear error messages
          showing exactly what's wrong and how to fix it.
        </p>
        <p>
          Example error:
        </p>
        <CodeBlock code={validationExampleError} language="text" />
        <p>
          See <Link to="/features/annotation-api#validation">Validation & Error Messages</Link> for
          the complete list of validation rules.
        </p>
      </section>

      <section>
        <h2 id="next-steps">Next Steps</h2>
        <p>
          Now that you have basic navigation working, explore more advanced features:
        </p>
        <ul>
          <li>
            <Link to="/features/annotation-api">Annotation API</Link> — Full reference for all annotations
            including <code>@Tabs</code>, <code>@Pane</code>, and more
          </li>
          <li>
            <Link to="/features/tabbed-navigation">Tabbed Navigation</Link> — Set up tab-based navigation
            with independent backstacks
          </li>
          <li>
            <Link to="/features/transitions">Transitions</Link> — Add custom animations and shared element
            transitions
          </li>
          <li>
            <Link to="/features/di-integration">FlowMVI & Koin Integration</Link> — Integrate MVI state
            management with navigation-scoped containers
          </li>
        </ul>
      </section>

      <div className={styles.note}>
        <p><strong>💡 Pro Tip:</strong> Start with simple stack navigation and gradually add features 
        like tabs, panes, and transitions as your app grows. The library is designed 
        to be incrementally adoptable.</p>
      </div>
    </article>
  )
}
