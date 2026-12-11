package com.brigade.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelationGraphTest {

    private val amitie = Relation("Ling Fei", RelationTag.Amitie, weight = 1, text = "", secret = false)
    private val secretRival = Relation("Qin Hui", RelationTag.Ressentiment, weight = 0, text = "", secret = true)
    private val unrelated = Relation("Hu Bao", RelationTag.Redevable, weight = 0, text = "", secret = false)

    private fun note(name: String, vararg relations: Relation) =
        CharacterNote(name, ContentPath("PNJs/$name.md"), portrait = null, relations = relations.toList())

    private val characters = mapOf(
        "Yue Fei" to note("Yue Fei", amitie, secretRival),
        // Ling Fei has an arrow *to* Yue Fei, which makes her a neighbour too.
        "Ling Fei" to note("Ling Fei", Relation("Yue Fei", RelationTag.Redevable, 0, "", secret = false)),
        // Hu Bao only relates to Ling Fei, so is two steps away and must not appear.
        "Hu Bao" to note("Hu Bao", Relation("Ling Fei", RelationTag.Amitie, 0, "", secret = false)),
        "Han Shizhong" to note("Han Shizhong", unrelated),
    )

    private val graph = RelationGraph.build("Yue Fei", characters, fallback = null)

    @Test
    fun `neighbours are everyone with an arrow to or from the centre`() {
        assertEquals(listOf("Yue Fei", "Ling Fei", "Qin Hui"), graph.nodes.map { it.name })
    }

    @Test
    fun `only one level is shown`() {
        assertFalse(graph.nodes.any { it.name == "Hu Bao" || it.name == "Han Shizhong" })
    }

    /** The players' graph drops secret arrows, and any character only a secret arrow reached. */
    @Test
    fun `the public graph drops secret arrows and their characters`() {
        val public = graph.publicOnly()

        assertFalse(public.edges.any { it.relation.secret })
        assertFalse(public.nodes.any { it.name == "Qin Hui" })
        assertTrue(public.nodes.any { it.name == "Ling Fei" })
    }

    @Test
    fun `the centre sits in the middle`() {
        assertEquals(RelationGraph.CENTRE_X to RelationGraph.CENTRE_Y, graph.positions()["Yue Fei"])
    }

    @Test
    fun `a neighbour with no note has no path`() {
        val qinHui = graph.nodes.first { it.name == "Qin Hui" }

        assertEquals(null, qinHui.path)
    }
}
