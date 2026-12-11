package com.brigade.content

import org.junit.Assert.assertEquals
import org.junit.Test

class RelationsMarkupTest {

    @Test
    fun `a wikilink reads as its text`() {
        assertEquals("Ling Hui", plain("[[Ling Hui]]"))
        assertEquals("Ling Hui", plain("[[PNJs/Ling Hui|Ling Hui]]"))
        assertEquals("Ling Hui s'en mêle", plain("[[PNJs/Ling Hui]] s'en mêle"))
    }

    @Test
    fun `bold and italic markers go and their words stay`() {
        assertEquals("Ling Hui", plain("**Ling Hui**"))
        assertEquals("vieille amitié", plain("__vieille__ amitié"))
        assertEquals("dette", plain("*dette*"))
    }

    /** An underscore inside a word is part of the name, not a marker. */
    @Test
    fun `markers inside a word are kept`() {
        assertEquals("Ah_Ping", plain("Ah_Ping"))
    }

    @Test
    fun `plain text is untouched`() {
        assertEquals("Yanshi Pai", plain("Yanshi Pai"))
    }
}
