package com.brigade.render

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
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
import com.brigade.content.Relation
import com.brigade.presentation.NameFooter

/**
 * A relation's text, shown above the footer when one of its names is tapped on the preview.
 *
 * @param alpha 1 for a public relation. A secret one is shown on the GM's preview only, faded.
 */
data class RelationText(val relation: Relation, val alpha: Float = 1f)

/** The width every overlay is laid out at, so the two windows read at the same scale. */
internal const val VIRTUAL_WIDTH = 1920f

private const val MARGIN_RIGHT = 40f

/**
 * Kept above the bottom edge, below the stick's base and the bar's foot, so the footer never
 * covers the timer.
 */
private const val MARGIN_BOTTOM = 28f

private const val PAD_X = 24f
private const val PAD_Y = 10f

/** Between the footer and the card above it. */
private const val CARD_GAP = 12f
private const val CARD_PAD = 24f
private const val CARD_TEXT_WIDTH = 900
private const val CARD_TEXT_SPACING = 6f

/** Wide enough for a long footer; the visible width of the screen less both margins. */
private const val MAX_WIDTH = 1790

private val NAME_SIZE = 78.sp
private val CARD_NAME_SIZE = 52.sp
private val CARD_TEXT_SIZE = 40.sp
private val NAME_INK = Color(0xFFFFFFFF)
private val CARD_INK = Color(0xFFEEE3CF)
private val SCRIM = Color(0xA61A1611)

private const val SEPARATOR = "   "

/** One clickable name in the footer, in virtual units from the top-left of the overlay. */
internal data class FooterItem(val relation: Relation?, val rect: Rect)

/** Where the footer and its names sit. Shared by drawing and tap detection, so they agree. */
internal class FooterGeometry(
    val box: Rect,
    val items: List<FooterItem>,
    val layout: TextLayoutResult,
)

/**
 * The footer's layout, computed once for a given surface height. The overlay is laid out at
 * [VIRTUAL_WIDTH], so only the height varies with the window's shape.
 */
internal fun footerGeometry(
    footer: NameFooter,
    virtualHeight: Float,
    measurer: TextMeasurer,
    fontFamily: FontFamily,
): FooterGeometry {
    val ranges = mutableListOf<Pair<Relation?, IntRange>>()
    val text = footerText(footer, ranges)
    val layout = measurer.measure(
        text = text,
        style = TextStyle(fontSize = NAME_SIZE, fontFamily = fontFamily),
        constraints = Constraints(maxWidth = MAX_WIDTH),
    )

    val width = layout.size.width + 2 * PAD_X
    val height = layout.size.height + 2 * PAD_Y
    val left = VIRTUAL_WIDTH - MARGIN_RIGHT - width
    val top = virtualHeight - MARGIN_BOTTOM - height
    val textLeft = left + PAD_X
    val textTop = top + PAD_Y

    val items = ranges.map { (relation, range) ->
        val first = layout.getBoundingBox(range.first)
        val last = layout.getBoundingBox(range.last)
        FooterItem(
            relation = relation,
            rect = Rect(
                left = textLeft + first.left,
                top = textTop,
                right = textLeft + last.right,
                bottom = textTop + layout.size.height,
            ),
        )
    }
    return FooterGeometry(
        box = Rect(left, top, left + width, top + height),
        items = items,
        layout = layout,
    )
}

/** The footer's text, recording the character range each relation and the name occupy. */
private fun footerText(
    footer: NameFooter,
    ranges: MutableList<Pair<Relation?, IntRange>>,
): AnnotatedString = buildAnnotatedString {
    (footer.public + footer.secret).forEach { relation ->
        val base = relation.tag.colour()
        val start = length
        pushStyle(
            SpanStyle(
                color = if (relation.secret) base.copy(alpha = SECRET_FOOTER_ALPHA) else base,
                fontWeight = if (relation.weight >= 1) FontWeight.Bold else FontWeight.Normal,
                textDecoration = if (relation.weight >= 2) TextDecoration.Underline else null,
            ),
        )
        append(relation.target)
        pop()
        ranges += relation to (start until length)
        append(SEPARATOR)
    }

    val nameStart = length
    pushStyle(SpanStyle(color = NAME_INK))
    append(footer.name)
    pop()
    ranges += null to (nameStart until length)
}

/** How faded the GM's preview draws a secret relation's name in the footer. */
internal const val SECRET_FOOTER_ALPHA = 0.7f

/**
 * The footer in the bottom-right corner, and the text of a tapped relation above it.
 *
 * ### Same rules on both screens
 *
 * Laid out at a fixed virtual width and scaled uniformly, anchored to the bottom-right corner, so
 * the preview and the player window place everything identically. The card goes above the footer,
 * or at the bottom right when there is no footer, as on the graph.
 *
 * Names and relation text are campaign content, so §21.2 allows them.
 */
@Composable
fun FooterOverlay(
    footer: NameFooter?,
    card: RelationText?,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberPanelMeasurer()
    // Font(...) is itself a composable that remembers its own load, so it is called here rather
    // than inside a remember block, which is not a composable context.
    val fontFamily = FontFamily(Font(R.font.ma_shan_zheng))

    Canvas(modifier) { drawFooterOverlay(footer, card, measurer, fontFamily) }
}

private fun DrawScope.drawFooterOverlay(
    footer: NameFooter?,
    card: RelationText?,
    measurer: TextMeasurer,
    fontFamily: FontFamily,
) {
    val uniformScale = size.width / VIRTUAL_WIDTH
    val virtualHeight = size.height / uniformScale

    withTransform({
        scale(uniformScale, uniformScale, pivot = Offset.Zero)
    }) {
        val geometry = footer?.let { footerGeometry(it, virtualHeight, measurer, fontFamily) }
        geometry?.let { drawFooterBox(it) }

        card?.let {
            val anchorTop = geometry?.box?.top ?: (virtualHeight - MARGIN_BOTTOM)
            drawRelationCard(it, anchorTop, measurer, fontFamily)
        }
    }
}

private fun DrawScope.drawFooterBox(geometry: FooterGeometry) {
    drawRoundRect(
        color = SCRIM,
        topLeft = geometry.box.topLeft,
        size = geometry.box.size,
        cornerRadius = CornerRadius(12f),
    )
    drawText(geometry.layout, topLeft = Offset(geometry.box.left + PAD_X, geometry.box.top + PAD_Y))
}

/**
 * The tapped relation's text: the other character's name in its tag colour, then the words.
 * Right-aligned to the footer, above [anchorTop].
 */
private fun DrawScope.drawRelationCard(
    card: RelationText,
    anchorTop: Float,
    measurer: TextMeasurer,
    fontFamily: FontFamily,
) {
    val relation = card.relation
    val alpha = card.alpha
    val nameLayout = measurer.measure(
        text = relation.target,
        style = TextStyle(
            color = relation.tag.colour().copy(alpha = alpha),
            fontSize = CARD_NAME_SIZE,
            fontWeight = if (relation.weight >= 1) FontWeight.Bold else FontWeight.Normal,
            textDecoration = if (relation.weight >= 2) TextDecoration.Underline else null,
            fontFamily = fontFamily,
        ),
        constraints = Constraints(maxWidth = CARD_TEXT_WIDTH),
    )
    val wordsLayout = measurer.measure(
        text = relation.text,
        style = TextStyle(color = CARD_INK.copy(alpha = alpha), fontSize = CARD_TEXT_SIZE, fontFamily = fontFamily),
        constraints = Constraints(maxWidth = CARD_TEXT_WIDTH),
    )

    val contentWidth = maxOf(nameLayout.size.width, wordsLayout.size.width).toFloat()
    val contentHeight = nameLayout.size.height + CARD_TEXT_SPACING + wordsLayout.size.height
    val width = contentWidth + 2 * CARD_PAD
    val height = contentHeight + 2 * CARD_PAD
    val right = VIRTUAL_WIDTH - MARGIN_RIGHT
    val top = anchorTop - CARD_GAP - height

    drawRoundRect(
        color = SCRIM.copy(alpha = SCRIM.alpha * alpha),
        topLeft = Offset(right - width, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(12f),
    )
    drawText(nameLayout, topLeft = Offset(right - width + CARD_PAD, top + CARD_PAD))
    drawText(
        wordsLayout,
        topLeft = Offset(right - width + CARD_PAD, top + CARD_PAD + nameLayout.size.height + CARD_TEXT_SPACING),
    )
}
