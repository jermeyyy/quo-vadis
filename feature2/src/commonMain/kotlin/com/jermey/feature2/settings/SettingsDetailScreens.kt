package com.jermey.feature2.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.jermey.navplayground.navigation.DemoTestTags
import com.jermey.navplayground.navigation.SettingsTab
import com.jermey.quo.vadis.annotations.Screen
import com.jermey.quo.vadis.core.navigation.navigator.Navigator
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsDetailContent(
    title: String,
    navigator: Navigator
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = { navigator.navigateBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "This is the $title screen",
                modifier = Modifier.testTag(DemoTestTags.SETTINGS_DETAIL_BODY)
            )
        }
    }
}

@Screen(SettingsTab.Profile::class)
@Composable
fun ProfileSettingsScreen(navigator: Navigator = koinInject()) {
    SettingsDetailContent(title = "Profile", navigator = navigator)
}

@Screen(SettingsTab.Notifications::class)
@Composable
fun NotificationsSettingsScreen(navigator: Navigator = koinInject()) {
    SettingsDetailContent(title = "Notifications", navigator = navigator)
}

@Screen(SettingsTab.About::class)
@Composable
fun AboutSettingsScreen(navigator: Navigator = koinInject()) {
    SettingsDetailContent(title = "About", navigator = navigator)
}
