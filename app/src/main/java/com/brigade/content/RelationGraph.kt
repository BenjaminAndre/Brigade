package com.brigade.content

/**
 * One arrow: [from] feels [relation]'s tag towards [relation]'s target. Always directed.
 */
data class RelationEdge(val from: String, val relation: Relation) {
    val to: String get() = relation.target
}

/**
 * The campaign's relations, centred on one character.
 *
 * Built from every note's relation sections, so the whole web is available and the centre only
 * decides where it is drawn. The nodes are the characters that appear in an edge, plus the
 * centre itself, so a character with no relations yet still has a place.
 */
data class RelationGraph(
    val centre: String,
    val nodes: List<String>,
    val edges: List<RelationEdge>,
) {
    /** The players' view: secret edges removed, and with them any node that only they reached. */
    fun publicOnly(): RelationGraph = of(centre, edges.filterNot { it.relation.secret })

    /** Node positions in fractions of the surface, so every window draws the same layout. */
    fun positions(): Map<String, Pair<Float, Float>> {
        val others = nodes.filterNot { it == centre }
        val result = LinkedHashMap<String, Pair<Float, Float>>()
        result[centre] = CENTRE_X to CENTRE_Y

        others.forEachIndexed { index, name ->
            // Starts at twelve o'clock and goes clockwise, so the order is the order of [nodes].
            val angle = -Math.PI / 2 + 2 * Math.PI * index / others.size
            result[name] = (CENTRE_X + RING_X * kotlin.math.cos(angle).toFloat()) to
                (CENTRE_Y + RING_Y * kotlin.math.sin(angle).toFloat())
        }
        return result
    }

    companion object {
        const val CENTRE_X = 0.5f
        const val CENTRE_Y = 0.5f

        /** How far from the middle the ring of other characters sits, as a fraction of the surface. */
        const val RING_X = 0.38f
        const val RING_Y = 0.36f

        /**
         * The graph for [centre], from every character's relations.
         *
         * @param notes character name → that character's relations, both sections.
         */
        fun build(centre: String, notes: Map<String, List<Relation>>): RelationGraph =
            of(
                centre,
                notes.flatMap { (name, relations) -> relations.map { RelationEdge(name, it) } },
            )

        /** Nodes are derived from the edges, so the graph is always consistent with them. */
        fun of(centre: String, edges: List<RelationEdge>): RelationGraph {
            val names = LinkedHashSet<String>()
            names += centre
            edges.forEach { names += it.from; names += it.to }
            return RelationGraph(centre = centre, nodes = names.toList(), edges = edges)
        }
    }
}
