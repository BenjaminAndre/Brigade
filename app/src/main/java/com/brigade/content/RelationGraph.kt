package com.brigade.content

/** One arrow: [from] feels [relation]'s tag towards [relation]'s target. Always directed. */
data class RelationEdge(val from: String, val relation: Relation) {
    val to: String get() = relation.target
}

/** A character's note, as the graph needs it: where it is, and the picture drawn for them. */
data class CharacterNote(
    val name: String,
    val path: ContentPath,
    val portrait: ContentId?,
    val relations: List<Relation>,
)

/**
 * One circle on the graph. [path] is null for a name with no note behind it, and [portrait] null
 * for a character with no picture at all, who is then drawn as a plain circle.
 */
data class GraphNode(val name: String, val path: ContentPath?, val portrait: ContentId?)

/**
 * The relations of one character: the character in the middle, and everyone connected to them by
 * an arrow in either direction. Only one level is shown; tapping a neighbour re-centres on them.
 *
 * @param known the nodes for characters who have a note, by name.
 * @param fallback the portrait for a name with no note and no picture of its own.
 */
data class RelationGraph(
    val centre: String,
    val nodes: List<GraphNode>,
    val edges: List<RelationEdge>,
    val known: Map<String, GraphNode>,
    val fallback: ContentId?,
) {
    /** The players' view: secret arrows removed, and with them any node only a secret arrow reached. */
    fun publicOnly(): RelationGraph = of(centre, edges.filterNot { it.relation.secret }, known, fallback)

    /** Node centres as fractions of the surface, so every window draws the same layout. */
    fun positions(): Map<String, Pair<Float, Float>> {
        val others = nodes.map { it.name }.filterNot { it == centre }
        val result = LinkedHashMap<String, Pair<Float, Float>>()
        result[centre] = CENTRE_X to CENTRE_Y

        others.forEachIndexed { index, name ->
            // Starts at twelve o'clock and goes clockwise, in the order of [nodes].
            val angle = -Math.PI / 2 + 2 * Math.PI * index / others.size
            result[name] = (CENTRE_X + RING_X * kotlin.math.cos(angle).toFloat()) to
                (CENTRE_Y + RING_Y * kotlin.math.sin(angle).toFloat())
        }
        return result
    }

    companion object {
        const val CENTRE_X = 0.5f
        const val CENTRE_Y = 0.5f

        /** How far from the middle the ring of neighbours sits, as a fraction of the surface. */
        const val RING_X = 0.36f
        const val RING_Y = 0.33f

        /**
         * The graph centred on [centre]: its own relations, and every relation another character
         * has *to* [centre]. Nothing about anyone further away.
         *
         * @param characters every character with a note, by name.
         */
        fun build(centre: String, characters: Map<String, CharacterNote>, fallback: ContentId?): RelationGraph {
            val known = characters.mapValues { (_, c) -> GraphNode(c.name, c.path, c.portrait) }
            val own = characters[centre]?.relations.orEmpty().map { RelationEdge(centre, it) }
            val incoming = characters
                .filterKeys { it != centre }
                .flatMap { (name, c) ->
                    c.relations.filter { it.target == centre }.map { RelationEdge(name, it) }
                }
            return of(centre, own + incoming, known, fallback)
        }

        /** Nodes are derived from the edges, so the graph is always consistent with them. */
        fun of(
            centre: String,
            edges: List<RelationEdge>,
            known: Map<String, GraphNode>,
            fallback: ContentId?,
        ): RelationGraph {
            val names = LinkedHashSet<String>()
            names += centre
            edges.forEach { names += it.from; names += it.to }

            val nodes = names.map { name -> known[name] ?: GraphNode(name, null, fallback) }
            return RelationGraph(centre, nodes, edges, known, fallback)
        }
    }
}
