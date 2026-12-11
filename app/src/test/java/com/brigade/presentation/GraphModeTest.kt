package com.brigade.presentation

import com.brigade.content.ContentId
import com.brigade.content.CharacterNote
import com.brigade.content.ContentPath
import com.brigade.content.Relation
import com.brigade.content.RelationGraph
import com.brigade.content.RelationTag
import com.brigade.journal.JournalCodec
import com.brigade.journal.JournalEntry
import com.brigade.journal.panel
import com.brigade.journal.Panel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphModeTest {

    private val secret = Relation("Qin Hui", RelationTag.Ressentiment, 0, "", secret = true)
    private val public = Relation("Ling Fei", RelationTag.Amitie, 1, "", secret = false)
    private val graph = RelationGraph.build(
        "Yue Fei",
        mapOf("Yue Fei" to CharacterNote("Yue Fei", ContentPath("PNJs/Yue Fei.md"), null, listOf(public, secret))),
        fallback = null,
    )

    /** The players receive the public graph; only the GM's preview asks for the secret edges. */
    @Test
    fun `the players' frame never contains secret arrows`() {
        val store = PresentationStore()
        store.showGraph(graph)

        val players = store.state.value.frame() as Frame.Graph
        val preview = store.state.value.frame(includeSecret = true) as Frame.Graph

        assertFalse(players.graph.edges.any { it.relation.secret })
        assertTrue(preview.graph.edges.any { it.relation.secret })
    }

    /** The graph replaces the picture but keeps it underneath, as INFO does. */
    @Test
    fun `leaving the graph brings the picture back`() {
        val store = PresentationStore()
        val portrait = ContentId("doc://yue-fei-jpg")
        store.show(portrait, origin = ContentPath("PNJs/Yue Fei.jpg"))
        store.showGraph(graph)
        assertTrue(store.state.value.frame() is Frame.Graph)

        store.show(portrait, origin = ContentPath("PNJs/Yue Fei.jpg"))

        assertTrue(store.state.value.frame() is Frame.Picture)
    }

    /** The recap must not credit the note that was on screen before the graph. */
    @Test
    fun `the journal records the graph as a graph`() {
        val store = PresentationStore()
        store.showGraph(graph)

        assertEquals(Panel.Graph("Yue Fei"), store.state.value.panel())
    }

    @Test
    fun `a graph panel survives the journal file`() {
        val line = JournalCodec.encode(JournalEntry.Shown(1_000L, Panel.Graph("Yue Fei")))

        assertEquals(JournalEntry.Shown(1_000L, Panel.Graph("Yue Fei")), JournalCodec.decode(line!!))
    }

}
