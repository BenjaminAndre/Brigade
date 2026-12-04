package com.brigade.render

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.brigade.R

/**
 * The name of the note on show, in the bottom-right corner of the players' screen.
 *
 * Only a character's name, drawn in a brush face (Ma Shan Zheng, OFL): the players have trouble
 * following a long run of names, and a name in a corner they can glance at settles that.
 *
 * ### Same rules as the info panel
 *
 * Laid out once at a fixed virtual width and scaled uniformly, so the preview and the player
 * window break and place the text identically. Anchored to the bottom-right corner, and drawn
 * above the timer, clear of the stick's base and the bar's foot.
 *
 * ### Campaign content, not application text
 *
 * The name is the note's filename. §21.2 allows campaign content on the player surface, and
 * this is that, like the info panel. It is never the GM bar's date, element or faction.
 */
@Composable
fun NameLabel(name: String, modifier: Modifier = Modifier) {
    val measurer = rememberPanelMeasurer()
    // Font(...) is itself a composable that remembers its own load, so it is called here rather
    // than inside a remember block, which is not a composable context.
    val fontFamily = FontFamily(Font(R.font.ma_shan_zheng))

    Canvas(modifier) { drawNameLabel(name, measurer, fontFamily) }
}

/** The same virtual width the info panel uses, so the two read at the same scale. */
private const val VIRTUAL_WIDTH = 1920f

private const val MARGIN_RIGHT = 40f

/**
 * Kept above the bottom edge, below the stick's base and the bar's foot, so the label never
 * covers the timer.
 */
private const val MARGIN_BOTTOM = 28f

private const val PAD_X = 24f
private const val PAD_Y = 10f
private const val MAX_WIDTH = 1350

private val NAME_SIZE = 78.sp
private val INK = Color(0xFFEEE3CF)
private val SCRIM = Color(0xA61A1611)

private fun DrawScope.drawNameLabel(name: String, measurer: TextMeasurer, fontFamily: FontFamily) {
    val uniformScale = size.width / VIRTUAL_WIDTH
    val virtualHeight = size.height / uniformScale

    withTransform({
        scale(uniformScale, uniformScale, pivot = Offset.Zero)
    }) {
        val layout = measurer.measure(
            text = name,
            style = TextStyle(color = INK, fontSize = NAME_SIZE, fontFamily = fontFamily),
            constraints = Constraints(maxWidth = MAX_WIDTH),
        )

        val width = layout.size.width + 2 * PAD_X
        val height = layout.size.height + 2 * PAD_Y
        val left = VIRTUAL_WIDTH - MARGIN_RIGHT - width
        val top = virtualHeight - MARGIN_BOTTOM - height

        drawRoundRect(
            color = SCRIM,
            topLeft = Offset(left, top),
            size = Size(width, height),
            cornerRadius = CornerRadius(12f),
        )
        drawText(layout, topLeft = Offset(left + PAD_X, top + PAD_Y))
    }
}
