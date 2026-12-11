/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * A page's list runs up under its title bar and fades out there, so no hard edge shows beneath the
 * logo and the buttons. [bar] is the height of the bar the list starts below. [color] is the colour
 * behind the bar (usually the page background), drawn as a gradient over the list — no offscreen
 * layer, so scrolling stays cheap.
 */
fun Modifier.fadeUnderBar(bar: Dp, color: Color): Modifier = this
    .drawWithContent {
        drawContent()
        val height = bar.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                0f to color, 0.6f to color, 1f to Color.Transparent,
                startY = 0f, endY = height,
            ),
            size = Size(size.width, height),
        )
    }
