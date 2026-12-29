package com.jermey.navplayground.demo.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import com.jermey.feature1.ui.glassmorphism.LocalHazeState
import com.jermey.navplayground.navigation.DemoTestTags
import com.jermey.navplayground.navigation.ExploreTab
import com.jermey.navplayground.navigation.HomeTab
import com.jermey.navplayground.navigation.MainTabs
import com.jermey.navplayground.navigation.ProfileTab
import com.jermey.navplayground.navigation.ResultDemoDestination
import com.jermey.navplayground.navigation.SettingsTab
import com.jermey.navplayground.navigation.ShowcaseTab
import com.jermey.quo.vadis.annotations.TabsContainer
import com.jermey.quo.vadis.core.compose.scope.TabsContainerScope
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource

/**
 * Tabs container wrapper for the main tabs with bottom navigation.
 *
 * The @TabsContainer annotation pattern gives full control over the scaffold structure
 * while the library handles tab content rendering and state management.
 *
 * Features:
 * - Edge-to-edge display with content extending under navigation bar
 * - Glassmorphic bottom navigation bar with blur effect
 * - Haze state provided via LocalHazeState for child screens
 *
 * @param scope The TabsContainerScope providing access to tab state and navigation
 * @param content The content slot where active tab content is rendered
 */
@TabsContainer(MainTabs::class)
@Composable
fun MainTabsContainer(
    scope: TabsContainerScope,
    content: @Composable () -> Unit
) {
    val hazeState = remember { HazeState() }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(
                WindowInsets(0, 0, 0, 0)
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
            )
    ) {
        // Content fills entire screen (edge-to-edge, under navigation bar)
        // Marked as haze source for bottom bar blur effect
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        ) {
            // Provide haze state to child screens via CompositionLocal
            androidx.compose.runtime.CompositionLocalProvider(
                LocalHazeState provides hazeState
            ) {
                content()
            }
        }
        
        // Glassmorphic bottom navigation bar - overlaid on top
        GlassBottomNavigationBar(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            activeTab = scope.activeTab,
            tabs = scope.tabs,
            onTabSelected = { destination -> scope.switchTab(destination) },
            isTransitioning = scope.isTransitioning,
            hazeState = hazeState
        )
    }
}

/**
 * Returns the display label and icon for a tab destination.
 */
private fun getTabDisplayInfo(tab: NavDestination): Pair<String, ImageVector> = when (tab) {
    is HomeTab -> "Home" to Icons.Default.Home
    is ExploreTab -> "Explore" to Icons.Default.Explore
    is ProfileTab -> "Profile" to Icons.Default.Person
    is SettingsTab -> "Settings" to Icons.Default.Settings
    is ResultDemoDestination -> "Results" to Icons.Default.Star
    is ShowcaseTab -> "Showcase" to Icons.Default.Star
    else -> "Tab" to Icons.Default.Circle
}

/**
 * Consumer-defined display order for main tabs.
 *
 * Since [TabsContainerScope.tabs] is an unordered set, the consumer
 * controls the visual ordering explicitly.
 */
private val mainTabDisplayOrder: List<(NavDestination) -> Boolean> = listOf(
    { it is HomeTab },
    { it is ExploreTab },
    { it is ProfileTab },
    { it is SettingsTab },
    { it is ShowcaseTab },
)

/**
 * Returns tabs from [available] in the consumer-defined display order.
 * Tabs not in [mainTabDisplayOrder] are appended at the end.
 */
private fun orderedTabs(available: Set<NavDestination>): List<NavDestination> {
    val ordered = mutableListOf<NavDestination>()
    val remaining = available.toMutableSet()
    for (predicate in mainTabDisplayOrder) {
        val match = remaining.firstOrNull(predicate)
        if (match != null) {
            ordered.add(match)
            remaining.remove(match)
        }
    }
    ordered.addAll(remaining)
    return ordered
}

/**
 * Glassmorphic bottom navigation bar with blur effect.
 *
 * Uses [HazeState] to create a frosted glass effect with content visible through the blur.
 * Supports edge-to-edge display with proper navigation bar insets.
 *
 * @param activeTab The currently active tab destination
 * @param tabs Set of tab destinations for pattern matching
 * @param onTabSelected Callback when a tab is selected
 * @param isTransitioning Whether tab switch animation is in progress
 * @param hazeState The HazeState for blur effect
 */
@Composable
private fun GlassBottomNavigationBar(
    modifier: Modifier = Modifier,
    activeTab: NavDestination,
    tabs: Set<NavDestination>,
    onTabSelected: (NavDestination) -> Unit,
    isTransitioning: Boolean = false,
    hazeState: HazeState
) {
    val hazeStyle = HazeMaterials.ultraThin()
    
    NavigationBar(
        modifier = modifier
            .hazeBlur(input = HazeInput.Sources(hazeState), style = hazeStyle)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
            .windowInsetsPadding(WindowInsets.navigationBars),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        orderedTabs(tabs).forEach { tab ->
            val (label, icon) = getTabDisplayInfo(tab)
            NavigationBarItem(
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label
                    )
                },
                label = { Text(label) },
                selected = activeTab == tab,
                onClick = { onTabSelected(tab) },
                enabled = !isTransitioning, // Disable during animations
                modifier = Modifier.testTag(DemoTestTags.mainTab(label))
            )
        }
    }
}

/**
 * Standard bottom navigation bar without blur effect.
 *
 * Uses pattern matching on tab destinations to determine labels and icons.
 *
 * @param activeTab The currently active tab destination
 * @param tabs Set of tab destinations for pattern matching
 * @param onTabSelected Callback when a tab is selected
 * @param isTransitioning Whether tab switch animation is in progress
 */
@Composable
private fun MainBottomNavigationBar(
    modifier: Modifier = Modifier,
    activeTab: NavDestination,
    tabs: Set<NavDestination>,
    onTabSelected: (NavDestination) -> Unit,
    isTransitioning: Boolean = false
) {
    NavigationBar(modifier = modifier) {
        orderedTabs(tabs).forEach { tab ->
            val (label, icon) = getTabDisplayInfo(tab)
            NavigationBarItem(
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label
                    )
                },
                label = { Text(label) },
                selected = activeTab == tab,
                onClick = { onTabSelected(tab) },
                enabled = !isTransitioning // Disable during animations
            )
        }
    }
}
