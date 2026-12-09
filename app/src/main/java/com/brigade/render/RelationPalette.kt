package com.brigade.render

import androidx.compose.ui.graphics.Color
import com.brigade.content.RelationTag

/**
 * The colour of each relation tag, as listed in the spec. One table for the footer, the graph and
 * any exported picture, so the same meaning looks the same everywhere.
 */
internal fun RelationTag.colour(): Color = when (this) {
    RelationTag.Amitie -> Color(0xFFB07CE8)
    RelationTag.Redevable -> Color(0xFFF08CC0)
    RelationTag.Rivalite -> Color(0xFF5EE0F0)
    RelationTag.Mefiance -> Color(0xFF9A9A9A)
    RelationTag.Allegeance -> Color(0xFF6AA6FF)
    RelationTag.Ressentiment -> Color(0xFFEF5B52)
    RelationTag.Famille -> Color(0xFFC2A16B)
}
