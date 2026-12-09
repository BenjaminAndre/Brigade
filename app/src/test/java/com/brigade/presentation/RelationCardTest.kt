package com.brigade.presentation

import com.brigade.content.ContentId
import com.brigade.content.ContentPath
import com.brigade.content.Relation
import com.brigade.content.RelationGraph
import com.brigade.content.RelationTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelationCardTest {

    private val public = Relation("Ling Fei", RelationTag.Amitie, weight = 1, text = "vieille amitié", secret = false)
    private val secret = Relation("Qin Hui", RelationTag.Ressentiment, weight = 0, text = "il ne le sait pas", secret = true)

    /** The shared state only ever holds public text, so the players can never be sent a secret. */
    @Test
    fun `a public relation's text goes to the shared state`() {
        val store = PresentationStore()
        store.showRelationCard(public)

        assertEquals(public, store.state.value.scene.relationCard)
    }

    @Test
    fun `a secret relation is refused and never reaches the shared state`() {
        val store = PresentationStore()
        store.showRelationCard(secret)

        assertNull(store.state.value.scene.relationCard)
    }

    @Test
    fun `null clears the card`() {
        val store = PresentationStore()
        store.showRelationCard(public)

        store.showRelationCard(null)

        assertNull(store.state.value.scene.relationCard)
    }

    /** Its text belongs to what was tapped; a new picture must not keep the old text on screen. */
    @Test
    fun `showing a new picture clears the card`() {
        val store = PresentationStore()
        store.show(ContentId("doc://a-jpg"), origin = ContentPath("Lieux/a.jpg"))
        store.showRelationCard(public)

        store.show(ContentId("doc://b-jpg"), origin = ContentPath("Lieux/b.jpg"))

        assertNull(store.state.value.scene.relationCard)
    }

    /** The card is not part of the picture, so showing it never dissolves the scene. */
    @Test
    fun `the card never changes the frame`() {
        val store = PresentationStore()
        store.show(ContentId("doc://a-jpg"), origin = ContentPath("Lieux/a.jpg"))
        val before = store.state.value.frame()

        store.showRelationCard(public)

        assertEquals(before, store.state.value.frame())
    }
}
