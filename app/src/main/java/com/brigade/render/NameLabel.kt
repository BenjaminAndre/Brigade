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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.brigade.R
import com.brigade.content.RelationTag
import com.brigade.presentation.NameFooter

/**
 * The footer in the bottom-right corner: the note's character's relations to others, then the
 * character's own name, last and in white.
 *
 * Each relation is the other character's name in the colour of its tag. `+` is bold, `++` bold
 * and underlined. Brushed in Ma Shan Zheng (SIL OFL).
 *
 * ### Same rules on both screens
 *
 * Laid out once at a fixed virtual width and scaled uniformly, anchored to the bottom-right
 * corner, so the preview and the player window break and place the footer identically. The
 * exception is [secretAlpha]: the GM's preview draws secret relations faded, because the GM
 * already knows them. The players' footer never contains them (see [NameFooter]).
 *
 * ### Campaign content, not application text
 *
 * Names and the relations written in the note are campaign content, so §21.2 allows them.
 */
@Composable
fun NameLabel(footer: NameFooter, secretAlpha: Float, modifier: Modifier = Modifier) {
    val measurer = rememberPanelMeasurer()
    // Font(...) is itself a composable that remembers its own load, so it is called here rather
    // than inside a remember block, which is not a composable context.
    val fontFamily = FontFamily(Font(R.font.ma_shan_zheng))

    Canvas(modifier) { drawFooter(footer, secretAlpha, measurer, fontFamily) }
}

/** The same virtual width the info panel uses, so the two read at the same scale. */
private const val VIRTUAL_WIDTH = 1920f

private const val MARGIN_RIGHT = 40f

/**
 * Kept above the bottom edge, below the stick's base and the bar's foot, so the footer never
 * covers the timer.
 */
private const val MARGIN_BOTTOM = 28f

private const val PAD_X = 24f
private const val PAD_Y = 10f

/** Wide enough for a long footer; the visible width of the screen less both margins. */
private const val MAX_WIDTH = 1790

private val NAME_SIZE = 78.sp
private val NAME_INK = Color(0xFFFFFFFF)
private val SCRIM = Color(0xA61A1611)

/** The palette, as listed in the spec. Famille is sand, readable on the dark footer. */
private fun RelationTag.colour(): Color = when (this) {
    RelationTag.Amitie -> Color(0xFFB07CE8)
    RelationTag.Redevable -> Color(0xFFF08CC0)
    RelationTag.Rivalite -> Color(0xFF5EE0F0)
    RelationTag.Mefiance -> Color(0xFF9A9A9A)
    RelationTag.Allegeance -> Color(0xFF6AA6FF)
    RelationTag.Ressentiment -> Color(0xFFEF5B52)
    RelationTag.Famille -> Color(0xFFC2A16B)
}

private const val SEPARATOR = "   "

private fun footerText(footer: NameFooter, secretAlpha: Float): AnnotatedString = buildAnnotatedString {
    (footer.public + footer.secret).forEach { relation ->
        val isSecret = relation.secret
        val base = relation.tag.colour()
        pushStyle(
            SpanStyle(
                color = if (isSecret) base.copy(alpha = secretAlpha) else base,
                fontWeight = if (relation.weight >= 1) FontWeight.Bold else FontWeight.Normal,
                textDecoration = if (relation.weight >= 2) TextDecoration.Underline else null,
            ),
        )
        append(relation.target)
        pop()
        append(SEPARATOR)
    }

    pushStyle(SpanStyle(color = NAME_INK))
    append(footer.name)
    pop()
}

private fun DrawScope.drawFooter(
    footer: NameFooter,
    secretAlpha: Float,
    measurer: TextMeasurer,
    fontFamily: FontFamily,
) {
    val uniformScale = size.width / VIRTUAL_WIDTH
    val virtualHeight = size.height / uniformScale

    withTransform({
        scale(uniformScale, uniformScale, pivot = Offset.Zero)
    }) {
        val layout = measurer.measure(
            text = footerText(footer, secretAlpha),
            style = TextStyle(fontSize = NAME_SIZE, fontFamily = fontFamily),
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
