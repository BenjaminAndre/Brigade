package com.brigade.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.brigade.R
import com.brigade.content.ContentId
import com.brigade.content.GraphNode
import com.brigade.content.RelationEdge
import com.brigade.content.RelationGraph
import com.brigade.render.PlayerImageModel
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The relations graph, drawn full-screen over the campaign's background, as the info panel is.
 *
 * The centre character is in the middle; everyone they are connected to by an arrow, in either
 * direction, is around them. Each is a portrait in a fixed circle, an eighth of the surface's
 * height across, with the name underneath in the colour of the relation to them. A character with
 * no picture is a plain circle. Arrows run from the character who feels the relation to the other.
 * Secret arrows, which only the GM's preview ever receives, are dashed and faded.
 *
 * ### Same rules on both screens
 *
 * The arrows and names are laid out at the fixed virtual width and scaled, and the portraits are
 * placed at the same fractions of the surface, so the preview and the players' screen match.
 */
@Composable
fun RelationGraphView(
    graph: RelationGraph,
    background: ContentId?,
    model: PlayerImageModel,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberPanelMeasurer()
    val fontFamily = FontFamily(Font(R.font.ma_shan_zheng))

    Box(modifier.fillMaxSize().background(BACKGROUND)) {
        background?.let {
            AsyncImage(
                model = model(it),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(Modifier.matchParentSize().background(SCRIM))

        Canvas(Modifier.matchParentSize()) { drawArrows(graph) }
        NodeCircles(graph, model, Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize()) { drawNames(graph, measurer, fontFamily) }
    }
}

/** The width every overlay is laid out at, so the two windows read at the same scale. */
internal const val GRAPH_VIRTUAL_WIDTH = 1920f

/** A portrait is one eighth of the surface's height across. */
private const val NODE_HEIGHT_FRACTION = 8

private const val LABEL_GAP = 10f
private const val NAME_SIZE = 40f
private const val CENTRE_NAME_SIZE = 52f

private const val WEIGHT_0 = 3f
private const val WEIGHT_1 = 7f
private const val WEIGHT_2 = 12f
private const val ARROW_HEAD = 26f
private const val SECRET_ALPHA = 0.7f

private val BACKGROUND = Color(0xFF1A1611)
private val SCRIM = Color(0x99000000)
private val INK = Color(0xFFEEE3CF)
private val CENTRE_INK = Color(0xFFFFFFFF)
private val SURFACE = Color(0xFF2C261D)
private val CENTRE_RING = Color(0xFFFFFFFF)
private val DASH = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))

/** Node centres, in pixels of the surface, and the diameter of every circle. */
private fun nodeCentre(graph: RelationGraph, name: String, width: Float, height: Float): Pair<Float, Float>? {
    val (fx, fy) = graph.positions()[name] ?: return null
    return (fx * width) to (fy * height)
}

/**
 * The portraits, placed by a layout so each sits at its fraction of the surface, at the fixed size.
 * Every node is a child, in the same order as [RelationGraph.nodes].
 */
@Composable
private fun NodeCircles(graph: RelationGraph, model: PlayerImageModel, modifier: Modifier) {
    Layout(
        content = {
            graph.nodes.forEach { node -> NodeCircle(node, isCentre = node.name == graph.centre, model = model) }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val diameter = (height / NODE_HEIGHT_FRACTION.toFloat()).roundToInt()
        val placeables = measurables.map { it.measure(Constraints.fixed(diameter, diameter)) }
        val positions = graph.positions()

        layout(width, height) {
            graph.nodes.forEachIndexed { index, node ->
                val (fx, fy) = positions[node.name] ?: return@forEachIndexed
                placeables[index].place(
                    x = (fx * width - diameter / 2f).roundToInt(),
                    y = (fy * height - diameter / 2f).roundToInt(),
                )
            }
        }
    }
}

@Composable
private fun NodeCircle(node: GraphNode, isCentre: Boolean, model: PlayerImageModel) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(SURFACE)
            .border(if (isCentre) 3.dp else 1.dp, if (isCentre) CENTRE_RING else INK, CircleShape),
    ) {
        node.portrait?.let {
            AsyncImage(
                model = model(it),
                contentDescription = node.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        }
    }
}

/** The arrows, each from the character who feels the relation to the one it is about. */
private fun DrawScope.drawArrows(graph: RelationGraph) {
    val scale = size.width / GRAPH_VIRTUAL_WIDTH
    val virtualHeight = size.height / scale
    val radius = virtualHeight / NODE_HEIGHT_FRACTION / 2f

    withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
        val positions = graph.positions()
        fun at(name: String): Offset? =
            positions[name]?.let { (fx, fy) -> Offset(fx * GRAPH_VIRTUAL_WIDTH, fy * virtualHeight) }

        graph.edges.forEach { edge ->
            val from = at(edge.from) ?: return@forEach
            val to = at(edge.to) ?: return@forEach
            drawArrow(edge, from, to, radius)
        }
    }
}

/** One arrow, pulled back from the circles so it starts and ends at their edges, with a head at the target. */
private fun DrawScope.drawArrow(edge: RelationEdge, from: Offset, to: Offset, radius: Float) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val length = hypot(dx, dy)
    if (length < 1f) return

    val ux = dx / length
    val uy = dy / length
    val start = Offset(from.x + ux * radius, from.y + uy * radius)
    val tip = Offset(to.x - ux * radius, to.y - uy * radius)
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

    drawLine(
        colour,
        start,
        baseCentre,
        strokeWidth = width,
        pathEffect = if (relation.secret) DASH else null,
    )
    drawPath(head, colour)
}

/**
 * Each character's name, underneath their circle. The name takes the colour of the relation to
 * them; the centre is white.
 */
private fun DrawScope.drawNames(graph: RelationGraph, measurer: TextMeasurer, fontFamily: FontFamily) {
    val scale = size.width / GRAPH_VIRTUAL_WIDTH
    val virtualHeight = size.height / scale
    val diameter = virtualHeight / NODE_HEIGHT_FRACTION

    withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
        val positions = graph.positions()
        graph.nodes.forEach { node ->
            val (fx, fy) = positions[node.name] ?: return@forEach
            val cx = fx * GRAPH_VIRTUAL_WIDTH
            val cy = fy * virtualHeight
            val isCentre = node.name == graph.centre

            val colour = if (isCentre) CENTRE_INK else relationTo(graph, node.name)?.tag?.colour() ?: INK
            val layout = measurer.measure(
                text = node.name,
                style = TextStyle(
                    color = colour,
                    fontSize = (if (isCentre) CENTRE_NAME_SIZE else NAME_SIZE).sp,
                    fontFamily = fontFamily,
                ),
                constraints = Constraints(maxWidth = 600),
            )
            drawText(
                layout,
                topLeft = Offset(cx - layout.size.width / 2f, cy + diameter / 2f + LABEL_GAP),
            )
        }
    }
}

/** The relation that connects the centre to [name], in either direction, for colouring its name. */
private fun relationTo(graph: RelationGraph, name: String) =
    graph.edges.firstOrNull { it.from == name || it.to == name }?.relation

/**
 * The arrow under a point of the graph, in virtual units from the top-left, or null.
 *
 * Measured against the same positions the drawing uses. Nearest wins when two cross, and a tap
 * further than [ARROW_TAP_RADIUS] from every arrow is nothing.
 */
internal fun graphEdgeAt(graph: RelationGraph, x: Float, y: Float, virtualHeight: Float): RelationEdge? {
    val positions = graph.positions()
    fun at(name: String): Pair<Float, Float>? =
        positions[name]?.let { (fx, fy) -> (fx * GRAPH_VIRTUAL_WIDTH) to (fy * virtualHeight) }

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

/**
 * The character whose circle is under a point of the graph, or null. Pixels, not virtual units,
 * because the circles are placed in pixels.
 */
internal fun graphNodeAt(graph: RelationGraph, x: Float, y: Float, width: Float, height: Float): String? {
    val radius = height / NODE_HEIGHT_FRACTION / 2f * NODE_TAP_SLOP
    return graph.nodes
        .mapNotNull { node -> nodeCentre(graph, node.name, width, height)?.let { node.name to it } }
        .filter { (_, centre) -> hypot(x - centre.first, y - centre.second) <= radius }
        .minByOrNull { (_, centre) -> hypot(x - centre.first, y - centre.second) }
        ?.first
}

/** A little more generous than the circle, so a fingertip on its edge still lands. */
private const val NODE_TAP_SLOP = 1.15f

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
