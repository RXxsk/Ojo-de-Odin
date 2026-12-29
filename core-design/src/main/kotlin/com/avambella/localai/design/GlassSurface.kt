package com.avambella.localai.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun GlassSurface(content: @Composable () -> Unit) {
    Box(Modifier.background(Color(0x332B3545), RoundedCornerShape(20.dp)).padding(16.dp)) { content() }
}
