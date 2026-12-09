package com.brigade.presentation

import com.brigade.content.ContentId
import com.brigade.content.ContentPath
import com.brigade.content.Relation
import com.brigade.content.RelationTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NameLabelTest {

    private val yueFei = ContentId("doc://yue-fei-md")
    private val portrait = ContentId("doc://yue-fei-jpg")
    private val yueFeiNote = ContentPath("PNJs/Yue Fei.md")
    private val linAn = ContentPath("Lieux/Lin'an.jpg")

    private val publicLink = Relation("Hu Bao", RelationTag.Redevable, weight = 2, text = "dette vitale", secret = false)
    private val secretLink = Relation("Qin Hui", RelationTag.Ressentiment, weight = 0, text = "il ne le sait pas", secret = true)

    /** Yue Fei's note, presenting her portrait, with one visible and one secret relation. */
    private fun PresentationStore.showYueFei() {
        showNote(
            portrait,
            NoteBar(name = "Yue Fei", relations = listOf(publicLink, secretLink)),
            origin = yueFeiNote,
        )
    }

    @Test
    fun `a presented note's footer names the character, last`() {
        val store = PresentationStore()
        store.showYueFei()

        val footer = store.state.value.scene.nameFooter()

        assertEquals("Yue Fei", footer?.name)
    }

    /** The players' footer is built without secrets, so none can be drawn there by mistake. */
    @Test
    fun `the default footer carries public relations only`() {
        val store = PresentationStore()
        store.showYueFei()

        val footer = store.state.value.scene.nameFooter()

        assertEquals(listOf(publicLink), footer?.public)
        assertTrue(footer?.secret.orEmpty().isEmpty())
    }

    /** The GM's preview asks for them explicitly. */
    @Test
    fun `the GM's footer also carries the secret relations`() {
        val store = PresentationStore()
        store.showYueFei()

        val footer = store.state.value.scene.nameFooter(includeSecret = true)

        assertEquals(listOf(secretLink), footer?.secret)
    }

    /** A note linking no picture still names its character. */
    @Test
    fun `a note with no picture still shows its footer`() {
        val store = PresentationStore()
        store.showNote(null, NoteBar(name = "Secrets de Qin Hui"), origin = ContentPath("PNJs/Secrets.md"))

        assertEquals("Secrets de Qin Hui", store.state.value.scene.nameFooter()?.name)
    }

    /** INFO covers the picture, so a footer left on it would name a character who is not there. */
    @Test
    fun `INFO hides the footer`() {
        val store = PresentationStore()
        store.showYueFei()

        store.setInfoMode(true)

        assertNull(store.state.value.scene.nameFooter())
    }

    /** A raw image has no note behind it, so there is nothing to footer. */
    @Test
    fun `a raw image shows no footer`() {
        val store = PresentationStore()
        store.show(portrait, origin = linAn)

        assertNull(store.state.value.scene.nameFooter())
    }

    /** The footer is not part of the picture, so it never changes what the players see. */
    @Test
    fun `the relations never change the frame`() {
        val withRelations = PresentationStore()
        withRelations.showYueFei()

        val without = PresentationStore()
        without.showNote(portrait, NoteBar(name = "Yue Fei"), origin = yueFeiNote)

        assertEquals(without.state.value.frame(), withRelations.state.value.frame())
    }
}
