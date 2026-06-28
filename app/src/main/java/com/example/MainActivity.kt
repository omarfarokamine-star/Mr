package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.ui.theme.CarsFixsTheme

enum class Screen {
    Splash,
    WebView
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Setup edge to edge rendering for a modern full-bleed screen experience
        enableEdgeToEdge()
        
        setContent {
            CarsFixsTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var currentScreen by remember { mutableStateOf(Screen.Splash) }

                    when (currentScreen) {
                        Screen.Splash -> {
                            SplashScreen(
                                onTimeout = {
                                    currentScreen = Screen.WebView
                                }
                            )
                        }
                        Screen.WebView -> {
                            WebViewScreen(
                                onBackToSplash = {
                                    currentScreen = Screen.Splash
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
