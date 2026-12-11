package com.brigade.content

import java.text.Normalizer

/**
 * What the note's character feels towards another, as written in a `Relations` section.
 *
 * Always directed: [subject] is the note's own character, and the arrow runs from them to
 * [target]. A line of `Relations` says how the subject feels about the target, and nothing
 * else.
 *
 * @param target the other character, as written. Resolved to a note by filename, like a link.
 * @param tag the palette entry, or [RelationTag.Famille] when none was written.
 * @param weight 0 for plain, 1 for `+` (bold), 2 for `++` (bold and underlined).
 * @param text the free French description. Shown when the arrow is opened, never on the arrow.
 * @param secret true when the line sits under `Relations inconnues / secrètes`.
 */
data class Relation(
    val target: String,
    val tag: RelationTag,
    val weight: Int,
    val text: String,
    val secret: Boolean,
)

/**
 * The palette. Each tag has one fixed colour, so the same meaning looks the same on the graph,
 * in the footer and in an exported image.
 */
enum class RelationTag(val label: String) {
    Amitie("Amitié"),
    Redevable("Redevable"),
    Rivalite("Rivalité"),
    Mefiance("Méfiance"),
    Allegeance("Allégeance"),
    Ressentiment("Ressentiment"),
    Famille("Famille");

    companion object {
        /** Case- and accent-insensitive, so `amitie` and `Amitié` are the same tag. */
        fun byName(name: String?): RelationTag? {
            val key = name?.let(::fold)?.takeIf { it.isNotEmpty() } ?: return null
            return entries.firstOrNull { fold(it.label) == key }
        }

        private fun fold(text: String): String =
            Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
                .replace(COMBINING_MARKS, "")
                .lowercase()

        private val COMBINING_MARKS = Regex("\\p{Mn}+")
    }
}

/**
 * Reads the two relation sections of a note.
 *
 * ### Grammar
 *
 * ```
 * ### Relations
 * * Ling Fei (Amitié+): Amitié
 * * Hu Bao (Redevable++): vieille amitié, dette vitale
 *
 * ### Relations inconnues / secrètes
 * * Qin Hui (Ressentiment): il ne le sait pas encore
 * ```
 *
 * - A list line is `* Name (Tag+): text`. The bracket is optional; without one the tag is
 *   [RelationTag.Famille]. `+` makes the arrow bold, `++` bold and underlined.
 * - The section is the list directly under a heading whose text is `Relations`, or
 *   `Relations inconnues / secrètes`. The emoji and heading level do not matter.
 * - An unrecognised tag falls back to [RelationTag.Famille] rather than vanishing, and its
 *   text is kept. A line that cannot be read at all is skipped, so one bad line never costs
 *   the whole section.
 */
object Relations {

    private const val VISIBLE = "relations"
    private const val SECRET = "relations inconnues / secrètes"

    private val HEADING = Regex("""^\s{0,3}#{1,6}\s+(.*\S)\s*$""")
    private val ITEM = Regex("""^\s{0,3}[-*+]\s+(.*\S)\s*$""")

    /** `Name (Tag+): text` — the bracket and the text after the colon are both optional. */
    private val LINE = Regex("""^(.+?)\s*(?:\(([^)]*)\))?\s*:\s*(.*)$""")

    fun parse(text: String): List<Relation> {
        val body = Markdown.body(text)
        val out = mutableListOf<Relation>()
        var section: Boolean? = null // null = not in a relations section; otherwise secret?

        body.lineSequence().forEach { line ->
            val heading = HEADING.find(line)
            if (heading != null) {
                section = when (sectionName(heading.groupValues[1])) {
                    VISIBLE -> false
                    SECRET -> true
                    else -> null
                }
                return@forEach
            }

            val secret = section ?: return@forEach
            val item = ITEM.find(line)?.groupValues?.get(1) ?: return@forEach
            parseItem(item, secret)?.let { out += it }
        }
        return out
    }

    private fun sectionName(heading: String): String =
        heading.replace(Regex("""[^\p{L}\p{N}\s/]"""), "") // drops emoji and punctuation
            .trim()
            .replace(Regex("\\s+"), " ")
            .lowercase()

    private fun parseItem(item: String, secret: Boolean): Relation? {
        val match = LINE.find(item) ?: return null
        val target = plain(match.groupValues[1]).takeIf { it.isNotEmpty() } ?: return null
        val bracket = match.groupValues[2].trim()
        val text = plain(match.groupValues[3])

        val weight = when {
            bracket.endsWith("++") -> 2
            bracket.endsWith("+") -> 1
            else -> 0
        }
        val tagName = bracket.removeSuffix("++").removeSuffix("+").trim()
        val tag = RelationTag.byName(tagName) ?: RelationTag.Famille

        return Relation(target = target, tag = tag, weight = weight, text = text, secret = secret)
    }
}

/**
 * Strips the markup a name or a sentence was written with, so it shows as its words.
 *
 * `[[Ling Hui]]` and `[[PNJs/Ling Hui|Ling Hui]]` read as the link's text; `**bold**`, `__bold__`,
 * `*italic*` and `_italic_` read as their words. Only the markers go, never the words.
 */
internal fun plain(raw: String): String {
    val withoutLinks = WIKILINK.replace(raw) { match ->
        match.groupValues[2].ifEmpty { match.groupValues[1].substringAfterLast('/') }
    }
    return EMPHASIS.replace(withoutLinks) { match -> match.groupValues[2].ifEmpty { match.groupValues[4] } }.trim()
}

private val WIKILINK = Regex("""\[\[([^\]|]*)(?:\|([^\]]*))?]]""")

/** Paired `**`, `__`, `*` or `_` around a run of text. Single markers need a word boundary, so a `_` inside a name is left alone. */
private val EMPHASIS = Regex("""(\*\*|__)(.+?)\1|(?<![\p{L}\p{N}])([*_])(?=\S)(.+?)(?<=\S)\3(?![\p{L}\p{N}])""")
