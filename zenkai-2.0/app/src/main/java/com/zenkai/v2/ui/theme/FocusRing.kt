package com.zenkai.v2.ui.theme

import androidx.compose.foundation.border
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** For Material buttons, which ignore LocalIndication and look unfocused on TV. */
fun Modifier.focusRing(shape: Shape, color: Color = Color.White): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    onFocusChanged { focused = it.hasFocus }
        .graphicsLayer { val s = if (focused) 1.1f else 1f; scaleX = s; scaleY = s }
        .border(3.dp, if (focused) color else Color.Transparent, shape)
}
