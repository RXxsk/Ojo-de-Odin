package com.avambella.localai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.avambella.localai.design.OdinTheme
import com.avambella.localai.ui.OdinRoot
import com.avambella.localai.ui.SvgAssetImage
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            OdinTheme {
                var mostrarLogo by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    delay(2300)
                    mostrarLogo = false
                }
                Box(Modifier.fillMaxSize()) {
                    OdinRoot()
                    if (mostrarLogo) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            SvgAssetImage(
                                assetPath = "icon/ojo-de-odin-logo-animado.svg",
                                contentDescription = "Animación de inicio de Ojo de Odín",
                                modifier = Modifier.size(300.dp),
                                startupAnimation = true
                            )
                        }
                    }
                }
            }
        }
    }
}
