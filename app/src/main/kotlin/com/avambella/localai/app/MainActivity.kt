package com.avambella.localai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.avambella.localai.design.OdinTheme
import com.avambella.localai.ui.OdinRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OdinTheme { OdinRoot() } }
    }
}
