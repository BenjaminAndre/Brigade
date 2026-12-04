package com.brigade.presentation

import com.brigade.content.ContentId
import com.brigade.content.ContentPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameLabelTest {

    private val yueFei = ContentId("doc://yue-fei-md")
    private val portrait = ContentId("doc://yue-fei-jpg")
    private val yueFeiNote = ContentPath("PNJs/Yue Fei.md")
    private val linAn = ContentPath("Lieux/Lin'an.jpg")

    /** Yue Fei's note, presenting her portrait. */
    private fun PresentationStore.showYueFei(labels: Boolean) {
        setNameLabels(labels)
        showNote(portrait, NoteBar(name = "Yue Fei"), origin = yueFeiNote)
    }

    @Test
    fun `no name is shown unless the campaign asks for it`() {
        val store = PresentationStore()
        store.showYueFei(labels = false)

        assertNull(store.state.value.scene.nameLabel())
    }

    @Test
    fun `a presented note shows its name, and only its name`() {
        val store = PresentationStore()
        store.showYueFei(labels = true)

        assertEquals("Yue Fei", store.state.value.scene.nameLabel())
    }

    /** A note with no picture still names the character, so the table knows who it is about. */
    @Test
    fun `a note linking no image still shows its name`() {
        val store = PresentationStore()
        store.setNameLabels(true)
        store.showNote(null, NoteBar(name = "Secrets de Qin Hui"), origin = ContentPath("PNJs/Secrets.md"))

        assertEquals("Secrets de Qin Hui", store.state.value.scene.nameLabel())
    }

    /** INFO covers the picture, so a name left on it would name a character who is not there. */
    @Test
    fun `INFO hides the name`() {
        val store = PresentationStore()
        store.showYueFei(labels = true)

        store.setInfoMode(true)

        assertNull(store.state.value.scene.nameLabel())
    }

    /** A raw image has no note behind it, so there is no name to show. */
    @Test
    fun `a raw image shows no name`() {
        val store = PresentationStore()
        store.setNameLabels(true)
        store.show(portrait, origin = linAn)

        assertNull(store.state.value.scene.nameLabel())
    }

    /** The label is not part of the picture, so switching it on must not dissolve the scene. */
    @Test
    fun `the label never changes what the players see`() {
        val store = PresentationStore()
        store.showYueFei(labels = false)
        val frameWithout = store.state.value.frame()

        store.setNameLabels(true)

        assertEquals(frameWithout, store.state.value.frame())
    }
}
