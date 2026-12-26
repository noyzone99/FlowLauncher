package dev.noyzone99.flowlauncher.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Pages of a pager. The current one is longer, and [position] may fall between two of them. */
@Composable
fun PageDots(pages: Int, position: () -> Float, color: Color, modifier: Modifier = Modifier, height: Dp = 5.dp) {
    Canvas(modifier.size(height * (pages * 2 + 0.6f), height)) {
        var x = 0f
        repeat(pages) { page ->
            val near = (1f - abs(position() - page)).coerceIn(0f, 1f)
            val width = size.height * (1f + 1.6f * near)
            drawRoundRect(color, Offset(x, 0f), Size(width, size.height), CornerRadius(size.height / 2), alpha = 0.4f + 0.6f * near)
            x += width + size.height
        }
    }
}
