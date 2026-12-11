package com.brigade.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brigade.R
import com.brigade.display.PlayerDisplayStatus
import com.brigade.content.Relation
import com.brigade.presentation.Frame
import com.brigade.presentation.SceneMode
import com.brigade.presentation.PresentationState
import com.brigade.presentation.TimerStyle
import com.brigade.presentation.ViewportGesture
import com.brigade.presentation.frame
import com.brigade.render.PlayerImageModel
import com.brigade.render.RelationText
import com.brigade.render.SECRET_FOOTER_ALPHA
import com.brigade.render.VIRTUAL_WIDTH
import com.brigade.render.footerGeometry
import com.brigade.render.graphNodeAt
import com.brigade.render.graphEdgeAt
import com.brigade.render.rememberPanelMeasurer
import com.brigade.ui.theme.ImageCaptionScrim
import com.brigade.ui.theme.OnImageCaption
import com.brigade.render.PresentationSurface

/**
 * The GM's live view of the player surface.
 *
 * ### The preview never stops rendering (§5.1)
 *
 * [PresentationSurface] is drawn **unconditionally**, in every display state. When no
 * player display is attached, a compact banner is overlaid *on top of* the still-live
 * preview rather than replacing it.
 *
 * That is not cosmetic. It means the GM can keep composing with the cable out — recall
 * slots, blank, watch the preview change — and when the cable is fixed the player
 * display comes up already showing the composed state. It also leaves no display state
 * in which this pane stops being a renderer of presentation state, which is what §5
 * actually asks for.
 *
 * A full scrim would defeat the point: the image underneath is the information, so the
 * banner stays small and translucent.
 *
 * ### Aspect ratio
 *
 * Taken from the *real* attached display, not hardcoded (§16 Trap 6). The 16:9 fallback
 * applies only while there is no display to ask, and snaps to the true ratio on attach.
 *
 * ### It fits, it never overflows
 *
 * The preview is sized against **both** available dimensions, and whichever binds wins. It
 * is therefore always smaller than the space it is given, in a pane of any shape.
 *
 * This pane sits directly above the slot bar, so overflow here is not a cosmetic problem —
 * it paints over the controls and over the browser beside it. That is worth the explicit
 * arithmetic rather than leaning on a modifier that silently gives up.
 *
 * ### The pointer
 *
 * Pinch to zoom, drag to pan, double-tap for the whole picture. The gestures live here and
 * only here: this pane divides them by its own size and hands on a [ViewportGesture] in
 * fractions, so the player window — at whatever resolution — frames exactly the region framed
 * here. [PresentationSurface] never sees a touch.
 */
@Composable
fun PlayerPreviewPane(
    state: PresentationState,
    status: PlayerDisplayStatus,
    model: PlayerImageModel,
    onPanZoom: (ViewportGesture) -> Unit,
    onResetViewport: () -> Unit,
    timerStyle: TimerStyle,
    /** Shows or clears a public relation's text on both screens. Null clears it. */
    onRelationCard: (Relation?) -> Unit,
    /** Flips the presented note to its relations (true), or the graph back to its note (false). */
    onFlip: (Boolean) -> Unit,
    /** Re-centres the graph on the character named. */
    onHop: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val aspect = when (status) {
        is PlayerDisplayStatus.Attached -> status.aspectRatio
        PlayerDisplayStatus.Absent -> PlayerDisplayStatus.DEFAULT_PLAYER_ASPECT
    }

    // The GM's own card, for a secret relation. It exists on this preview alone, so it is kept
    // here rather than in the shared state, and it goes when the picture or the mode changes.
    val measurer = rememberPanelMeasurer()
    val fontFamily = FontFamily(Font(R.font.ma_shan_zheng))
    var localCard by remember { mutableStateOf<RelationText?>(null) }
    LaunchedEffect(state.scene.origin, state.scene.mode) { localCard = null }

    // One tap, one decision. A public name or arrow goes to the shared state, so both screens show
    // it. A secret one stays on this preview, faded. Anywhere else dismisses. Tapping another
    // name switches straight away.
    val onTap: (Offset, IntSize) -> Unit = { point, pixels ->
        val cornerSize = pixels.height * DOG_EAR_FRACTION
        val inDogEar = point.x > pixels.width - cornerSize && point.y < cornerSize
        val graphNode = state.scene.graph
            ?.takeIf { state.scene.mode == SceneMode.Graph }
            ?.let { graphNodeAt(it, point.x, point.y, pixels.width.toFloat(), pixels.height.toFloat()) }
        val canFlip = state.scene.note != null || state.scene.mode == SceneMode.Graph

        when {
            // The dog-ear is the admin flip: to the relations from a note, and back to the note from
            // the graph. Only the GM's preview has one, so a tap there never reaches the players.
            inDogEar -> if (canFlip) {
                localCard = null
                onRelationCard(null)
                onFlip(state.scene.mode != SceneMode.Graph)
            }
            // A circle on the graph re-centres it on that character.
            graphNode != null -> {
                localCard = null
                onRelationCard(null)
                onHop(graphNode)
            }
            else -> when (val relation = relationAt(point, pixels, state, measurer, fontFamily)) {
                null -> {
                    localCard = null
                    onRelationCard(null)
                }
                else -> if (relation.secret) {
                    onRelationCard(null)
                    localCard = RelationText(relation, SECRET_FOOTER_ALPHA)
                } else {
                    localCard = null
                    onRelationCard(relation)
                }
            }
        }
    }

    // Centred because the preview is not always full width: in a wide, short pane it is the
    // height that binds and the box comes out narrower than the column.
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                // fill = false: take the space the caption leaves as a *maximum*, and be
                // shorter when the aspect ratio asks for less.
                .weight(1f, fill = false),
            contentAlignment = Alignment.Center,
        ) {
            // Fitted against BOTH dimensions, explicitly.
            //
            // `fillMaxWidth().aspectRatio(a)` cannot do this and was the bug: fillMaxWidth
            // fixes the width (min == max), so every size aspectRatio tries other than the
            // width-driven one is rejected for having the wrong width. When `width / a`
            // exceeds the available height nothing satisfies the constraints, the modifier
            // falls through to an unconstrained size, and — because a Box does not clip —
            // the preview paints over the slot bar and the browser beside it.
            //
            // Choosing the binding dimension here makes overflow unrepresentable.
            val heightIsBinding = maxHeight.value.isFinite() && maxWidth / aspect > maxHeight
            val fitted = if (heightIsBinding) {
                Modifier.height(maxHeight).width(maxHeight * aspect)
            } else {
                Modifier.width(maxWidth).height(maxWidth / aspect)
            }

            val frame = state.frame()

            Box(
                modifier = fitted
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                    .pointer(
                        // Only over a picture. On INFO or black there is nothing to frame, and a
                        // gesture that changed nothing visible would read as broken.
                        enabled = frame is Frame.Picture,
                        onPanZoom = onPanZoom,
                        onReset = onResetViewport,
                        onTap = onTap,
                    ),
            ) {
                PresentationSurface(
                    state = state,
                    modifier = Modifier.matchParentSize(),
                    model = model,
                    timerStyle = timerStyle,
                    // The GM's own view: secret relations appear in the footer, faded.
                    gmPreview = true,
                    localCard = localCard,
                )

                // The dog-ear: an admin control, so it sits at 70% opacity.
                if (state.scene.note != null || state.scene.mode == SceneMode.Graph) {
                    DogEar(
                        Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxHeight(DOG_EAR_FRACTION)
                            .aspectRatio(1f),
                    )
                }

                // A zoomed view can be mistaken for the whole picture at a glance, and then the
                // GM describes a room the players cannot see. Bottom-left because the banner
                // takes the top and the incense stick burns down the right.
                if (frame is Frame.Picture && !frame.viewport.isFull) {
                    Text(
                        text = stringResource(R.string.preview_zoom, frame.viewport.zoom),
                        style = MaterialTheme.typography.labelMedium,
                        color = OnImageCaption,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ImageCaptionScrim)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }

                if (status is PlayerDisplayStatus.Absent) {
                    Text(
                        text = stringResource(R.string.preview_no_display),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .alpha(ADMIN_ALPHA)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.error)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        if (status is PlayerDisplayStatus.Attached) {
            Text(
                text = stringResource(
                    R.string.preview_display,
                    status.widthPx,
                    status.heightPx,
                    status.name,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // One line: an unbounded caption wraps to three on a phone and eats
                // height that belongs to the browser above it.
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Pinch, drag and double-tap, reported as fractions of this box.
 *
 * Each step is handed on as it happens, not accumulated here: the store applies it to the
 * viewport it holds *now*, so no step is lost when gestures outrun recomposition.
 */
/**
 * The relation under a tap, if any: a name in the footer, or an arrow in the graph. Null for
 * anything else, including the character's own name, which is not a relation.
 *
 * Measured against the same geometry the overlay draws, so a tap lands where the GM sees the name.
 */
private fun relationAt(
    point: Offset,
    pixels: IntSize,
    state: PresentationState,
    measurer: TextMeasurer,
    fontFamily: FontFamily,
): Relation? {
    val scale = pixels.width / VIRTUAL_WIDTH
    if (scale <= 0f) return null
    val virtualHeight = pixels.height / scale
    val x = point.x / scale
    val y = point.y / scale

    val footer = state.scene.nameFooter(includeSecret = true)
    if (footer != null) {
        val hit = footerGeometry(footer, virtualHeight, measurer, fontFamily)
            .items.firstOrNull { it.rect.contains(Offset(x, y)) }
        if (hit != null) return hit.relation
    }

    if (state.scene.mode == SceneMode.Graph) {
        val graph = state.scene.graph ?: return null
        return graphEdgeAt(graph, x, y, virtualHeight)?.relation
    }
    return null
}

/**
 * Pinch, drag, tap and double-tap, reported as fractions of this box.
 *
 * Each step is handed on as it happens, not accumulated here: the store applies it to the
 * viewport it holds *now*, so no step is lost when gestures outrun recomposition. Taps are
 * always on, because the footer and the graph are tappable whatever the picture is.
 */
@Composable
private fun Modifier.pointer(
    enabled: Boolean,
    onPanZoom: (ViewportGesture) -> Unit,
    onReset: () -> Unit,
    onTap: (Offset, IntSize) -> Unit,
): Modifier {
    // The detectors are started once and outlive recompositions, so they read the callbacks
    // through these rather than capturing whichever lambdas were current when they started.
    val panZoom by rememberUpdatedState(onPanZoom)
    val reset by rememberUpdatedState(onReset)
    val tap by rememberUpdatedState(onTap)
    val pannable by rememberUpdatedState(enabled)

    return this
        // Taps and double-taps on their own detector. A drag moves past touch slop and so is not a
        // tap; the transform detector takes the drags.
        .pointerInput(Unit) {
            detectTapGestures(
                onTap = { point -> tap(point, size) },
                onDoubleTap = { reset() },
            )
        }
        .pointerInput(Unit) {
            detectTransformGestures { centroid, pan, zoomChange, _ ->
                if (!pannable) return@detectTransformGestures
                val width = size.width.toFloat().coerceAtLeast(1f)
                val height = size.height.toFloat().coerceAtLeast(1f)
                panZoom(
                    ViewportGesture(
                        zoomChange = zoomChange,
                        panX = pan.x / width,
                        panY = pan.y / height,
                        focusX = centroid.x / width,
                        focusY = centroid.y / height,
                    ),
                )
            }
        }
}

/** The dog-ear's size, as a fraction of the preview's height. */
private const val DOG_EAR_FRACTION = 0.12f

/**
 * The opacity of admin-only elements on the preview: the dog-ear and the "No player screen"
 * label. Anything at this opacity is for the GM, and never reaches the players.
 */
private const val ADMIN_ALPHA = 0.7f

/** A folded corner, top right. A flip control, never a picture element. */
@Composable
private fun DogEar(modifier: Modifier) {
    Canvas(modifier.alpha(ADMIN_ALPHA)) {
        val w = size.width
        val h = size.height
        val paper = Path().apply {
            moveTo(w * 0.4f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.6f)
            close()
        }
        val fold = Path().apply {
            moveTo(w * 0.4f, 0f)
            lineTo(w, h * 0.6f)
            lineTo(w * 0.4f, h * 0.6f)
            close()
        }
        drawPath(paper, Color(0xFFEEE3CF))
        drawPath(fold, Color(0xFFC2A16B))
    }
}
