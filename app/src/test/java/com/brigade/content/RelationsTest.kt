package com.brigade.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RelationsTest {

    private val note = """
        ---
        element: Métal
        ---

        # Yue Fei

        ### Relations

        * Ling Fei (Amitié+): Amitié
        * Hu Bao (Redevable++): vieille amitié, dette vitale
        * Han Shizhong: frère d'armes

        ### Relations inconnues / secrètes

        * Qin Hui (Ressentiment): il ne le sait pas encore

        ### Interactions avec les PJs

        * Song Shuhua (Amitié) : mais sympathisé avec elle lors de sa captivité.
    """.trimIndent()

    @Test
    fun `visible relations are read with their tag, weight and text`() {
        val visible = Relations.parse(note).filterNot { it.secret }

        assertEquals(
            listOf(
                Relation("Ling Fei", RelationTag.Amitie, 1, "Amitié", secret = false),
                Relation("Hu Bao", RelationTag.Redevable, 2, "vieille amitié, dette vitale", secret = false),
                Relation("Han Shizhong", RelationTag.Famille, 0, "frère d'armes", secret = false),
            ),
            visible,
        )
    }

    /** Secret relations are read too, but flagged, so the GM and the players can be kept apart. */
    @Test
    fun `secret relations are flagged as secret`() {
        val secret = Relations.parse(note).filter { it.secret }

        assertEquals(
            listOf(Relation("Qin Hui", RelationTag.Ressentiment, 0, "il ne le sait pas encore", secret = true)),
            secret,
        )
    }

    /** The Interactions section is not a relations section, so it is ignored. */
    @Test
    fun `other sections are not relations`() {
        assertTrue(Relations.parse(note).none { it.target == "Song Shuhua" })
    }

    @Test
    fun `tags are matched whatever the case and accents`() {
        assertEquals(RelationTag.Amitie, RelationTag.byName("amitie"))
        assertEquals(RelationTag.Amitie, RelationTag.byName("AMITIÉ"))
        assertEquals(RelationTag.Mefiance, RelationTag.byName("Méfiance"))
    }

    /** A typo in a tag must stay visible, so it falls back to the default colour and keeps its text. */
    @Test
    fun `an unknown tag falls back to Famille and keeps the text`() {
        val text = "### Relations\n\n* Yanshi Pai (Amitiee-ish): sympathie\n"

        assertEquals(
            listOf(Relation("Yanshi Pai", RelationTag.Famille, 0, "sympathie", secret = false)),
            Relations.parse(text),
        )
    }

    /** A note that names no relations has an empty list, not an error. */
    @Test
    fun `a note with no relations section has none`() {
        assertTrue(Relations.parse("# Taverne\n\n* une chose\n").isEmpty())
    }

    /** The emoji in an older heading does not stop a section being recognised. */
    @Test
    fun `an emoji before the heading does not matter`() {
        val text = "## 🔗 Relations\n\n* Hu Bao (Rivalité): concurrence\n"

        assertEquals(RelationTag.Rivalite, Relations.parse(text).single().tag)
    }
}
