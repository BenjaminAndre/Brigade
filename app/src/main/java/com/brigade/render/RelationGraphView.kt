package com.brigade.render

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.brigade.R
import com.brigade.content.RelationEdge
import com.brigade.content.RelationGraph
import kotlin.math.hypot

/**
 * The relations graph, drawn full-screen when the GM shows it. Like the info panel, it is laid out
 * in fixed virtual units and scaled, so the preview and the players' screen match.
 *
 * Arrows run from the character who feels the relation to the other character. Each is drawn in
 * its tag's colour, and thicker for `+` and `++`. Secret arrows, which only the GM's preview ever
 * receives, are dashed and faded. No text is drawn on an arrow: its wording shows when it is
 * tapped on the preview.
 */
@Composable
fun RelationGraphView(graph: RelationGraph, modifier: Modifier = Modifier) {
    val measurer = rememberPanelMeasurer()
    val fontFamily = FontFamily(Font(R.font.ma_shan_zheng))

    Canvas(modifier) { drawRelationGraph(graph, measurer, fontFamily) }
}

/** The width every overlay is laid out at, so the two windows read at the same scale. */
private const val VIRTUAL_WIDTH = 1920f

private const val NODE_RADIUS = 14f
private const val CENTRE_RADIUS = 22f
private const val LABEL_GAP = 10f

private const val WEIGHT_0 = 3f
private const val WEIGHT_1 = 7f
private const val WEIGHT_2 = 12f

private const val SECRET_ALPHA = 0.7f
private const val ARROW_HEAD = 26f

private val BACKGROUND = Color(0xFF1A1611)
private val NODE = Color(0xFFEEE3CF)
private val CENTRE = Color(0xFFFFFFFF)
private val DASH = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))

private fun DrawScope.drawRelationGraph(
    graph: RelationGraph,
    measurer: TextMeasurer,
    fontFamily: FontFamily,
) {
    drawRect(BACKGROUND)

    val uniformScale = size.width / VIRTUAL_WIDTH
    val virtualHeight = size.height / uniformScale
    val positions = graph.positions()

    // Fractions of the surface, turned into virtual units, so the layout does not depend on the
    // window's aspect ratio beyond what the surface itself gives.
    fun at(name: String): Offset {
        val (fx, fy) = positions[name] ?: return Offset.Zero
        return Offset(fx * VIRTUAL_WIDTH, fy * virtualHeight)
    }

    withTransform({ scale(uniformScale, uniformScale, pivot = Offset.Zero) }) {
        graph.edges.forEach { edge -> drawArrow(edge, at(edge.from), at(edge.to), graph.centre) }

        graph.nodes.forEach { name ->
            val centre = at(name)
            val isCentre = name == graph.centre
            val radius = if (isCentre) CENTRE_RADIUS else NODE_RADIUS
            drawCircle(color = if (isCentre) CENTRE else NODE, radius = radius, center = centre)

            val layout = measurer.measure(
                text = name,
                style = TextStyle(
                    color = if (isCentre) CENTRE else NODE,
                    fontSize = if (isCentre) 48.sp else 36.sp,
                    fontFamily = fontFamily,
                ),
                constraints = Constraints(maxWidth = 600),
            )
            drawText(
                layout,
                topLeft = Offset(
                    centre.x - layout.size.width / 2f,
                    centre.y + radius + LABEL_GAP,
                ),
            )
        }
    }
}

/**
 * One arrow, pulled back from the node circles so it starts and ends at their edges, with a head
 * at the target.
 */
private fun DrawScope.drawArrow(edge: RelationEdge, from: Offset, to: Offset, centre: String) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val length = hypot(dx, dy)
    if (length < 1f) return

    val ux = dx / length
    val uy = dy / length
    val fromRadius = if (edge.from == centre) CENTRE_RADIUS else NODE_RADIUS
    val toRadius = if (edge.to == centre) CENTRE_RADIUS else NODE_RADIUS

    val start = Offset(from.x + ux * fromRadius, from.y + uy * fromRadius)
    val tip = Offset(to.x - ux * toRadius, to.y - uy * toRadius)
    val baseCentre = Offset(tip.x - ux * ARROW_HEAD, tip.y - uy * ARROW_HEAD)
    val half = ARROW_HEAD * 0.5f

    val head = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(baseCentre.x - uy * half, baseCentre.y + ux * half)
        lineTo(baseCentre.x + uy * half, baseCentre.y - ux * half)
        close()
    }

    val relation = edge.relation
    val colour = relation.tag.colour().let { if (relation.secret) it.copy(alpha = SECRET_ALPHA) else it }
    val width = when (relation.weight) {
        0 -> WEIGHT_0
        1 -> WEIGHT_1
        else -> WEIGHT_2
    }
    val style = Stroke(width = width, pathEffect = if (relation.secret) DASH else null)

    drawLine(colour, start, baseCentre, strokeWidth = width, pathEffect = style.pathEffect)
    drawPath(head, colour)
}

/**
 * The arrow under a point of the graph, in virtual units from the top-left, or null.
 *
 * Measured against the same node positions the drawing uses, so a tap lands on the arrow the GM
 * sees. Nearest wins when two cross, and a tap further than [ARROW_TAP_RADIUS] from every arrow
 * is nothing.
 */
internal fun graphEdgeAt(graph: RelationGraph, x: Float, y: Float, virtualHeight: Float): RelationEdge? {
    val positions = graph.positions()
    fun at(name: String): Pair<Float, Float>? =
        positions[name]?.let { (fx, fy) -> (fx * VIRTUAL_WIDTH) to (fy * virtualHeight) }

    var best: RelationEdge? = null
    var bestDistance = ARROW_TAP_RADIUS
    graph.edges.forEach { edge ->
        val from = at(edge.from) ?: return@forEach
        val to = at(edge.to) ?: return@forEach
        val distance = distanceToSegment(x, y, from, to)
        if (distance <= bestDistance) {
            best = edge
            bestDistance = distance
        }
    }
    return best
}

/** Generous enough to hit a thin arrow with a fingertip, small enough not to hit its neighbours. */
private const val ARROW_TAP_RADIUS = 28f

private fun distanceToSegment(x: Float, y: Float, from: Pair<Float, Float>, to: Pair<Float, Float>): Float {
    val (ax, ay) = from
    val (bx, by) = to
    val dx = bx - ax
    val dy = by - ay
    val lengthSquared = dx * dx + dy * dy
    val t = if (lengthSquared == 0f) 0f else (((x - ax) * dx + (y - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
    val px = ax + t * dx - x
    val py = ay + t * dy - y
    return kotlin.math.sqrt(px * px + py * py)
}
