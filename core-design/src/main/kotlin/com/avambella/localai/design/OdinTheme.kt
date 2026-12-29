package com.avambella.localai.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

@Composable
fun OdinTheme(content: @Composable () -> Unit) { MaterialTheme(colorScheme = darkColorScheme(), content = content) }
