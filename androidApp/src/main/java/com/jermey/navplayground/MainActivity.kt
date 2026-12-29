package com.jermey.navplayground

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            // Exposes Modifier.testTag values as resource ids, so UiAutomator and the Appium suite in e2e/ can find them
            App(modifier = Modifier.semantics { testTagsAsResourceId = true })
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
