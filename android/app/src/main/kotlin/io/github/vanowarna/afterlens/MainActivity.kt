package io.github.vanowarna.afterlens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme

/** The single activity (doc 08, D-31). Screens are Compose destinations inside [AfterlensApp]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AfterlensTheme {
                AfterlensApp()
            }
        }
    }
}
