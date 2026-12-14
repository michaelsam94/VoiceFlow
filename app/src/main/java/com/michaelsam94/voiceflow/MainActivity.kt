package com.michaelsam94.voiceflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.michaelsam94.voiceflow.ai.configureAppCheck
import com.michaelsam94.voiceflow.ui.InkVoiceApp
import com.michaelsam94.voiceflow.ui.theme.InkVoiceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            InkVoiceTheme {
                InkVoiceApp()
            }
        }
    }
}
