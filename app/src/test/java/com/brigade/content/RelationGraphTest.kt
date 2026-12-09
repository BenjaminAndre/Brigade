package com.brigade.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelationGraphTest {

    private val amitie = Relation("Ling Fei", RelationTag.Amitie, weight = 1, text = "", secret = false)
    private val secretRival = Relation("Qin Hui", RelationTag.Ressentiment, weight = 0, text = "", secret = true)

    private val graph = RelationGraph.build(
        centre = "Yue Fei",
        notes = mapOf(
            "Yue Fei" to listOf(amitie, secretRival),
            "Ling Fei" to listOf(Relation("Yue Fei", RelationTag.Redevable, 0, "", secret = false)),
        ),
    )

    @Test
    fun `the centre is always a node, even with no relations`() {
        val lonely = RelationGraph.build(centre = "Hu Bao", notes = emptyMap())

        assertEquals(listOf("Hu Bao"), lonely.nodes)
    }

    /** The players' graph drops secret arrows, and any character only a secret arrow reached. */
    @Test
    fun `the public graph drops secret arrows and their characters`() {
        val public = graph.publicOnly()

        assertFalse(public.edges.any { it.relation.secret })
        assertFalse(public.nodes.contains("Qin Hui"))
        assertTrue(public.nodes.containsAll(listOf("Yue Fei", "Ling Fei")))
    }

    @Test
    fun `the centre sits in the middle and the others on a ring`() {
        val positions = graph.positions()

        assertEquals(RelationGraph.CENTRE_X to RelationGraph.CENTRE_Y, positions["Yue Fei"])
        val (lx, ly) = positions.getValue("Ling Fei")
        assertTrue(lx != RelationGraph.CENTRE_X || ly != RelationGraph.CENTRE_Y)
    }
}
