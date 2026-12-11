package com.brigade.render

import com.brigade.content.CharacterNote
import com.brigade.content.ContentPath
import com.brigade.content.Relation
import com.brigade.content.RelationGraph
import com.brigade.content.RelationTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GraphEdgeHitTest {

    private val relation = Relation("Hu Bao", RelationTag.Redevable, weight = 0, text = "dette", secret = false)
    private val graph = RelationGraph.build(
        "Ling Fei",
        mapOf("Ling Fei" to CharacterNote("Ling Fei", ContentPath("PNJs/Ling Fei.md"), null, listOf(relation))),
        fallback = null,
    )

    /** With one other character, it sits at twelve o'clock: the arrow runs straight up from the centre. */
    @Test
    fun `a tap on the middle of an arrow finds it`() {
        val virtualHeight = 1080f
        val centreY = 0.5f * virtualHeight
        val otherY = graph.positions().getValue("Hu Bao").second * virtualHeight
        val midY = (centreY + otherY) / 2f

        val hit = graphEdgeAt(graph, VIRTUAL_WIDTH / 2f, midY, virtualHeight)

        assertEquals(relation, hit?.relation)
    }

    @Test
    fun `a tap well away from every arrow finds nothing`() {
        assertNull(graphEdgeAt(graph, 100f, 100f, 1080f))
    }
}
